package com.bobig04.geojournal.utils

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

object AppUtils {

    fun createCameraImageUri(context: Context): Uri {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        val file = File.createTempFile("JPEG_${timeStamp}_", ".jpg", storageDir)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun copyUriToInternalStorage(context: Context, sourceUri: Uri): String {
        return try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return sourceUri.toString()
            val file = File(context.filesDir, "img_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
            FileOutputStream(file).use { outputStream ->
                inputStream.copyTo(outputStream)
            }
            inputStream.close()
            Uri.fromFile(file).toString()
        } catch (e: Exception) {
            sourceUri.toString()
        }
    }

    // Извлича GPS координати от EXIF таговете без остарелия getLatLong()
    fun extractLocationFromPhoto(context: Context, photoUri: Uri): Pair<Double, Double>? {
        return try {
            context.contentResolver.openInputStream(photoUri)?.use { inputStream ->
                val exif = ExifInterface(inputStream)
                val latValue = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)
                val latRef = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE_REF)
                val lonValue = exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE)
                val lonRef = exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF)

                if (latValue != null && latRef != null && lonValue != null && lonRef != null) {
                    val lat = convertRationalLatLonToDouble(latValue, latRef)
                    val lon = convertRationalLatLonToDouble(lonValue, lonRef)
                    if (lat != 0.0 || lon != 0.0) {
                        return Pair(lat, lon)
                    }
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    // Помощна функция за преобразуване на EXIF градуси/минути/секунди в десетични координати
    private fun convertRationalLatLonToDouble(rationalString: String, ref: String): Double {
        val parts = rationalString.split(",")
        if (parts.size < 3) return 0.0

        fun parsePart(part: String): Double {
            val fraction = part.trim().split("/")
            return if (fraction.size == 2) {
                val num = fraction[0].toDoubleOrNull() ?: 0.0
                val den = fraction[1].toDoubleOrNull() ?: 1.0
                if (den != 0.0) num / den else 0.0
            } else {
                part.toDoubleOrNull() ?: 0.0
            }
        }

        val degrees = parsePart(parts[0])
        val minutes = parsePart(parts[1])
        val seconds = parsePart(parts[2])

        var result = degrees + (minutes / 60.0) + (seconds / 3600.0)
        if (ref.equals("S", ignoreCase = true) || ref.equals("W", ignoreCase = true)) {
            result = -result
        }
        return result
    }

    fun areLocationsClose(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
        maxDistanceMeters: Float = 150f
    ): Boolean {
        if ((lat1 == 0.0 && lon1 == 0.0) || (lat2 == 0.0 && lon2 == 0.0)) return false
        val results = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, results)
        return results[0] <= maxDistanceMeters
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation(
        context: Context,
        onLocationReceived: (Double, Double) -> Unit
    ) {
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    onLocationReceived(location.latitude, location.longitude)
                } else {
                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            onLocationReceived(lastLoc.latitude, lastLoc.longitude)
                        }
                    }
                }
            }
    }

    // Генериране на предложения за заглавие с модерния Geocoder API
    suspend fun getLocationTitleSuggestions(
        context: Context,
        latitude: Double,
        longitude: Double
    ): List<String> = withContext(Dispatchers.IO) {
        if (latitude == 0.0 && longitude == 0.0) return@withContext emptyList()
        val suggestions = linkedSetOf<String>()

        // 1. OpenStreetMap Nominatim
        try {
            val urlStr = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$latitude&lon=$longitude&accept-language=bg"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", context.packageName)
                connectTimeout = 4000
                readTimeout = 4000
            }
            if (conn.responseCode == 200) {
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                val poiName = json.optString("name", "").trim()
                val address = json.optJSONObject("address")

                val city = address?.optString("city")?.ifBlank {
                    address.optString("town").ifBlank { address.optString("village") }
                }.orEmpty()
                val road = address?.optString("road").orEmpty()
                val suburb = address?.optString("suburb")?.ifBlank {
                    address.optString("neighbourhood")
                }.orEmpty()

                if (poiName.isNotBlank()) {
                    suggestions.add(if (city.isNotBlank() && !poiName.contains(city)) "$poiName, $city" else poiName)
                }
                if (road.isNotBlank() && city.isNotBlank()) {
                    suggestions.add("$road, $city")
                }
                if (suburb.isNotBlank() && city.isNotBlank()) {
                    suggestions.add("$suburb, $city")
                }
                if (city.isNotBlank()) {
                    suggestions.add(city)
                }
            }
        } catch (_: Exception) { }

        // 2. Android Geocoder (с модерния асинхронен GeocodeListener за API 33+)
        try {
            val geocoder = Geocoder(context, Locale.forLanguageTag("bg-BG"))
            val addresses = fetchAddressesModern(geocoder, latitude, longitude)
            addresses.forEach { addr ->
                val feature = addr.featureName?.trim().orEmpty()
                val thoroughfare = addr.thoroughfare?.trim().orEmpty()
                val subLocality = addr.subLocality?.trim().orEmpty()
                val locality = addr.locality?.trim().orEmpty()

                if (feature.isNotBlank() && feature.any { it.isLetter() }) {
                    suggestions.add(if (locality.isNotBlank() && !feature.contains(locality)) "$feature, $locality" else feature)
                }
                if (thoroughfare.isNotBlank() && locality.isNotBlank()) {
                    suggestions.add("$thoroughfare, $locality")
                }
                if (subLocality.isNotBlank() && locality.isNotBlank()) {
                    suggestions.add("$subLocality, $locality")
                }
                if (locality.isNotBlank()) {
                    suggestions.add(locality)
                }
            }
        } catch (_: Exception) { }

        suggestions.take(4).toList()
    }

    private suspend fun fetchAddressesModern(
        geocoder: Geocoder,
        latitude: Double,
        longitude: Double
    ): List<Address> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocation(latitude, longitude, 2, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses)
                    }

                    override fun onError(errorMessage: String?) {
                        if (continuation.isActive) continuation.resume(emptyList())
                    }
                })
            }
        } else {
            emptyList()
        }
    }

    fun sharePlace(context: Context, place: com.bobig04.geojournal.data.Place) {
        val shareText = """
            📍 ${place.title} (${place.category})
            ⭐ Оценка: ${place.rating}/5
            📝 Бележка: ${place.note.ifBlank { "Няма бележка" }}
            🌍 Координати: ${place.latitude}, ${place.longitude}
            https://www.openstreetmap.org/?mlat=${place.latitude}&mlon=${place.longitude}#map=16/${place.latitude}/${place.longitude}
        """.trimIndent()

        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, place.title)
            putExtra(android.content.Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "Сподели място чрез"))
    }
}
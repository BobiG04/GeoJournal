package com.bobig04.geojournal.utils

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.media.ExifInterface
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    // НОВО: Извлича GPS координатите от метаданните (EXIF) на самата снимка
    @Suppress("DEPRECATION")
    fun extractLocationFromPhoto(context: Context, photoUri: Uri): Pair<Double, Double>? {
        return try {
            context.contentResolver.openInputStream(photoUri)?.use { inputStream ->
                val exif = ExifInterface(inputStream)
                val latLong = FloatArray(2)
                if (exif.getLatLong(latLong)) {
                    val lat = latLong[0].toDouble()
                    val lon = latLong[1].toDouble()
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

    // НОВО: Проверява дали две GPS локации съвпадат (по подразбиране в радиус от 150 метра)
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
}
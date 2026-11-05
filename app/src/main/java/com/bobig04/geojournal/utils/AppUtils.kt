package com.bobig04.geojournal.utils

import android.annotation.SuppressLint
import android.content.Context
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

    // 1. Създава празен файл и връща неговото Uri, където камерата да запише снимката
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

    // 2. Копира избраната от галерията снимка във вътрешната памет на приложението
    fun copyUriToInternalStorage(context: Context, sourceUri: Uri): String {
        return try {
            val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return sourceUri.toString()
            val file = File(context.filesDir, "img_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { outputStream ->
                inputStream.copyTo(outputStream)
            }
            inputStream.close()
            Uri.fromFile(file).toString()
        } catch (e: Exception) {
            sourceUri.toString()
        }
    }

    // 3. Взима текущите GPS координати чрез FusedLocationProviderClient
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
                    // Резервен вариант, ако сме в сграда и текущият GPS сигнал се бави
                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            onLocationReceived(lastLoc.latitude, lastLoc.longitude)
                        }
                    }
                }
            }
    }

}
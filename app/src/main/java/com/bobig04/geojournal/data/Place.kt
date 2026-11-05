package com.bobig04.geojournal.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "Place")
data class Place(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val note: String,
    val category: String,
    val rating: Int,
    val photoUri: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun getPhotoList(): List<String> =
        photoUri.split("|").filter { it.isNotBlank() }

    fun getCoverPhoto(): String =
        getPhotoList().firstOrNull() ?: ""
}

object PlaceCategories {
    val ALL = listOf("Планина", "Град", "Ресторант", "Плаж", "Друго")
}
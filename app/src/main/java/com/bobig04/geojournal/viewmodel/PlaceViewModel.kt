package com.bobig04.geojournal.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bobig04.geojournal.data.GeoJournalDatabase
import com.bobig04.geojournal.data.Place
import com.bobig04.geojournal.utils.AppUtils
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PlaceViewModel(application: Application) : AndroidViewModel(application) {

    private val placeDao = GeoJournalDatabase.getDatabase(application).placeDao()

    val allPlaces: StateFlow<List<Place>> = placeDao.getAllPlaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _minRating = MutableStateFlow(0)
    val minRating: StateFlow<Int> = _minRating.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(false)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    val filteredPlaces: StateFlow<List<Place>> = combine(
        allPlaces,
        _searchQuery,
        _selectedCategory,
        _minRating
    ) { places, query, category, rating ->
        places.filter { place ->
            val matchesQuery = place.title.contains(query, ignoreCase = true)
            val matchesCategory = category == null || place.category == category
            val matchesRating = place.rating >= rating
            matchesQuery && matchesCategory && matchesRating
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun updateSelectedCategory(category: String?) { _selectedCategory.value = category }
    fun updateMinRating(rating: Int) { _minRating.value = rating }
    fun toggleDarkTheme() { _isDarkTheme.value = !_isDarkTheme.value }

    fun getPlaceById(id: Int): Flow<Place?> = placeDao.getPlaceById(id)

    // Търси дали в базата вече има запис със съвпадаща локация (в радиус от 150 м)
    fun findMatchingPlace(latitude: Double, longitude: Double, currentPlaceId: Int = 0): Place? {
        return allPlaces.value.firstOrNull { existing ->
            existing.id != currentPlaceId &&
                    AppUtils.areLocationsClose(existing.latitude, existing.longitude, latitude, longitude)
        }
    }

    fun savePlace(
        id: Int = 0,
        title: String,
        note: String,
        category: String,
        rating: Int,
        photoUris: List<String>,
        latitude: Double,
        longitude: Double,
        createdAt: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            // Проверяваме дали при нов запис вече имаме място на същите координати
            val matchingPlace = if (id == 0) findMatchingPlace(latitude, longitude) else null

            if (matchingPlace != null) {
                // ИМА СЪВПАДЕНИЕ: Събираме старите и новите снимки в съществуващия запис
                val combinedPhotos = (matchingPlace.getPhotoList() + photoUris)
                    .distinct()
                    .joinToString("|")

                val combinedNote = if (note.isNotBlank() && note != matchingPlace.note) {
                    if (matchingPlace.note.isBlank()) note else "${matchingPlace.note}\n• $note"
                } else {
                    matchingPlace.note
                }

                val updatedPlace = matchingPlace.copy(
                    photoUri = combinedPhotos,
                    note = combinedNote,
                    rating = rating
                )
                placeDao.updatePlace(updatedPlace)
            } else {
                // НЯМА СЪВПАДЕНИЕ (или редактираме конкретен запис)
                val place = Place(
                    id = id,
                    title = title,
                    note = note,
                    category = category,
                    rating = rating,
                    photoUri = photoUris.distinct().joinToString("|"),
                    latitude = latitude,
                    longitude = longitude,
                    createdAt = createdAt
                )
                if (id == 0) {
                    placeDao.insertPlace(place)
                } else {
                    placeDao.updatePlace(place)
                }
            }
        }
    }

    fun deletePlace(place: Place) {
        viewModelScope.launch {
            placeDao.deletePlace(place)
        }
    }
}
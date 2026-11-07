package com.bobig04.geojournal.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bobig04.geojournal.data.GeoJournalDatabase
import com.bobig04.geojournal.data.Place
import com.bobig04.geojournal.utils.AppUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PlaceViewModel(application: Application) : AndroidViewModel(application) {

    private val placeDao = GeoJournalDatabase.getDatabase(application).placeDao()

    // Тригер за принудително опресняване (Refresh) на връзката с Room базата данни
    private val _refreshTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val allPlaces: StateFlow<List<Place>> = _refreshTrigger
        .flatMapLatest { placeDao.getAllPlaces() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    // 0 означава "Всички оценки", 1..5 означава точна оценка
    private val _selectedRating = MutableStateFlow(0)
    val selectedRating: StateFlow<Int> = _selectedRating.asStateFlow()

    private val systemDarkMode = (application.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    private val _isDarkTheme = MutableStateFlow(systemDarkMode)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    // Следи активната цветова палитра на телефона (Material You / Dynamic Color)
    private val _useDynamicColor = MutableStateFlow(true)
    val useDynamicColor: StateFlow<Boolean> = _useDynamicColor.asStateFlow()

    val filteredPlaces: StateFlow<List<Place>> = combine(
        allPlaces,
        _searchQuery,
        _selectedCategory,
        _selectedRating
    ) { places, query, category, rating ->
        places.filter { place ->
            val cleanQuery = query.trim()
            val matchesQuery = cleanQuery.isEmpty() ||
                    place.title.contains(cleanQuery, ignoreCase = true)

            val matchesCategory = category.isNullOrBlank() ||
                    place.category.equals(category, ignoreCase = true)

            // Когато rating е 0 ("Всички"), пускаме всички записи независимо от звездите
            val matchesRating = (rating == 0) || (place.rating == rating)

            matchesQuery && matchesCategory && matchesRating
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSelectedCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun updateSelectedRating(rating: Int) {
        _selectedRating.value = rating
    }

    // Функция за пълно обновяване (Refresh) и изчистване на филтрите
    fun refreshPlaces(resetFilters: Boolean = false) {
        if (resetFilters) {
            _searchQuery.value = ""
            _selectedCategory.value = null
            _selectedRating.value = 0
        }
        _refreshTrigger.value += 1
    }

    fun toggleDarkTheme() {
        _isDarkTheme.value = !_isDarkTheme.value
    }

    fun toggleDynamicColor() {
        _useDynamicColor.value = !_useDynamicColor.value
    }

    fun getPlaceById(id: Int): Flow<Place?> = placeDao.getPlaceById(id)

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
            val matchingPlace = if (id == 0) findMatchingPlace(latitude, longitude) else null

            if (matchingPlace != null) {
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
            // Опресняваме списъка след запис
            _refreshTrigger.value += 1
        }
    }

    fun deletePlace(place: Place) {
        viewModelScope.launch {
            placeDao.deletePlace(place)
            _refreshTrigger.value += 1
        }
    }
}
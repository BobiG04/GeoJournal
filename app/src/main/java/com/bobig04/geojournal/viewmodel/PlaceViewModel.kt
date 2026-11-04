package com.bobig04.geojournal.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bobig04.geojournal.data.GeoJournalDatabase
import com.bobig04.geojournal.data.Place
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PlaceViewModel(application: Application) : AndroidViewModel(application) {

    private val placeDao = GeoJournalDatabase.getDatabase(application).placeDao()

    // Всички записи от Room базата данни
    val allPlaces: StateFlow<List<Place>> = placeDao.getAllPlaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Състояния за търсене и филтриране (допълнителни функционалности)
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _minRating = MutableStateFlow(0)
    val minRating: StateFlow<Int> = _minRating.asStateFlow()

    // Състояние за тъмна тема
    private val _isDarkTheme = MutableStateFlow(false)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    // Комбиниран StateFlow, който автоматично филтрира списъка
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

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSelectedCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun updateMinRating(rating: Int) {
        _minRating.value = rating
    }

    fun toggleDarkTheme() {
        _isDarkTheme.value = !_isDarkTheme.value
    }

    fun getPlaceById(id: Int): Flow<Place?> = placeDao.getPlaceById(id)

    fun savePlace(
        id: Int = 0,
        title: String,
        note: String,
        category: String,
        rating: Int,
        photoUri: String,
        latitude: Double,
        longitude: Double,
        createdAt: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val place = Place(
                id = id,
                title = title,
                note = note,
                category = category,
                rating = rating,
                photoUri = photoUri,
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

    fun deletePlace(place: Place) {
        viewModelScope.launch {
            placeDao.deletePlace(place)
        }
    }
}
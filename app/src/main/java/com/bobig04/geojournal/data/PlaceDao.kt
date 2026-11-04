package com.bobig04.geojournal.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaceDao {
    @Query("SELECT * FROM Place ORDER BY createdAt DESC")
    fun getAllPlaces(): Flow<List<Place>>

    @Query("SELECT * FROM Place WHERE id = :placeId")
    fun getPlaceById(placeId: Int): Flow<Place?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlace(place: Place)

    @Update
    suspend fun updatePlace(place: Place)

    @Delete
    suspend fun deletePlace(place: Place)
}
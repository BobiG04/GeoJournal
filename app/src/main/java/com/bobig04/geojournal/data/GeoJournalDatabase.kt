package com.bobig04.geojournal.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Place::class], version = 1, exportSchema = false)
abstract class GeoJournalDatabase : RoomDatabase() {

    abstract fun placeDao(): PlaceDao

    companion object {
        @Volatile
        private var INSTANCE: GeoJournalDatabase? = null

        fun getDatabase(context: Context): GeoJournalDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    GeoJournalDatabase::class.java,
                    "geojournal_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
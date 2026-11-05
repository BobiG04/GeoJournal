@file:Suppress("SpellCheckingInspection")

package com.bobig04.geojournal.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Suppress("SpellCheckingInspection")
@Database(entities = [Place::class], version = 1, exportSchema = false)
abstract class GeoJournalDatabase : RoomDatabase() {

    abstract fun placeDao(): PlaceDao

    @Suppress("SpellCheckingInspection")
    companion object {
        @Volatile
        private var INSTANCE: GeoJournalDatabase? = null

        @Suppress("SpellCheckingInspection")
        fun getDatabase(context: Context): GeoJournalDatabase {
            return INSTANCE ?: synchronized(this) {
                @Suppress("SpellCheckingInspection") val instance = Room.databaseBuilder(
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
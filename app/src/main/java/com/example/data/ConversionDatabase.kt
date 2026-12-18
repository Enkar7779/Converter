package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ConversionRecord::class], version = 1, exportSchema = false)
abstract class ConversionDatabase : RoomDatabase() {
    abstract fun conversionDao(): ConversionDao

    companion object {
        @Volatile
        private var INSTANCE: ConversionDatabase? = null

        fun getInstance(context: Context): ConversionDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ConversionDatabase::class.java,
                    "tabdilyar_history.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}

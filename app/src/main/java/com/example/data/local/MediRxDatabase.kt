package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ClinicProfileEntity::class, PrescriptionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class MediRxDatabase : RoomDatabase() {
    abstract fun clinicDao(): ClinicDao

    companion object {
        @Volatile
        private var INSTANCE: MediRxDatabase? = null

        fun getInstance(context: Context): MediRxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MediRxDatabase::class.java,
                    "medirx_pro.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}

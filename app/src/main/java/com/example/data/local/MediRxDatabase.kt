package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ClinicProfileEntity::class,
        PrescriptionEntity::class,
        SavedMedicineEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class MediRxDatabase : RoomDatabase() {
    abstract fun clinicDao(): ClinicDao

    companion object {
        @Volatile
        private var INSTANCE: MediRxDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_medicines` (
                        `normalizedKey` TEXT NOT NULL,
                        `fullName` TEXT NOT NULL,
                        `shortName` TEXT NOT NULL,
                        `defaultDoseFrequency` TEXT NOT NULL,
                        `defaultTiming` TEXT NOT NULL,
                        `defaultDuration` TEXT NOT NULL,
                        `usageCount` INTEGER NOT NULL,
                        `lastUsedMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`normalizedKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `clinic_profile` ADD COLUMN `hideHeaderOnPrint` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `clinic_profile` ADD COLUMN `hideWorkspaceHeader` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `clinic_profile` ADD COLUMN `hideFooterOnPrint` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `prescriptions` ADD COLUMN `followUpDateIso` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `saved_medicines` ADD COLUMN `defaultHindiInstruction` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `prescriptions` ADD COLUMN `labTestsJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `prescriptions` ADD COLUMN `consultationFee` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `prescriptions` ADD COLUMN `paymentMode` TEXT NOT NULL DEFAULT 'CASH'")
            }
        }

        fun getInstance(context: Context): MediRxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MediRxDatabase::class.java,
                    "medirx_pro.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

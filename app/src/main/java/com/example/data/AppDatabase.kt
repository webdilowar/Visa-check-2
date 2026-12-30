package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [PassportRecord::class, PortalSite::class],
  version = 2,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun passportDao(): PassportDao

  abstract fun portalDao(): PortalDao

  companion object {
    private const val DATABASE_NAME = "visa_autofill.db"

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `portal_sites` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `label` TEXT NOT NULL,
              `url` TEXT NOT NULL,
              `is_selected` INTEGER NOT NULL DEFAULT 0,
              `created_at` INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL(
            """
            INSERT INTO `portal_sites` (`label`, `url`, `is_selected`, `created_at`)
            VALUES ('Bangladesh NIC', 'https://bangladesh.nic.in/', 1, ${System.currentTimeMillis()})
            """.trimIndent(),
          )
        }
      }

    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME,
              )
              .addMigrations(MIGRATION_1_2)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}

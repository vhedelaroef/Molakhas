package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SummaryEntity::class],
    version = 2,
    exportSchema = false
)
abstract class MulakhisDatabase : RoomDatabase() {
    abstract fun summaryDao(): SummaryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE summaries ADD COLUMN sourceContext TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var instance: MulakhisDatabase? = null

        fun getInstance(context: Context): MulakhisDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MulakhisDatabase::class.java,
                    "mulakhis_library.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

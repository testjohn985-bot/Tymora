package com.cadence.tasks.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CategoryEntity::class,
        TaskEntity::class,
        SubtaskEntity::class,
        CompletionHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class CadenceDatabase : RoomDatabase() {
    abstract fun cadenceDao(): CadenceDao

    companion object {
        @Volatile
        private var INSTANCE: CadenceDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN customSoundUri TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN customSoundTitle TEXT")
            }
        }

        fun getInstance(context: Context): CadenceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): CadenceDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                CadenceDatabase::class.java,
                "cadence_database"
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            val dao = getInstance(context).cadenceDao()
                            if (dao.getAllCategoriesOnce().isEmpty()) {
                                DEFAULT_CATEGORIES.forEach { dao.insertCategory(it) }
                            }
                        }
                    }
                })
                .build()
        }

        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(name = "Personal", colorHex = 0xFF3559E0, sortOrder = 0),
            CategoryEntity(name = "Work", colorHex = 0xFF0F766E, sortOrder = 1),
            CategoryEntity(name = "Health", colorHex = 0xFF15803D, sortOrder = 2),
            CategoryEntity(name = "Errands", colorHex = 0xFFD97706, sortOrder = 3)
        )
    }
}

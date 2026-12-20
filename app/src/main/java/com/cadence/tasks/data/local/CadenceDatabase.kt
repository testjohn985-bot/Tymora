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
        CompletionHistoryEntity::class,
        PersonEntity::class,
        EventEntity::class,
        VoiceRecordingEntity::class,
        IdeaMemoryEntity::class,
        SavedItemEntity::class,
        IdeaAttachmentEntity::class
    ],
    version = 6,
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS people (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        relationship TEXT NOT NULL,
                        birthMonth INTEGER,
                        birthDay INTEGER,
                        birthYear INTEGER,
                        profilePictureUri TEXT,
                        notes TEXT NOT NULL,
                        giftIdeas TEXT NOT NULL,
                        advanceReminderDays INTEGER NOT NULL,
                        reminderTimeHour INTEGER NOT NULL,
                        reminderTimeMinute INTEGER NOT NULL,
                        reminderMode TEXT NOT NULL,
                        customSoundUri TEXT,
                        customSoundTitle TEXT,
                        createdAtMillis INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_people_name ON people(name)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        eventType TEXT NOT NULL,
                        personId INTEGER,
                        eventDateMillis INTEGER NOT NULL,
                        hasTime INTEGER NOT NULL,
                        description TEXT NOT NULL,
                        recurrenceType TEXT NOT NULL,
                        reminderMode TEXT NOT NULL,
                        advanceReminderDays INTEGER NOT NULL,
                        soundEnabled INTEGER NOT NULL,
                        vibrationEnabled INTEGER NOT NULL,
                        customSoundUri TEXT,
                        customSoundTitle TEXT,
                        createdAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(personId) REFERENCES people(id) ON DELETE SET_NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_events_eventDateMillis ON events(eventDateMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_events_personId ON events(personId)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS voice_recordings (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        filePath TEXT NOT NULL,
                        durationMillis INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_voice_recordings_createdAtMillis ON voice_recordings(createdAtMillis)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS ideas_memory (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        entryType TEXT NOT NULL,
                        folderName TEXT NOT NULL,
                        tagsCsv TEXT NOT NULL,
                        isPinned INTEGER NOT NULL,
                        sourceSavedItemId INTEGER,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ideas_memory_isPinned ON ideas_memory(isPinned)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ideas_memory_updatedAtMillis ON ideas_memory(updatedAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ideas_memory_folderName ON ideas_memory(folderName)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS saved_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        url TEXT NOT NULL,
                        note TEXT NOT NULL,
                        sharedText TEXT NOT NULL,
                        contentType TEXT NOT NULL,
                        categoryName TEXT NOT NULL,
                        tagsCsv TEXT NOT NULL,
                        thumbnailPath TEXT,
                        isPinned INTEGER NOT NULL,
                        isViewed INTEGER NOT NULL,
                        linkedTaskId INTEGER,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(linkedTaskId) REFERENCES tasks(id) ON DELETE SET_NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_items_isPinned ON saved_items(isPinned)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_items_contentType ON saved_items(contentType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_items_createdAtMillis ON saved_items(createdAtMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_items_linkedTaskId ON saved_items(linkedTaskId)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS idea_attachments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ideaId INTEGER NOT NULL,
                        attachmentType TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        fileExtension TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        fileSizeBytes INTEGER NOT NULL,
                        localPath TEXT,
                        sourceUri TEXT,
                        thumbnailPath TEXT,
                        durationMillis INTEGER NOT NULL,
                        isManagedLocally INTEGER NOT NULL,
                        contentSignature TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        FOREIGN KEY(ideaId) REFERENCES ideas_memory(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_idea_attachments_ideaId ON idea_attachments(ideaId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_idea_attachments_attachmentType ON idea_attachments(attachmentType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_idea_attachments_ideaId_contentSignature ON idea_attachments(ideaId, contentSignature)")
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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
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

package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        FolderEntity::class,
        CloudFileEntity::class,
        TransferTaskEntity::class,
        BackupRuleEntity::class,
        BackupRunEntity::class,
        VaultItemEntity::class,
        ActivityLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BackupsDatabase : RoomDatabase() {
    abstract fun folderDao(): FolderDao
    abstract fun cloudFileDao(): CloudFileDao
    abstract fun transferTaskDao(): TransferTaskDao
    abstract fun backupDao(): BackupDao
    abstract fun vaultDao(): VaultDao
    abstract fun activityLogDao(): ActivityLogDao

    companion object {
        @Volatile
        private var INSTANCE: BackupsDatabase? = null

        val defaultSystemFolders: List<FolderEntity> = listOf(
            FolderEntity(name = "Photos", isSystemFolder = true, iconKey = "photo"),
            FolderEntity(name = "Videos", isSystemFolder = true, iconKey = "video"),
            FolderEntity(name = "Music & Audio", isSystemFolder = true, iconKey = "audio"),
            FolderEntity(name = "Documents", isSystemFolder = true, iconKey = "document"),
            FolderEntity(name = "Archives & APKs", isSystemFolder = true, iconKey = "archive"),
            FolderEntity(name = "Downloads", isSystemFolder = true, iconKey = "download"),
            FolderEntity(name = "WhatsApp Media", isSystemFolder = true, iconKey = "whatsapp"),
            FolderEntity(name = "Root Backups", isSystemFolder = true, iconKey = "root")
        )

        fun getInstance(context: Context): BackupsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BackupsDatabase::class.java,
                    "backups_masters.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.folderDao()?.insertFolders(defaultSystemFolders)
                            }
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

package com.example.di

import android.content.Context
import com.example.backup.AutoBackupEngine
import com.example.data.local.BackupsDatabase
import com.example.data.local.BackupsRepository
import com.example.data.local.SettingsDataStore
import com.example.media.MediaCacheManager
import com.example.restore.ChannelRestoreEngine
import com.example.root.RootManager
import com.example.telegram.TdLibTelegramGateway
import com.example.telegram.TelegramGateway
import com.example.transfer.TransferManager
import com.example.vault.VaultManager

class AppContainer(
    context: Context,
    telegramGatewayOverride: TelegramGateway? = null
) {
    private val appContext = context.applicationContext

    val database: BackupsDatabase = BackupsDatabase.getInstance(appContext)
    val settingsDataStore: SettingsDataStore = SettingsDataStore(appContext)
    val repository: BackupsRepository = BackupsRepository(database, settingsDataStore)
    val telegramGateway: TelegramGateway = telegramGatewayOverride ?: TdLibTelegramGateway(appContext)
    val vaultManager: VaultManager = VaultManager(appContext, repository)
    val rootManager: RootManager = RootManager()
    val transferManager: TransferManager = TransferManager(appContext, repository, telegramGateway)
    val autoBackupEngine: AutoBackupEngine = AutoBackupEngine(
        context = appContext,
        repository = repository,
        telegramGateway = telegramGateway,
        transferManager = transferManager,
        rootManager = rootManager
    )
    val restoreEngine: ChannelRestoreEngine = ChannelRestoreEngine(repository, telegramGateway)
    val mediaCacheManager: MediaCacheManager = MediaCacheManager(appContext)
}

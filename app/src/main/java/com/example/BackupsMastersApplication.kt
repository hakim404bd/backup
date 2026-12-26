package com.example

import android.app.Application
import com.example.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BackupsMastersApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.transferManager.startMonitoringNetwork()
        appScope.launch {
            container.telegramGateway.start()
        }
        appScope.launch {
            container.repository.ensureDefaultFolders()
            container.vaultManager.refreshLockState()
            container.transferManager.recoverAfterProcessDeath()
            val settings = container.repository.settings.currentSettings()
            container.autoBackupEngine.syncSchedule(settings)
        }
    }
}

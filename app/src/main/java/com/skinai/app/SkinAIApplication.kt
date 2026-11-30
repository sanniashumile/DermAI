package com.skinai.app

import android.app.Application
import com.skinai.app.data.db.AppDatabase
import com.skinai.app.data.repository.HistoryRepository
import com.skinai.app.data.repository.SettingsStore
import com.skinai.app.data.repository.SkinAnalysisRepository
import com.skinai.app.util.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SkinAIApplication : Application() {

    lateinit var settingsStore: SettingsStore
        private set

    lateinit var analysisRepository: SkinAnalysisRepository
        private set

    lateinit var historyRepository: HistoryRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        analysisRepository = SkinAnalysisRepository(this)
        historyRepository = HistoryRepository(this, AppDatabase.create(this))
        Reminders.createChannel(this)
        // Erase fields older versions stored (plain-text CNIC, date of birth, the removed
        // Gemini key and switch), and encrypt a name saved as plain text.
        appScope.launch {
            settingsStore.clearLegacyFields()
            runCatching { settingsStore.encryptLegacyValues() }
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        analysisRepository.release()
    }
}

package com.skinai.app

import com.skinai.app.data.recommendation.RecommendationRules

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skinai.app.data.model.BodyArea
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.model.ScanResult
import com.skinai.app.data.model.SpotWithScans
import com.skinai.app.data.offline.OfflineContentRepository
import com.skinai.app.data.repository.AnalysisOutcome
import com.skinai.app.ml.PhotoIssue
import com.skinai.app.ml.SpotMeasure
import com.skinai.app.network.City
import com.skinai.app.network.UvClient
import com.skinai.app.network.UvLevel
import com.skinai.app.util.Reminders
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class AnalysisUiState {
    data object Idle : AnalysisUiState()
    data object Loading : AnalysisUiState()
    data class Success(val scanId: Long) : AnalysisUiState()
    data class PoorPhoto(val issues: List<PhotoIssue>) : AnalysisUiState()
    data class Error(val message: String) : AnalysisUiState()
}

data class UvState(val city: City, val uv: Double?, val level: UvLevel?, val loading: Boolean, val failed: Boolean)


class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app get() = getApplication<SkinAIApplication>()
    private val settings get() = app.settingsStore
    private val history get() = app.historyRepository

    // ---- Settings ---------------------------------------------------------------------

    /** null until read from disk, so the intro doesn't flash for returning users. */
    val onboardingComplete: StateFlow<Boolean?> = settings.onboardingComplete
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val themeModeString: StateFlow<String> = settings.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, "system")
    val userName: StateFlow<String?> = settings.userName.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val userAge: StateFlow<Int?> = settings.userAge.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val userCnic: StateFlow<String?> = settings.userCnic.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val userGender: StateFlow<String?> = settings.userGender.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * App guide: shown on each launch until the user has finished or skipped it GUIDE_LAUNCHES times,
     * or when asked for again from Me. Only a real view counts, not just opening the app.
     */
    private val _showGuide = MutableStateFlow(false)
    val showGuide: StateFlow<Boolean> = _showGuide.asStateFlow()
    init {
        viewModelScope.launch {
            val shown = runCatching { settings.guideShown.first() }.getOrDefault(GUIDE_LAUNCHES)
            if (shown < GUIDE_LAUNCHES) _showGuide.value = true
        }
    }
    fun guideDone() {
        if (!_showGuide.value) return
        _showGuide.value = false
        viewModelScope.launch {
            val shown = runCatching { settings.guideShown.first() }.getOrDefault(GUIDE_LAUNCHES)
            if (shown < GUIDE_LAUNCHES) settings.setGuideShown(shown + 1)
        }
    }
    fun showGuideAgain() { _showGuide.value = true }

    /** Daily skin care routine from a Cosmetic result. */
    val routineLabel: StateFlow<String?> = settings.routineLabel.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val routineDone: StateFlow<Set<String>> = settings.routineDone.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    fun today(): String = java.time.LocalDate.now().toString()
    fun setRoutine(label: String?) = viewModelScope.launch { settings.setRoutineLabel(label) }
    fun toggleRoutineItem(id: String) = viewModelScope.launch { settings.toggleRoutineItem(today(), id) }

    /** A PDF report needs name, age, gender and CNIC. */
    fun profileCompleteForReport(): Boolean =
        !userName.value.isNullOrBlank() && userAge.value != null &&
            !userGender.value.isNullOrBlank() && userCnic.value?.let { com.skinai.app.util.Cnic.isValid(it) } == true
    val appLockEnabled: StateFlow<Boolean?> = settings.appLock.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val sunReminder: StateFlow<Boolean> = settings.sunReminder.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun completeOnboarding() = viewModelScope.launch { settings.setOnboardingComplete() }
    fun setThemeMode(mode: String) = viewModelScope.launch { settings.setThemeMode(mode) }
    val colorTheme: StateFlow<String> = settings.colorTheme.stateIn(viewModelScope, SharingStarted.Eagerly, "teal")
    fun setColorTheme(key: String) = viewModelScope.launch { settings.setColorTheme(key) }
    fun saveProfile(name: String, age: Int?, gender: String?, cnic: String?) = viewModelScope.launch { settings.setProfile(name, age, gender, cnic) }
    fun setAppLock(value: Boolean) = viewModelScope.launch { settings.setAppLock(value) }


    // ---- App lock -----------------------------------------------------------------------

    private val _locked = MutableStateFlow(true)
    /** True while the lock screen should cover the app (only matters when app lock is on). */
    val locked: StateFlow<Boolean> = _locked.asStateFlow()
    fun unlock() { _locked.value = false }
    fun lock() { _locked.value = true }

    // ---- History and spots ------------------------------------------------------------

    val scans: StateFlow<List<ScanResult>> = history.scans.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val spots: StateFlow<List<SpotWithScans>> = history.spots.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun observeScan(id: Long): Flow<ScanResult?> = history.observeScan(id)

    fun trackSpot(scanId: Long, area: BodyArea, note: String, weeks: Int) = viewModelScope.launch {
        val spot = history.trackSpot(scanId, area, note, weeks)
        Reminders.scheduleSpot(app, spot.id, spot.bodyArea, spot.nextCheckAt)
    }

    fun updateReminder(spotId: Long, weeks: Int) = viewModelScope.launch {
        history.updateReminder(spotId, weeks)?.let { Reminders.scheduleSpot(app, it.id, it.bodyArea, it.nextCheckAt) }
    }

    fun deleteSpot(spotId: Long) = viewModelScope.launch {
        Reminders.cancelSpot(app, spotId)
        history.deleteSpot(spotId)
    }

    // ---- Scanning ---------------------------------------------------------------------

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    /**
     * Checks the photo, analyses it, saves it to history and, for a re-check of a tracked spot
     * ([spotId]), adds it to that spot and moves its reminder forward.
     */
    fun analyze(original: Bitmap, category: ScanCategory, spotId: Long?) {
        _analysisState.value = AnalysisUiState.Loading
        viewModelScope.launch {
            // Gallery photos can be 12+ MP; 1024 px is plenty for the models, the report and history
            val longest = maxOf(original.width, original.height)
            val bitmap = if (longest > 1024) {
                val scale = 1024f / longest
                Bitmap.createScaledBitmap(original, (original.width * scale).toInt(), (original.height * scale).toInt(), true)
            } else original
            when (val outcome = app.analysisRepository.analyze(bitmap, category)) {
                is AnalysisOutcome.Success -> {
                    val saved = history.saveScan(outcome.result, bitmap)
                    if (spotId != null) {
                        history.addCheckToSpot(saved.id, spotId)?.let {
                            Reminders.scheduleSpot(app, it.id, it.bodyArea, it.nextCheckAt)
                        }
                    }
                    _analysisState.value = AnalysisUiState.Success(saved.id)
                }
                is AnalysisOutcome.PoorPhoto -> _analysisState.value = AnalysisUiState.PoorPhoto(outcome.issues)
                is AnalysisOutcome.Error -> _analysisState.value = AnalysisUiState.Error(outcome.message)
            }
        }
    }

    fun resetAnalysisState() {
        _analysisState.value = AnalysisUiState.Idle
    }

    fun heatmapAvailable(scan: ScanResult): Boolean =
        scan.source == com.skinai.app.data.model.AnalysisSource.OFFLINE_MODEL &&
            app.analysisRepository.heatmapAvailable(scan.category)

    suspend fun heatmap(scan: ScanResult): Bitmap? = app.analysisRepository.heatmap(scan)

    /**
     * Measures the spot in the first and latest photo and compares size, shape and colour.
     * Null if a photo can't be loaded.
     */
    suspend fun compareSpotPhotos(first: ScanResult, latest: ScanResult): SpotMeasure.Comparison? =
        withContext(Dispatchers.Default) {
            try {
                val repo = app.analysisRepository
                val a = repo.loadBitmap(Uri.parse(first.imagePath)) ?: return@withContext null
                val b = repo.loadBitmap(Uri.parse(latest.imagePath)) ?: return@withContext null
                SpotMeasure.compare(SpotMeasure.measure(a), SpotMeasure.measure(b))
            } catch (e: Exception) {
                null
            }
        }

    // ---- Quick questions after a scan ---------------------------------------------------

    /** Records one answer, re-applies the recommendation rules and saves the result. */
    fun answerQuestion(scan: ScanResult, question: RecommendationRules.Question, answer: String) = viewModelScope.launch {
        val info = scan.conditionInfo
        val answers = info.answers + (question.name to answer)
        val base = info.baseUrgency ?: info.urgency
        val reasons = RecommendationRules.reasons(scan.category, answers, userAge.value)
        history.updateCondition(
            scan.id,
            info.copy(answers = answers, baseUrgency = base, urgency = RecommendationRules.urgency(base, reasons))
        )
    }

    // ---- Daily sun care -----------------------------------------------------------------

    private val _uv = MutableStateFlow<UvState?>(null)
    val uv: StateFlow<UvState?> = _uv.asStateFlow()

    val sunCity: StateFlow<String?> = settings.sunCity.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setSunCity(city: City) = viewModelScope.launch {
        settings.setSunCity(city.name)
        refreshUv(city)
    }

    fun refreshUv(city: City? = null) = viewModelScope.launch {
        val chosen = city ?: settings.sunCity.first()?.let { name -> City.entries.find { it.name == name } } ?: return@launch
        _uv.value = UvState(chosen, null, null, loading = true, failed = false)
        UvClient.todayMaxUv(chosen).fold(
            onSuccess = { _uv.value = UvState(chosen, it, UvLevel.of(it), loading = false, failed = false) },
            onFailure = { _uv.value = UvState(chosen, null, null, loading = false, failed = true) }
        )
    }

    fun setSunReminder(on: Boolean) = viewModelScope.launch {
        settings.setSunReminder(on)
        Reminders.setSunReminder(app, on)
    }

    init {
        refreshUv()
    }

    // ---- Delete everything --------------------------------------------------------------

    fun deleteAllData(onDone: () -> Unit) = viewModelScope.launch {
        Reminders.cancelAll(app)
        history.deleteEverything()
        settings.clearAll()
        _uv.value = null
        onDone()
    }

    companion object {
        const val GUIDE_LAUNCHES = 3
    }
}


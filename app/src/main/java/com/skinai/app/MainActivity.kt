package com.skinai.app

import android.os.Bundle
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import com.skinai.app.util.LanguageManager
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.skinai.app.navigation.SkinAINavHost
import com.skinai.app.ui.screens.LockScreen
import com.skinai.app.ui.theme.AppPalette
import com.skinai.app.ui.theme.AppThemeMode
import com.skinai.app.ui.theme.SkinAITheme

class MainActivity : AppCompatActivity() {

    private val viewModel: AppViewModel by viewModels()

    // Lock again whenever the whole app goes to the background (only matters if app lock is on)
    private val appLifecycle = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) = viewModel.lock()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // After super.onCreate: on Android 12 and older, AppCompat loads the saved language here,
        // so a user who picked Urdu keeps it; anyone else gets English, whatever the phone's language.
        LanguageManager.applyDefaultIfNotChosen()
        // Keep the splash until settings are read, so the intro or lock screen doesn't flash
        splash.setKeepOnScreenCondition {
            viewModel.onboardingComplete.value == null || viewModel.appLockEnabled.value == null
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(appLifecycle)
        setContent { SkinAIApp(viewModel) }
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(appLifecycle)
        super.onDestroy()
    }
}

@Composable
fun SkinAIApp(viewModel: AppViewModel) {
    val themeModeString by viewModel.themeModeString.collectAsState()
    val colorTheme by viewModel.colorTheme.collectAsState()
    val onboarding by viewModel.onboardingComplete.collectAsState()
    val lockEnabled by viewModel.appLockEnabled.collectAsState()
    val locked by viewModel.locked.collectAsState()
    val themeMode = when (themeModeString) {
        "light" -> AppThemeMode.LIGHT
        "dark" -> AppThemeMode.DARK
        else -> AppThemeMode.SYSTEM
    }
    SkinAITheme(themeMode = themeMode, palette = AppPalette.fromKey(colorTheme)) {
        Surface(modifier = Modifier.fillMaxSize()) {
            val done = onboarding
            // Until settings are read the splash is still showing, so draw nothing
            if (done != null && lockEnabled != null) {
                Box(Modifier.fillMaxSize()) {
                    // The lock sits on top, so the user returns to the same screen after unlocking
                    SkinAINavHost(viewModel = viewModel, onboardingDone = done)
                    if (lockEnabled == true && locked) LockScreen(onUnlocked = { viewModel.unlock() })
                }
            }
        }
    }
}

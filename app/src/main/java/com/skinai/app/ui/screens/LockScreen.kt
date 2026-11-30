package com.skinai.app.ui.screens

import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.skinai.app.R
import com.skinai.app.ui.components.BrandRow
import com.skinai.app.ui.components.PrimaryButton
import com.skinai.app.ui.theme.Derm

/** Covers the app until the user passes fingerprint, face or device PIN. */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val title = stringResource(R.string.lock_title)
    val cancel = stringResource(R.string.cancel)
    fun prompt() {
        val activity = context as? FragmentActivity ?: return
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setAllowedAuthenticators(lockAuthenticators())
            .apply { if (android.os.Build.VERSION.SDK_INT < 30) setNegativeButtonText(cancel) }
            .build()
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onUnlocked()
        }).authenticate(info)
    }
    LaunchedEffect(Unit) { prompt() }
    // Back must not reach the screens underneath while locked
    androidx.activity.compose.BackHandler { }

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            // Swallow every touch so nothing underneath can be used while locked
            .pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            BrandRow()
            Icon(
                Icons.Rounded.Lock, contentDescription = null, tint = Derm.colors.teal.content,
                modifier = Modifier.size(88.dp).clip(CircleShape).background(Derm.colors.teal.container).padding(24.dp)
            )
            Text(stringResource(R.string.lock_body), textAlign = TextAlign.Center, color = Derm.colors.muted)
            PrimaryButton(stringResource(R.string.lock_unlock), { prompt() }, Modifier.fillMaxWidth())
        }
    }
}

package com.skinai.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skinai.app.R
import com.skinai.app.ui.components.BrandRow
import com.skinai.app.ui.components.PrimaryButton
import com.skinai.app.ui.components.SkinIllustration
import com.skinai.app.ui.components.SpotKind
import com.skinai.app.ui.theme.Derm
import com.skinai.app.util.AppLanguage
import com.skinai.app.util.LanguageManager
import kotlinx.coroutines.launch

/** Three intro cards, shown once on first launch. The last one sets the app language. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IntroScreen(onFinished: () -> Unit) {
    val pager = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            when (page) {
                0 -> IntroPage(
                    title = stringResource(R.string.intro1_title),
                    body = stringResource(R.string.intro1_body),
                    onSkip = onFinished
                ) {
                    Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                        SkinIllustration(SpotKind.PINK_SPOTS, Modifier.size(220.dp), dashedRing = true)
                    }
                }
                1 -> IntroPage(
                    title = stringResource(R.string.intro2_title),
                    body = stringResource(R.string.intro2_body),
                    onSkip = onFinished
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PhotoCard(Modifier.rotate(-6f), big = true)
                        PhotoCard(Modifier.rotate(5f), big = false)
                    }
                }
                else -> PrivacyPage()
            }
        }

        // Dots and the button
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val stepLabel = stringResource(R.string.intro_step, pager.currentPage + 1, 3)
            Row(Modifier.semantics { contentDescription = stepLabel }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { i ->
                    Box(
                        Modifier.height(8.dp).width(if (i == pager.currentPage) 24.dp else 8.dp).clip(CircleShape)
                            .background(if (i == pager.currentPage) MaterialTheme.colorScheme.onBackground else Derm.colors.line)
                    )
                }
            }
            val last = pager.currentPage == 2
            PrimaryButton(
                text = stringResource(if (last) R.string.intro_get_started else R.string.intro_next),
                onClick = { if (last) onFinished() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun IntroPage(title: String, body: String, onSkip: () -> Unit, art: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().weight(1.15f).background(Derm.colors.hero).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BrandRow(onDark = true)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onSkip) { Text(stringResource(R.string.intro_skip), color = Color(0xFFC3D3D0), fontWeight = FontWeight.Bold) }
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { art() }
        }
        Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 28.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(body, style = MaterialTheme.typography.bodyLarge, color = Derm.colors.muted)
        }
    }
}

@Composable
private fun PhotoCard(modifier: Modifier, big: Boolean) {
    Column(
        modifier.width(140.dp).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFB5815C)), contentAlignment = Alignment.Center) {
            SkinIllustration(SpotKind.PINK_SPOTS, Modifier.size(if (big) 130.dp else 110.dp))
        }
        Box(Modifier.width(if (big) 64.dp else 48.dp).height(10.dp).clip(CircleShape).background(if (big) Color(0xFFC3CFCC) else Color(0xFF1F6B62)))
    }
}

@Composable
private fun PrivacyPage() {
    val current = LanguageManager.getCurrentLanguage()
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(0.8f).background(Derm.colors.hero).statusBarsPadding(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(120.dp).clip(CircleShape).background(Color(0xFF1B3338)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFDCEBE7), modifier = Modifier.size(56.dp))
            }
        }
        Column(Modifier.fillMaxWidth().weight(1.2f).padding(horizontal = 28.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.intro3_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            IconLine(Icons.Rounded.Lock, stringResource(R.string.intro3_private))
            IconLine(Icons.Rounded.Info, stringResource(R.string.intro3_not_diagnosis))
            Text(stringResource(R.string.intro3_language), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == current
                    Box(
                        Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Derm.colors.teal.container else MaterialTheme.colorScheme.surface)
                            .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.secondary else Derm.colors.line, RoundedCornerShape(14.dp))
                            .then(Modifier.semantics { contentDescription = lang.displayName })
                            .clickable(role = Role.RadioButton) { if (!selected) LanguageManager.setLanguage(lang) },
                        contentAlignment = Alignment.Center
                    ) { Text(lang.displayName, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }
                }
            }
        }
    }
}

@Composable
private fun IconLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp).padding(top = 2.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}

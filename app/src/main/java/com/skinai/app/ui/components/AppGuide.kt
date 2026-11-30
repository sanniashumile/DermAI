package com.skinai.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skinai.app.R
import com.skinai.app.ui.theme.Derm

/** Names of the parts of the app the guide points at. */
object GuideTargets {
    const val MOLE = "mole"
    const val GENERAL = "general"
    const val COSMETIC = "cosmetic"
    const val SUN = "sun"
    const val TAB_SPOTS = "tab_spots"
    const val TAB_LEARN = "tab_learn"
    const val TAB_ME = "tab_me"
}

/** Where each guide target is on screen (window coordinates). Filled by [guideTarget]. */
val LocalGuideTargets = staticCompositionLocalOf<SnapshotStateMap<String, Rect>?> { null }

/** Marks this element so the guide can highlight it. */
fun Modifier.guideTarget(key: String): Modifier = composed {
    val targets = LocalGuideTargets.current
    if (targets == null) this else onGloballyPositioned { targets[key] = it.boundsInWindow() }
}

private data class GuideStep(val target: String?, @StringRes val title: Int, @StringRes val body: Int)

/** The whole app, in the order a new user meets it. A step without a target shows its card in the middle. */
private val STEPS = listOf(
    GuideStep(GuideTargets.MOLE, R.string.guide_mole_title, R.string.guide_mole_body),
    GuideStep(GuideTargets.GENERAL, R.string.guide_general_title, R.string.guide_general_body),
    GuideStep(GuideTargets.COSMETIC, R.string.guide_cosmetic_title, R.string.guide_cosmetic_body),
    GuideStep(null, R.string.guide_result_title, R.string.guide_result_body),
    GuideStep(null, R.string.guide_heatmap_title, R.string.guide_heatmap_body),
    GuideStep(null, R.string.guide_report_title, R.string.guide_report_body),
    GuideStep(GuideTargets.SUN, R.string.guide_sun_title, R.string.guide_sun_body),
    GuideStep(GuideTargets.TAB_SPOTS, R.string.guide_spots_title, R.string.guide_spots_body),
    GuideStep(GuideTargets.TAB_LEARN, R.string.guide_learn_title, R.string.guide_learn_body),
    GuideStep(GuideTargets.TAB_ME, R.string.guide_me_title, R.string.guide_me_body)
)

/**
 * Guide over the whole screen: dims everything, cuts a window around one part of the app at a time
 * and explains it. Next goes on; Skip closes it.
 */
@Composable
fun AppGuide(onDone: () -> Unit) {
    val targets = LocalGuideTargets.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val current = STEPS[step]
    val target = current.target?.let { targets?.get(it) }
        ?.takeIf { it.width > 0f && it.height > 0f }
        ?.translate(-origin)
    val density = LocalDensity.current
    val pad = with(density) { 6.dp.toPx() }
    val corner = with(density) { 22.dp.toPx() }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            // Swallow taps so the screen behind cannot be used while the guide is open
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        val heightPx = with(density) { maxHeight.toPx() }
        Canvas(Modifier.fillMaxSize()) {
            val dim = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                target?.let { addRoundRect(RoundRect(it.inflate(pad), CornerRadius(corner))) }
            }
            drawPath(dim, Color(0xCC0B1A1D))
            target?.let {
                val r = it.inflate(pad)
                drawRoundRect(Color.White, topLeft = r.topLeft, size = r.size, cornerRadius = CornerRadius(corner), style = Stroke(width = 3f))
            }
        }

        // Card below the highlight, or above it when there is no room below, or in the middle with no highlight
        val cardModifier = when {
            target == null -> Modifier.align(Alignment.Center)
            target.bottom + pad < heightPx * 0.62f ->
                Modifier.padding(top = with(density) { (target.bottom + pad).toDp() } + 12.dp)
            else -> Modifier.align(Alignment.BottomCenter)
                .padding(bottom = with(density) { (heightPx - target.top + pad).toDp() } + 12.dp)
        }

        Column(
            cardModifier.padding(horizontal = 20.dp).fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.guide_step, step + 1, STEPS.size), style = MaterialTheme.typography.labelMedium, color = Derm.colors.muted)
            Text(stringResource(current.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(current.body), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDone) { Text(stringResource(R.string.guide_skip)) }
                Spacer(Modifier.weight(1f))
                if (step > 0) TextButton(onClick = { step-- }) { Text(stringResource(R.string.guide_back)) }
                val last = step == STEPS.lastIndex
                Button(onClick = { if (last) onDone() else step++ }) {
                    Text(stringResource(if (last) R.string.guide_done else R.string.guide_next), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

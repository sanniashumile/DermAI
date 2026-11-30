package com.skinai.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skinai.app.R
import com.skinai.app.data.model.UrgencyLevel
import com.skinai.app.ui.theme.Derm
import com.skinai.app.ui.theme.SkinScale
import com.skinai.app.ui.theme.Tint

/** The logo mark: the six skin tones in a row. */
@Composable
fun SkinScaleMark(modifier: Modifier = Modifier, width: Dp = 30.dp, height: Dp = 22.dp) {
    Row(modifier.size(width, height).clip(RoundedCornerShape(6.dp))) {
        SkinScale.forEach { Box(Modifier.weight(1f).height(height).background(it)) }
    }
}

@Composable
fun BrandRow(modifier: Modifier = Modifier, onDark: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        SkinScaleMark()
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (onDark) Color.White else MaterialTheme.colorScheme.onBackground
        )
    }
}

/** A plain white (or tinted) card with the app's rounded corners. */
@Composable
fun DermCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    bordered: Boolean = color == MaterialTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(20.dp),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    var m = modifier.fillMaxWidth().clip(shape).background(color)
    if (bordered) m = m.border(1.dp, Derm.colors.line, shape)
    if (onClick != null) m = m.clickable(role = Role.Button, onClick = onClick)
    Column(m.padding(contentPadding), content = content)
}

/** Main action: ink (or light teal in dark mode) with white text. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.Bold)
    }
}

/** Secondary action on a soft tint (teal by default) instead of plain white. */
@Composable
fun TintButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Tint = Derm.colors.teal,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = tint.container, contentColor = tint.content),
        elevation = null
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun Pill(text: String, tint: Tint, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.clip(CircleShape).background(tint.container).padding(horizontal = 10.dp, vertical = 4.dp),
        color = tint.content,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
}

/** One row of the "how sure the model is" list. */
@Composable
fun ScoreBar(label: String, value: Float, strong: Boolean) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(
                Modifier.fillMaxWidth(value.coerceIn(0.02f, 1f)).height(8.dp).clip(CircleShape)
                    .background(if (strong) MaterialTheme.colorScheme.onSurface else Derm.colors.muted)
            )
        }
    }
}

@Composable
fun BulletList(items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach {
            Row {
                Text("•", modifier = Modifier.width(16.dp), style = MaterialTheme.typography.bodyMedium)
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** A row that opens to show more. */
@Composable
fun ExpandableRow(title: String, content: @Composable () -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, tint = Derm.colors.muted)
        }
        AnimatedVisibility(open) {
            Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { content() }
        }
    }
}

// ---- Urgency ----------------------------------------------------------------------------

@Composable
fun urgencyTint(urgency: UrgencyLevel): Tint = when (urgency) {
    UrgencyLevel.LOW -> Derm.colors.green
    UrgencyLevel.MONITOR -> Derm.colors.amber
    UrgencyLevel.SEE_SOON -> Derm.colors.orange
    UrgencyLevel.URGENT -> Derm.colors.red
}

@StringRes
fun urgencyTitle(urgency: UrgencyLevel): Int = when (urgency) {
    UrgencyLevel.LOW -> R.string.urgency_low_title
    UrgencyLevel.MONITOR -> R.string.urgency_monitor_title
    UrgencyLevel.SEE_SOON -> R.string.urgency_soon_title
    UrgencyLevel.URGENT -> R.string.urgency_urgent_title
}

@StringRes
fun urgencyAdvice(urgency: UrgencyLevel): Int = when (urgency) {
    UrgencyLevel.LOW -> R.string.urgency_low_body
    UrgencyLevel.MONITOR -> R.string.urgency_monitor_body
    UrgencyLevel.SEE_SOON -> R.string.urgency_soon_body
    UrgencyLevel.URGENT -> R.string.urgency_urgent_body
}

// ---- Illustration --------------------------------------------------------------------

enum class SpotKind { PINK_SPOTS, MOLE }

/**
 * A drawn piece of skin, used where there is no real photo yet (intro, home).
 * Real scans always show the user's own photo.
 */
@Composable
fun SkinIllustration(kind: SpotKind, modifier: Modifier = Modifier, dashedRing: Boolean = false) {
    Canvas(modifier) {
        val s = size.minDimension / 150f
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFC99470), Color(0xFFA9744F)), center = p(60f, 52f), radius = 120f * s),
            radius = 75f * s, center = p(75f, 75f)
        )
        listOf(30f to 40f, 48f to 112f, 110f to 38f, 120f to 100f, 100f to 124f).forEach { (x, y) ->
            drawCircle(Color(0x598A5A3C), radius = 1.2f * s, center = p(x, y))
        }
        when (kind) {
            SpotKind.PINK_SPOTS -> listOf(
                Triple(70f, 68f, 20f), Triple(102f, 88f, 12f), Triple(52f, 98f, 10f), Triple(96f, 52f, 7f), Triple(78f, 108f, 6f)
            ).forEach { (x, y, r) -> pinkSpot(p(x, y), r * s) }
            SpotKind.MOLE -> mole(s)
        }
        if (dashedRing) {
            drawCircle(
                Color.White.copy(alpha = 0.75f), radius = 58f * s, center = p(75f, 75f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 3f * s,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f * s, 10f * s))
                )
            )
        }
    }
}

private fun DrawScope.pinkSpot(center: Offset, radius: Float) {
    drawOval(
        Brush.radialGradient(
            0f to Color(0xFFC9505E), 0.6f to Color(0xFFDB7B83), 1f to Color(0x00E9A3A3),
            center = center, radius = radius * 1.1f
        ),
        topLeft = Offset(center.x - radius, center.y - radius * 0.85f),
        size = Size(radius * 2, radius * 1.7f)
    )
}

private fun DrawScope.mole(s: Float) {
    // Irregular mole outline (same shape as the design files), in a 150-unit box
    val path = Path().apply {
        moveTo(60f * s, 58f * s)
        cubicTo(69f * s, 49f * s, 86f * s, 50f * s, 93f * s, 59f * s)
        cubicTo(100f * s, 67f * s, 99f * s, 79f * s, 93f * s, 87f * s)
        cubicTo(86f * s, 96f * s, 72f * s, 98f * s, 62f * s, 92f * s)
        cubicTo(52f * s, 86f * s, 50f * s, 68f * s, 60f * s, 58f * s)
        close()
    }
    drawPath(
        path,
        Brush.radialGradient(
            0f to Color(0xFF2A1910), 0.65f to Color(0xFF4A2E1E), 1f to Color(0xD96B4430),
            center = Offset(74f * s, 70f * s), radius = 30f * s
        )
    )
}

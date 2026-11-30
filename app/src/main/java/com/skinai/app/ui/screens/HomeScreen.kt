package com.skinai.app.ui.screens

import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import com.skinai.app.data.offline.OfflineContentRepository
import com.skinai.app.data.offline.SkinRoutine
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Button
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.skinai.app.data.offline.displayInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.skinai.app.R
import com.skinai.app.UvState
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.model.ScanResult
import com.skinai.app.data.model.SpotWithScans
import com.skinai.app.network.UvLevel
import com.skinai.app.ui.components.BrandRow
import com.skinai.app.ui.components.DermCard
import com.skinai.app.ui.components.GuideTargets
import com.skinai.app.ui.components.guideTarget
import com.skinai.app.ui.components.Pill
import com.skinai.app.ui.components.SkinIllustration
import com.skinai.app.ui.components.SpotKind
import com.skinai.app.ui.theme.Derm
import com.skinai.app.ui.theme.Tint
import com.skinai.app.util.bodyAreaName
import java.util.Calendar

@Composable
fun HomeScreen(
    routineLabel: String?,
    routineDoneToday: Set<String>,
    onToggleRoutine: (String) -> Unit,
    onRemoveRoutine: () -> Unit,
    userName: String?,
    spots: List<SpotWithScans>,
    recentScans: List<ScanResult>,
    uv: UvState?,
    onScan: (ScanCategory) -> Unit,
    onOpenSpot: (Long) -> Unit,
    onOpenScan: (Long) -> Unit,
    onSeeAllSpots: () -> Unit,
    onOpenMe: () -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandRow()
                Spacer(Modifier.weight(1f))
                Pill(stringResource(R.string.home_mode_offline), Derm.colors.teal)
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onOpenMe,
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Derm.colors.teal.container)
                ) { Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.me_title), tint = Derm.colors.teal.content) }
            }
        }

        item {
            Column(Modifier.padding(top = 12.dp, bottom = 6.dp)) {
                val greeting = stringResource(greetingRes())
                Text(
                    if (userName.isNullOrBlank()) greeting else "$greeting, $userName",
                    style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted
                )
                Text(stringResource(R.string.home_question), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            }
        }

        // Main scan
        item {
            Row(
                Modifier.fillMaxWidth()
                    .guideTarget(GuideTargets.MOLE)
                    .clip(RoundedCornerShape(24.dp)).background(Derm.colors.hero)
                    .clickable(role = Role.Button) { onScan(ScanCategory.MOLE_CHECK) }.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkinIllustration(SpotKind.PINK_SPOTS, Modifier.size(76.dp), dashedRing = true)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.category_mole_title), style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(stringResource(R.string.category_mole_subtitle), style = MaterialTheme.typography.bodySmall, color = Color(0xFFC3D3D0))
                    Text(
                        stringResource(R.string.home_start_scan),
                        modifier = Modifier.padding(top = 6.dp).clip(CircleShape).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp),
                        color = Derm.colors.hero, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CategoryTile(
                    Modifier.weight(1f).guideTarget(GuideTargets.GENERAL), Icons.Rounded.Healing, Derm.colors.pink,
                    stringResource(R.string.category_general_title), stringResource(R.string.category_general_subtitle)
                ) { onScan(ScanCategory.GENERAL_CHECK) }
                CategoryTile(
                    Modifier.weight(1f).guideTarget(GuideTargets.COSMETIC), Icons.Rounded.AutoAwesome, Derm.colors.sand,
                    stringResource(R.string.category_cosmetic_title), stringResource(R.string.category_cosmetic_subtitle)
                ) { onScan(ScanCategory.COSMETIC_CHECK) }
            }
        }

        // Daily skin care routine, set from a Cosmetic result
        if (SkinRoutine.supports(routineLabel)) {
            item { RoutineCard(routineLabel!!, routineDoneToday, onToggleRoutine, onRemoveRoutine) }
        }

        // Daily sun care
        item { Box(Modifier.guideTarget(GuideTargets.SUN)) { SunCard(uv, onOpenMe) } }

        // Spots being tracked, or recent scans for new users
        if (spots.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.home_watching), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = onSeeAllSpots) { Text(stringResource(R.string.home_see_all), fontWeight = FontWeight.Bold) }
                }
            }
            item {
                DermCard(contentPadding = PaddingValues(0.dp)) {
                    spots.take(3).forEachIndexed { i, s ->
                        if (i > 0) HorizontalDivider(color = Derm.colors.line)
                        val due = s.isDue()
                        ThumbRow(
                            photo = s.latest?.imagePath,
                            title = bodyAreaName(context, s.spot.bodyArea),
                            subtitle = if (due) stringResource(R.string.spot_due_now) else stringResource(R.string.spot_due_in, s.daysUntilDue().toInt()),
                            pill = if (due) stringResource(R.string.spot_pill_due) else stringResource(R.string.spot_pill_tracking),
                            pillTint = if (due) Derm.colors.amber else Derm.colors.green
                        ) { onOpenSpot(s.spot.id) }
                    }
                }
            }
        } else if (recentScans.isNotEmpty()) {
            item { Text(stringResource(R.string.home_recent), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
            item {
                DermCard(contentPadding = PaddingValues(0.dp)) {
                    recentScans.take(3).forEachIndexed { i, scan ->
                        if (i > 0) HorizontalDivider(color = Derm.colors.line)
                        ThumbRow(
                            photo = scan.imagePath,
                            title = scan.displayInfo(context).displayName,
                            subtitle = formatDate(scan.timestamp),
                            pill = null,
                            pillTint = Derm.colors.teal
                        ) { onOpenScan(scan.id) }
                    }
                }
            }
        }

        item {
            Text(
                stringResource(R.string.home_disclaimer),
                style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}


/** Today's skin care checklist: morning and night items, ticks reset every day. */
@Composable
private fun RoutineCard(label: String, done: Set<String>, onToggle: (String) -> Unit, onRemove: () -> Unit) {
    val items = remember(label) { SkinRoutine.itemsFor(label) }
    val concern = remember(label) { OfflineContentRepository.get(ScanCategory.COSMETIC_CHECK, label).displayName }
    var confirmRemove by remember { mutableStateOf(false) }
    DermCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.routine_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.routine_for, concern), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
            }
            Text(
                stringResource(R.string.routine_progress, items.count { it.id in done }, items.size),
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary
            )
        }
        listOf(SkinRoutine.Time.MORNING to R.string.routine_morning, SkinRoutine.Time.NIGHT to R.string.routine_night).forEach { (time, title) ->
            Text(stringResource(title), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            items.filter { it.time == time }.forEach { item ->
                Row(
                    Modifier.fillMaxWidth().toggleable(value = item.id in done, role = Role.Checkbox) { onToggle(item.id) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = item.id in done, onCheckedChange = null, modifier = Modifier.padding(end = 8.dp, top = 6.dp, bottom = 6.dp))
                    Text(stringResource(item.text), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text(stringResource(R.string.routine_note), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted, modifier = Modifier.padding(top = 8.dp))
        TextButton(onClick = { confirmRemove = true }) { Text(stringResource(R.string.routine_remove)) }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.routine_remove)) },
            text = { Text(stringResource(R.string.routine_remove_body)) },
            confirmButton = { TextButton(onClick = { confirmRemove = false; onRemove() }) { Text(stringResource(R.string.routine_remove), fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun CategoryTile(modifier: Modifier, icon: ImageVector, tint: Tint, title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier.heightIn(min = 120.dp).clip(RoundedCornerShape(20.dp)).background(tint.container)
            .clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint.content, modifier = Modifier.size(28.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
    }
}

@Composable
private fun SunCard(uv: UvState?, onSetCity: () -> Unit) {
    val tint = when (uv?.level) {
        null, UvLevel.LOW -> Derm.colors.green
        UvLevel.MODERATE -> Derm.colors.amber
        UvLevel.HIGH -> Derm.colors.orange
        UvLevel.VERY_HIGH, UvLevel.EXTREME -> Derm.colors.red
    }
    DermCard(color = if (uv?.level != null) tint.container else MaterialTheme.colorScheme.surface, onClick = if (uv == null) onSetCity else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = if (uv?.level != null) tint.content else MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                when {
                    uv == null -> {
                        Text(stringResource(R.string.sun_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.sun_set_city), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
                    }
                    uv.loading -> Text(stringResource(R.string.sun_loading, uv.city.displayName), style = MaterialTheme.typography.bodyMedium)
                    uv.failed || uv.uv == null || uv.level == null ->
                        Text(stringResource(R.string.sun_failed, uv.city.displayName), style = MaterialTheme.typography.bodyMedium)
                    else -> {
                        Text(
                            stringResource(R.string.sun_today, uv.city.displayName, uv.uv.toInt(), stringResource(uvLevelName(uv.level))),
                            fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge, color = tint.content
                        )
                        Text(stringResource(uvAdvice(uv.level)), style = MaterialTheme.typography.bodySmall, color = tint.content)
                    }
                }
            }
        }
    }
}

@Composable
fun ThumbRow(photo: String?, title: String, subtitle: String, pill: String?, pillTint: Tint, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            if (!photo.isNullOrBlank()) {
                AsyncImage(model = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
        }
        if (pill != null) Pill(pill, pillTint)
    }
}

private fun greetingRes(): Int = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> R.string.greeting_morning
    in 12..16 -> R.string.greeting_afternoon
    else -> R.string.greeting_evening
}

fun uvLevelName(level: UvLevel): Int = when (level) {
    UvLevel.LOW -> R.string.uv_low
    UvLevel.MODERATE -> R.string.uv_moderate
    UvLevel.HIGH -> R.string.uv_high
    UvLevel.VERY_HIGH -> R.string.uv_very_high
    UvLevel.EXTREME -> R.string.uv_extreme
}

fun uvAdvice(level: UvLevel): Int = when (level) {
    UvLevel.LOW -> R.string.uv_advice_low
    UvLevel.MODERATE -> R.string.uv_advice_moderate
    else -> R.string.uv_advice_high
}

fun formatDate(millis: Long): String =
    java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(millis))

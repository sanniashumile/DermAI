package com.skinai.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.skinai.app.data.offline.displayInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.skinai.app.AppViewModel
import com.skinai.app.R
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.model.SpotWithScans
import com.skinai.app.data.model.ScanResult
import com.skinai.app.ml.SpotMeasure
import com.skinai.app.ui.components.DermCard
import com.skinai.app.ui.components.PrimaryButton
import com.skinai.app.ui.components.SectionTitle
import com.skinai.app.ui.components.TintButton
import com.skinai.app.ui.components.BackTopBar
import com.skinai.app.ui.theme.Derm
import com.skinai.app.util.bodyAreaName

/** The "My spots" tab: a body map and every tracked spot, soonest re-check first. */
@Composable
fun SpotsScreen(spots: List<SpotWithScans>, onOpenSpot: (Long) -> Unit, onNewScan: () -> Unit) {
    val context = LocalContext.current
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.spots_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                PrimaryButton(stringResource(R.string.spots_new), onNewScan, icon = Icons.Rounded.Add)
            }
        }
        if (spots.isEmpty()) {
            item {
                DermCard {
                    Text(stringResource(R.string.spots_empty_title), fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.spots_empty_body), style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted)
                }
            }
        } else {
            item {
                DermCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BodyMap(spots, Modifier.width(110.dp).height(190.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(
                            stringResource(R.string.spots_summary, spots.size, spots.count { it.isDue() }),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            item {
                DermCard(contentPadding = PaddingValues(0.dp)) {
                    spots.forEachIndexed { i, s ->
                        if (i > 0) HorizontalDivider(color = Derm.colors.line)
                        val due = s.isDue()
                        ThumbRow(
                            photo = s.latest?.imagePath,
                            title = bodyAreaName(context, s.spot.bodyArea) + if (s.spot.note.isNotBlank()) " (${s.spot.note})" else "",
                            subtitle = if (due) stringResource(R.string.spot_due_now) else stringResource(R.string.spot_due_in, s.daysUntilDue().toInt()),
                            pill = stringResource(R.string.spot_checks, s.scans.size),
                            pillTint = if (due) Derm.colors.amber else Derm.colors.teal
                        ) { onOpenSpot(s.spot.id) }
                    }
                }
            }
        }
    }
}

/** A simple front-facing figure with a dot for each tracked spot; due spots are highlighted. */
@Composable
fun BodyMap(spots: List<SpotWithScans>, modifier: Modifier) {
    val figure = MaterialTheme.colorScheme.surfaceVariant
    val outline = Derm.colors.line
    val dot = MaterialTheme.colorScheme.secondary
    val dueDot = Color(0xFFC77700)
    val label = stringResource(R.string.spots_map_label, spots.size)
    Canvas(modifier.semantics { contentDescription = label }) {
        val w = size.width
        val h = size.height
        fun part(x: Float, y: Float, pw: Float, ph: Float, r: Float) {
            drawRoundRect(figure, Offset(x * w, y * h), Size(pw * w, ph * h), CornerRadius(r * w))
            drawRoundRect(outline, Offset(x * w, y * h), Size(pw * w, ph * h), CornerRadius(r * w), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
        }
        drawCircle(figure, 0.12f * w, Offset(0.5f * w, 0.08f * h))
        part(0.33f, 0.18f, 0.34f, 0.34f, 0.14f)   // body
        part(0.15f, 0.20f, 0.13f, 0.34f, 0.07f)   // right arm (viewer's left)
        part(0.72f, 0.20f, 0.13f, 0.34f, 0.07f)   // left arm
        part(0.35f, 0.50f, 0.13f, 0.47f, 0.07f)   // right leg
        part(0.52f, 0.50f, 0.13f, 0.47f, 0.07f)   // left leg
        spots.forEach { s ->
            val c = Offset(s.spot.bodyArea.x * w, s.spot.bodyArea.y * h)
            val color = if (s.isDue()) dueDot else dot
            drawCircle(color.copy(alpha = 0.22f), 0.09f * w, c)
            drawCircle(color, 0.045f * w, c)
        }
    }
}

/**
 * Size, shape and colour of the spot in the first photo against the latest, measured from the
 * photos (see [SpotMeasure]). A change can also come from distance or light, so the wording
 * says "looks" rather than "is".
 */
/**
 * Cosmetic progress: the main concern the scan found first and now. The scan names the most
 * visible concern; it does not measure how much of it there is, so the photos are the real check.
 */
@Composable
private fun CosmeticProgressCard(first: ScanResult, latest: ScanResult) {
    val context = LocalContext.current
    fun name(scan: ScanResult) = if (scan.isInconclusive) context.getString(R.string.result_no_answer) else scan.displayInfo(context).displayName
    DermCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.progress_first), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted)
            Text(name(first), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = Derm.colors.line, modifier = Modifier.padding(vertical = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.progress_latest), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted)
            Text(name(latest), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        val same = !first.isInconclusive && !latest.isInconclusive && first.predictedLabel == latest.predictedLabel
        Text(
            stringResource(if (same) R.string.progress_same_concern else R.string.progress_changed_concern),
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.progress_note), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
    }
}

@Composable
private fun ChangeCard(first: ScanResult, latest: ScanResult, viewModel: AppViewModel) {
    val result by produceState<Pair<Boolean, SpotMeasure.Comparison?>>(false to null, first.id, latest.id) {
        value = true to viewModel.compareSpotPhotos(first, latest)
    }
    val (done, comparison) = result
    DermCard {
        when {
            !done -> Text(stringResource(R.string.compare_measuring), style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted)
            comparison == null -> Text(stringResource(R.string.compare_unavailable), style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted)
            else -> {
                ChangeRow(stringResource(R.string.compare_size), comparison.size, isSize = true)
                HorizontalDivider(color = Derm.colors.line, modifier = Modifier.padding(vertical = 8.dp))
                ChangeRow(stringResource(R.string.compare_shape), comparison.shape)
                HorizontalDivider(color = Derm.colors.line, modifier = Modifier.padding(vertical = 8.dp))
                ChangeRow(stringResource(R.string.compare_colour), comparison.colour)
                val changed = listOf(comparison.size, comparison.shape, comparison.colour)
                    .any { it != SpotMeasure.Change.SAME && it != SpotMeasure.Change.UNKNOWN }
                if (changed) {
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.compare_change_note), style = MaterialTheme.typography.bodySmall, color = Derm.colors.amber.content)
                }
            }
        }
    }
}

@Composable
private fun ChangeRow(label: String, change: SpotMeasure.Change, isSize: Boolean = false) {
    val text = stringResource(
        when (change) {
            SpotMeasure.Change.SAME -> if (isSize) R.string.compare_same_size else R.string.compare_no_change
            SpotMeasure.Change.LARGER -> R.string.compare_larger
            SpotMeasure.Change.SMALLER -> R.string.compare_smaller
            SpotMeasure.Change.DIFFERENT -> R.string.compare_different
            SpotMeasure.Change.DARKER -> R.string.compare_darker
            SpotMeasure.Change.LIGHTER -> R.string.compare_lighter
            SpotMeasure.Change.UNKNOWN -> R.string.compare_unknown
        }
    )
    val flagged = change != SpotMeasure.Change.SAME && change != SpotMeasure.Change.UNKNOWN
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            text, style = MaterialTheme.typography.bodyMedium,
            color = if (flagged) Derm.colors.amber.content else Derm.colors.muted,
            fontWeight = if (flagged) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/** One tracked spot: first and latest photos side by side, every check, and reminder settings. */
@Composable
fun SpotDetailScreen(
    spotId: Long,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onCheckAgain: (ScanCategory, Long) -> Unit,
    onOpenScan: (Long) -> Unit
) {
    val context = LocalContext.current
    val spots by viewModel.spots.collectAsState()
    val s = spots.firstOrNull { it.spot.id == spotId }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { BackTopBar(s?.let { bodyAreaName(context, it.spot.bodyArea) } ?: "", onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(padding))
        } else {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val first = s.first
                val latest = s.latest
                if (first != null && latest != null) {
                    SectionTitle(stringResource(R.string.spot_then_now))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(first, latest).forEachIndexed { i, scan ->
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AsyncImage(
                                    model = scan.imagePath,
                                    contentDescription = stringResource(R.string.spot_photo_from, formatDate(scan.timestamp)),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                                Text(
                                    if (i == 1 && s.scans.size == 1) stringResource(R.string.spot_only_one) else formatDate(scan.timestamp),
                                    style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted
                                )
                            }
                        }
                    }
                    val cosmetic = s.spot.category == ScanCategory.COSMETIC_CHECK
                    // Size, shape and colour of one spot mean nothing for acne or wrinkles across a face
                    if (s.scans.size >= 2) {
                        if (cosmetic) CosmeticProgressCard(first, latest) else ChangeCard(first, latest, viewModel)
                    }
                    Text(
                        stringResource(if (cosmetic) R.string.spot_compare_hint_cosmetic else R.string.spot_compare_hint),
                        style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted
                    )
                }

                val due = s.isDue()
                DermCard(color = if (due) Derm.colors.amber.container else Derm.colors.teal.container) {
                    Text(
                        if (due) stringResource(R.string.spot_due_now) else stringResource(R.string.spot_due_in, s.daysUntilDue().toInt()),
                        fontWeight = FontWeight.Bold,
                        color = if (due) Derm.colors.amber.content else Derm.colors.teal.content
                    )
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(stringResource(R.string.spot_check_again), { onCheckAgain(s.spot.category, s.spot.id) }, Modifier.fillMaxWidth())
                }

                SectionTitle(stringResource(R.string.spot_reminder), Modifier.padding(top = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 4, 8).forEach { w ->
                        val selected = s.spot.reminderWeeks == w
                        TintButton(
                            stringResource(R.string.track_weeks, w), { viewModel.updateReminder(s.spot.id, w) }, Modifier.weight(1f),
                            tint = if (selected) com.skinai.app.ui.theme.Tint(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary) else Derm.colors.teal
                        )
                    }
                }

                SectionTitle(stringResource(R.string.spot_past_checks), Modifier.padding(top = 6.dp))
                DermCard(contentPadding = PaddingValues(0.dp)) {
                    s.scans.forEachIndexed { i, scan ->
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

                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(bottom = 24.dp)) {
                    Text(stringResource(R.string.spot_stop), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.spot_stop_title)) },
            text = { Text(stringResource(R.string.spot_stop_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteSpot(spotId)
                    onBack()
                }) { Text(stringResource(R.string.spot_stop), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

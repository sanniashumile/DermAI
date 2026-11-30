package com.skinai.app.ui.screens

import com.skinai.app.data.recommendation.RecommendationRules

import androidx.compose.material3.FilterChip

import kotlin.math.roundToInt

import com.skinai.app.ml.RiskRule

import android.Manifest
import android.os.Build
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.skinai.app.data.offline.SkinRoutine
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.skinai.app.data.offline.displayInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.skinai.app.AppViewModel
import com.skinai.app.R
import com.skinai.app.data.model.AnalysisSource
import com.skinai.app.data.model.BodyArea
import com.skinai.app.data.model.FitzpatrickType
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.model.ScanResult
import com.skinai.app.data.model.UrgencyLevel
import com.skinai.app.ui.components.rememberReportGate
import com.skinai.app.ui.components.BackTopBar
import com.skinai.app.ui.components.BulletList
import com.skinai.app.ui.components.DermCard
import com.skinai.app.ui.components.ExpandableRow
import com.skinai.app.ui.components.PrimaryButton
import com.skinai.app.ui.components.ScoreBar
import com.skinai.app.ui.components.SectionTitle
import com.skinai.app.ui.components.TintButton
import com.skinai.app.ui.components.urgencyAdvice
import com.skinai.app.ui.components.urgencyTint
import com.skinai.app.ui.components.urgencyTitle
import com.skinai.app.ui.theme.Derm
import com.skinai.app.ui.theme.SkinScale
import com.skinai.app.util.PdfReportGenerator
import com.skinai.app.util.Reminders
import com.skinai.app.util.bodyAreaName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun ResultScreen(
    scanId: Long,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onFindDoctor: (Long) -> Unit,
    onHeatmap: (Long) -> Unit,
    onOpenSpot: (Long) -> Unit
) {
    val scan by remember(scanId) { viewModel.observeScan(scanId) }.collectAsState(initial = null)
    val spots by viewModel.spots.collectAsState()
    val result = scan
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.result_title), onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (result == null) {
            Box(Modifier.fillMaxSize().padding(padding))
        } else {
        val spot = spots.firstOrNull { it.spot.id == result.spotId }
        // Loading a model to check this takes a moment, so do it off the main thread
        val heatmapAvailable by produceState(initialValue = false, result.id) {
            value = withContext(Dispatchers.Default) { viewModel.heatmapAvailable(result) }
        }
        ResultContent(
            result = result,
            spotAreaName = spot?.let { bodyAreaName(LocalContext.current, it.spot.bodyArea) },
            heatmapAvailable = heatmapAvailable,
            modifier = Modifier.padding(padding),
            viewModel = viewModel,
            onFindDoctor = { onFindDoctor(result.id) },
            onHeatmap = { onHeatmap(result.id) },
            onOpenSpot = { result.spotId?.let(onOpenSpot) }
        )
        }
    }
}

@Composable
private fun ResultContent(
    result: ScanResult,
    spotAreaName: String?,
    heatmapAvailable: Boolean,
    modifier: Modifier,
    viewModel: AppViewModel,
    onFindDoctor: () -> Unit,
    onHeatmap: () -> Unit,
    onOpenSpot: () -> Unit
) {
    val context = LocalContext.current
    val info = remember(result) { result.displayInfo(context) }
    val scope = rememberCoroutineScope()
    var showTrack by rememberSaveable { mutableStateOf(false) }
    val tts = rememberTts()

    val savedMsg = stringResource(R.string.result_report_saved)
    val failedMsg = stringResource(R.string.result_report_failed)
    val shareTitle = stringResource(R.string.result_share_report)
    // Name, age, gender and CNIC must be filled in before a report is made
    val reportGate = rememberReportGate(viewModel)
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            val timeline = result.spotId?.let { viewModel.spots.value.firstOrNull { s -> s.spot.id == it }?.scans } ?: emptyList()
            val ok = withContext(Dispatchers.IO) { PdfReportGenerator.saveTo(context, result, uri, timeline) }
            Toast.makeText(context, if (ok) savedMsg else failedMsg, Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Photo and context
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = result.imagePath, contentDescription = stringResource(R.string.result_photo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(spotAreaName ?: stringResource(categoryTitle(result.category)), fontWeight = FontWeight.Bold)
                    Text(formatDate(result.timestamp), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
                    Text(
                        stringResource(R.string.result_source_offline),
                        style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted
                    )
                }
            }
        }

        if (result.isInconclusive) {
            item {
                DermCard(color = Derm.colors.amber.container) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = Derm.colors.amber.content)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.result_inconclusive_title), fontWeight = FontWeight.Bold, color = Derm.colors.amber.content)
                            Text(stringResource(R.string.result_inconclusive_body), style = MaterialTheme.typography.bodySmall, color = Derm.colors.amber.content)
                        }
                    }
                }
            }
        }

        // Verdict (an unclear result shows no condition name)
        item {
            Column(Modifier.padding(top = 4.dp)) {
                if (!result.isInconclusive) {
                    Text(stringResource(R.string.result_most_likely), style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted)
                }
                Text(
                    if (result.isInconclusive) stringResource(R.string.result_no_answer) else info.displayName,
                    style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // How sure, plus explain / ask (not for unclear results: no guesses are shown)
        if (!result.isInconclusive) item {
            DermCard {
                if (result.allScores.size > 1) {
                    val top = result.allScores.entries.sortedByDescending { it.value }.take(3)
                    top.forEachIndexed { i, (label, value) ->
                        ScoreBar(com.skinai.app.data.offline.OfflineContentRepository.get(result.category, label).displayName, value, strong = i == 0)
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(stringResource(R.string.result_scores_note), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (heatmapAvailable) {
                        TintButton(stringResource(R.string.result_where_looked), onHeatmap, Modifier.weight(1f), icon = Icons.Rounded.Visibility)
                    }
                }
            }
        }

        // Quick questions: answers can raise the advice (RecommendationRules)
        val questions = RecommendationRules.questionsFor(result.category)
        if (questions.isNotEmpty()) item {
            QuestionsCard(questions, info.answers) { q, a -> viewModel.answerQuestion(result, q, a) }
        }

        // What to do next
        item {
            val tint = urgencyTint(info.urgency)
            DermCard(color = tint.container) {
                Text(stringResource(urgencyTitle(info.urgency)), style = MaterialTheme.typography.titleMedium, color = tint.content)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(urgencyAdvice(info.urgency)), style = MaterialTheme.typography.bodyMedium, color = tint.content)
                // Why the answers raised the advice
                val age by viewModel.userAge.collectAsState()
                val reasons = RecommendationRules.reasons(result.category, info.answers, age)
                    .filter { it.urgency.ordinal > (info.baseUrgency ?: info.urgency).ordinal }
                if (reasons.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    reasons.forEach { r ->
                        Text("•  " + stringResource(r.textRes), style = MaterialTheme.typography.bodySmall,
                            color = tint.content, fontWeight = FontWeight.SemiBold)
                    }
                }
                // Explain when the "see a doctor" rule, not the top answer, set the advice
                val rule = remember(result.category) { RiskRule.forCategory(context, result.category) }
                if (result.source == AnalysisSource.OFFLINE_MODEL && rule != null &&
                    (result.isInconclusive || result.predictedLabel !in rule.labels) && rule.isRaised(result.allScores)
                ) {
                    Spacer(Modifier.height(8.dp))
                    val pct = (rule.score(result.allScores) * 100).roundToInt()
                    Text(
                        if (result.isInconclusive) stringResource(R.string.result_risk_note_unclear, pct)
                        else stringResource(R.string.result_risk_note, info.displayName, pct),
                        style = MaterialTheme.typography.bodySmall, color = tint.content, fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(12.dp))
                val serious = info.urgency == UrgencyLevel.SEE_SOON || info.urgency == UrgencyLevel.URGENT
                if (serious) {
                    PrimaryButton(stringResource(R.string.doctor_find), onFindDoctor, Modifier.fillMaxWidth(), icon = Icons.Rounded.LocalHospital)
                    Spacer(Modifier.height(8.dp))
                }
                if (result.spotId != null) {
                    TintButton(stringResource(R.string.result_open_spot, spotAreaName ?: ""), onOpenSpot, Modifier.fillMaxWidth(), tint = tint)
                } else if (result.category == ScanCategory.MOLE_CHECK && !serious) {
                    // Low risk now is not "never": moles can change, so offer a check in 4 weeks
                    Text(stringResource(R.string.result_recheck_note), style = MaterialTheme.typography.bodySmall, color = tint.content)
                    Spacer(Modifier.height(8.dp))
                    TintButton(stringResource(R.string.result_recheck_4w), { showTrack = true }, Modifier.fillMaxWidth(), tint = tint)
                } else {
                    val cosmetic = result.category == ScanCategory.COSMETIC_CHECK
                    TintButton(stringResource(if (cosmetic) R.string.result_track_progress else R.string.result_track), { showTrack = true }, Modifier.fillMaxWidth(), tint = tint)
                }
                // Cosmetic: turn this result into a daily skin care checklist on the Home screen
                if (result.category == ScanCategory.COSMETIC_CHECK && !result.isInconclusive && SkinRoutine.supports(result.predictedLabel)) {
                    val routineLabel by viewModel.routineLabel.collectAsState()
                    Spacer(Modifier.height(8.dp))
                    if (routineLabel == result.predictedLabel) {
                        Text(stringResource(R.string.routine_is_set), style = MaterialTheme.typography.bodySmall, color = tint.content, fontWeight = FontWeight.SemiBold)
                    } else {
                        TintButton(stringResource(R.string.routine_make), { viewModel.setRoutine(result.predictedLabel) }, Modifier.fillMaxWidth(), tint = tint, icon = Icons.Rounded.Checklist)
                    }
                }
                if (!serious) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = onFindDoctor) { Text(stringResource(R.string.doctor_find), color = tint.content, fontWeight = FontWeight.Bold) }
                }
            }
        }

        if (result.category == ScanCategory.MOLE_CHECK) item { AbcdeCard() }

        item { SkinToneCard(result.skinTone) }

        // Details (an unclear result has no condition to describe; the card above explains it)
        if (!result.isInconclusive) item {
            DermCard(contentPadding = PaddingValues(0.dp)) {
                ExpandableRow(stringResource(R.string.result_about, info.displayName)) {
                    Text(info.overview, style = MaterialTheme.typography.bodyMedium)
                }
                if (info.warningSigns.isNotEmpty()) {
                    HorizontalDivider(color = Derm.colors.line)
                    ExpandableRow(stringResource(R.string.result_warning_signs)) { BulletList(info.warningSigns) }
                }
                if (info.symptoms.isNotEmpty()) {
                    HorizontalDivider(color = Derm.colors.line)
                    ExpandableRow(stringResource(R.string.result_symptoms)) { BulletList(info.symptoms) }
                }
                val care = info.precautions + info.careTips + info.lifestyleAdvice
                if (care.isNotEmpty()) {
                    HorizontalDivider(color = Derm.colors.line)
                    ExpandableRow(stringResource(R.string.result_care_tips)) { BulletList(care) }
                }
                HorizontalDivider(color = Derm.colors.line)
                ExpandableRow(stringResource(R.string.result_when_to_see_doctor)) { Text(info.whenToSeeDoctor, style = MaterialTheme.typography.bodyMedium) }
            }
        }

        // Read aloud and report
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val urgencyLine = stringResource(urgencyAdvice(info.urgency))
                if (tts.speaking) {
                    TintButton(stringResource(R.string.result_stop_reading), { tts.stop() }, Modifier.weight(1f), icon = Icons.Rounded.Stop)
                } else {
                    TintButton(stringResource(R.string.result_read_aloud), {
                        tts.speak("${info.displayName}. ${info.overview} $urgencyLine")
                    }, Modifier.weight(1f), icon = Icons.Rounded.VolumeUp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TintButton(shareTitle, { reportGate {
                    val timeline = result.spotId?.let { viewModel.spots.value.firstOrNull { s -> s.spot.id == it }?.scans } ?: emptyList()
                    scope.launch {
                        val file = withContext(Dispatchers.IO) { PdfReportGenerator.writeTemp(context, result, timeline) }
                        PdfReportGenerator.share(context, file, shareTitle)
                    }
                } }, Modifier.weight(1f), icon = Icons.Rounded.Share)
                TintButton(stringResource(R.string.result_save_report), { reportGate { saveLauncher.launch(PdfReportGenerator.fileName(result)) } }, Modifier.weight(1f), icon = Icons.Rounded.Download)
            }
        }
        item {
            Text(stringResource(R.string.result_disclaimer), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted, modifier = Modifier.padding(top = 8.dp))
        }
    }

    if (showTrack) {
        TrackSpotDialog(
            initialArea = if (result.category == ScanCategory.COSMETIC_CHECK) BodyArea.FACE else BodyArea.LEFT_ARM,
            onDismiss = { showTrack = false },
            onConfirm = { area, note, weeks ->
                viewModel.trackSpot(result.id, area, note, weeks)
                showTrack = false
            }
        )
    }
}

/** A few yes/no questions (and how long), answered with chips; any answer can be changed. */
@Composable
private fun QuestionsCard(
    questions: List<RecommendationRules.Question>,
    answers: Map<String, String>,
    onAnswer: (RecommendationRules.Question, String) -> Unit
) {
    DermCard {
        Text(stringResource(R.string.reco_questions_title), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.reco_questions_intro), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
        questions.forEach { q ->
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(
                    when (q) {
                        RecommendationRules.Question.BLEEDS -> R.string.reco_q_bleeds
                        RecommendationRules.Question.CHANGED -> R.string.reco_q_changed
                        RecommendationRules.Question.HAND_FOOT_NAIL -> R.string.reco_q_hand_foot_nail
                        RecommendationRules.Question.ITCH_PAIN -> R.string.reco_q_itch_pain
                        RecommendationRules.Question.DURATION -> R.string.reco_q_duration
                    }
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            val options = if (q == RecommendationRules.Question.DURATION) listOf(
                RecommendationRules.DURATION_WEEKS to R.string.reco_a_weeks,
                RecommendationRules.DURATION_MONTHS to R.string.reco_a_months,
                RecommendationRules.DURATION_YEARS to R.string.reco_a_years
            ) else listOf(RecommendationRules.YES to R.string.reco_a_yes, RecommendationRules.NO to R.string.reco_a_no)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (value, label) ->
                    FilterChip(
                        selected = answers[q.name] == value,
                        onClick = { onAnswer(q, value) },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AbcdeCard() {
    DermCard {
        SectionTitle(stringResource(R.string.abcde_title))
        Text(stringResource(R.string.abcde_intro), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
        Spacer(Modifier.height(10.dp))
        listOf(
            "A" to R.string.abcde_a, "B" to R.string.abcde_b, "C" to R.string.abcde_c,
            "D" to R.string.abcde_d, "E" to R.string.abcde_e
        ).forEach { (letter, res) ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(Derm.colors.teal.container),
                    contentAlignment = Alignment.Center
                ) { Text(letter, fontWeight = FontWeight.Bold, color = Derm.colors.teal.content) }
                Spacer(Modifier.width(12.dp))
                Text(stringResource(res), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun SkinToneCard(type: FitzpatrickType) {
    val label = stringResource(R.string.skin_tone_type, type.romanNumeral)
    DermCard {
        Row {
            Text(stringResource(R.string.skin_tone_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(label, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SkinScale.forEachIndexed { i, color ->
                val selected = i == type.ordinal
                Box(
                    Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(6.dp)).background(color)
                        .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(6.dp)) else Modifier)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.skin_tone_note), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
    }
}

/** Ask where the spot is and how often to re-check it. */
@Composable
fun TrackSpotDialog(initialArea: BodyArea = BodyArea.LEFT_ARM, onDismiss: () -> Unit, onConfirm: (BodyArea, String, Int) -> Unit) {
    val context = LocalContext.current
    var area by rememberSaveable { mutableStateOf(initialArea) }
    var weeks by rememberSaveable { mutableStateOf(4) }
    var note by rememberSaveable { mutableStateOf("") }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.track_title)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.track_where), fontWeight = FontWeight.Bold)
                BodyArea.entries.forEach { a ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { area = a },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = area == a, onClick = { area = a })
                        Text(bodyAreaName(context, a))
                    }
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it.take(40) },
                    label = { Text(stringResource(R.string.track_note)) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.track_how_often), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    listOf(2, 4, 8).forEach { w ->
                        val selected = weeks == w
                        Text(
                            stringResource(R.string.track_weeks, w),
                            modifier = Modifier.clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.primary else Derm.colors.teal.container)
                                .clickable(role = Role.RadioButton) { weeks = w }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else Derm.colors.teal.content,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(context)) {
                    notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                onConfirm(area, note, weeks)
            }) { Text(stringResource(R.string.track_confirm), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** Text-to-speech that follows the text's script: Urdu voice for Urdu text, English otherwise. */
class SimpleTts(private val context: android.content.Context) {
    private var ready = false
    /** True while the voice is talking, so the screen can show a Stop button. */
    var speaking by mutableStateOf(false)
        private set
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val tts = TextToSpeech(context) { status ->
        ready = status == TextToSpeech.SUCCESS
        if (ready) setListener()
    }

    private fun setListener() {
        tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { main.post { speaking = true } }
            override fun onDone(utteranceId: String?) { main.post { speaking = false } }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { main.post { speaking = false } }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { main.post { speaking = false } }
        })
    }

    fun stop() {
        tts.stop()
        speaking = false
    }

    fun speak(text: String) {
        if (!ready) return
        val isUrdu = text.any { it in '؀'..'ۿ' }
        val result = tts.setLanguage(if (isUrdu) Locale("ur", "PK") else Locale.ENGLISH)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Toast.makeText(context, context.getString(R.string.tts_unavailable), Toast.LENGTH_LONG).show()
            return
        }
        speaking = true
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "dermai-result")
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
        speaking = false
    }
}

@Composable
private fun rememberTts(): SimpleTts {
    val context = LocalContext.current
    val tts = remember { SimpleTts(context) }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }
    return tts
}

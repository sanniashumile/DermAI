package com.skinai.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skinai.app.AppViewModel
import com.skinai.app.R
import com.skinai.app.data.model.ScanResult
import com.skinai.app.ui.components.rememberReportGate
import com.skinai.app.ui.components.BackTopBar
import com.skinai.app.ui.components.DermCard
import com.skinai.app.ui.components.Pill
import com.skinai.app.ui.components.SectionTitle
import com.skinai.app.ui.components.TintButton
import com.skinai.app.ui.components.urgencyAdvice
import com.skinai.app.ui.components.urgencyTint
import com.skinai.app.ui.components.urgencyTitle
import com.skinai.app.ui.theme.Derm
import com.skinai.app.ui.theme.Tint
import com.skinai.app.util.PdfReportGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * General guidance on seeing a dermatologist. For the FYP there are no named platforms or real
 * doctors: two clearly marked demo contacts show how a directory would work later.
 */
@Composable
fun DoctorScreen(scanId: Long?, viewModel: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scan by remember(scanId) { viewModel.observeScan(scanId ?: -1L) }.collectAsState(initial = null)
    val shareTitle = stringResource(R.string.result_share_report)
    // Name, age, gender and CNIC must be filled in before a report is made
    val reportGate = rememberReportGate(viewModel)
    val savedMsg = stringResource(R.string.result_report_saved)
    val failedMsg = stringResource(R.string.result_report_failed)
    val demoMsg = stringResource(R.string.doctor_demo_toast)

    fun timelineFor(s: ScanResult) = s.spotId?.let { id -> viewModel.spots.value.firstOrNull { it.spot.id == id }?.scans } ?: emptyList()

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val s = scan
        if (uri != null && s != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { PdfReportGenerator.saveTo(context, s, uri, timelineFor(s)) }
            Toast.makeText(context, if (ok) savedMsg else failedMsg, Toast.LENGTH_SHORT).show()
        }
    }
    fun shareReport() {
        val s = scan ?: return
        reportGate { scope.launch {
            val file = withContext(Dispatchers.IO) { PdfReportGenerator.writeTemp(context, s, timelineFor(s)) }
            PdfReportGenerator.share(context, file, shareTitle)
        } }
    }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.doctor_title), onBack) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            scan?.let { s ->
                val tint = urgencyTint(s.conditionInfo.urgency)
                DermCard(color = tint.container) {
                    Text(stringResource(urgencyTitle(s.conditionInfo.urgency)), style = MaterialTheme.typography.titleMedium, color = tint.content)
                    Text(stringResource(urgencyAdvice(s.conditionInfo.urgency)), style = MaterialTheme.typography.bodyMedium, color = tint.content)
                }
                SectionTitle(stringResource(R.string.doctor_step_report), Modifier.padding(top = 8.dp))
                DermCard {
                    Text(stringResource(R.string.doctor_report_desc), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TintButton(shareTitle, { shareReport() }, Modifier.weight(1f), icon = Icons.Rounded.Share)
                        TintButton(stringResource(R.string.result_save_report), { reportGate { saveLauncher.launch(PdfReportGenerator.fileName(s)) } }, Modifier.weight(1f), icon = Icons.Rounded.Download)
                    }
                }
            }

            SectionTitle(stringResource(if (scan != null) R.string.doctor_step_choose else R.string.doctor_choose), Modifier.padding(top = 8.dp))
            OptionCard(Icons.Rounded.Place, Derm.colors.teal, stringResource(R.string.doctor_nearby), stringResource(R.string.doctor_nearby_desc)) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode("dermatologist")))
                try { context.startActivity(intent) } catch (e: Exception) {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/dermatologist")))
                }
            }
            if (scan != null) {
                OptionCard(Icons.Rounded.Forum, Derm.colors.green, stringResource(R.string.doctor_own), stringResource(R.string.doctor_own_desc)) { shareReport() }
            }

            // Demo directory
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, Derm.colors.line, RoundedCornerShape(20.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.doctor_demo_title), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Pill(stringResource(R.string.doctor_demo_label), Derm.colors.amber)
                }
                Text(stringResource(R.string.doctor_demo_desc), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
                DemoContact("D1", stringResource(R.string.doctor_demo1_name), stringResource(R.string.doctor_demo1_place)) {
                    Toast.makeText(context, demoMsg, Toast.LENGTH_SHORT).show()
                }
                HorizontalDivider(color = Derm.colors.line)
                DemoContact("D2", stringResource(R.string.doctor_demo2_name), stringResource(R.string.doctor_demo2_place)) {
                    Toast.makeText(context, demoMsg, Toast.LENGTH_SHORT).show()
                }
            }

            SectionTitle(stringResource(R.string.doctor_before_visit), Modifier.padding(top = 8.dp))
            DermCard {
                Text("• " + stringResource(R.string.doctor_tip_specialist), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text("• " + stringResource(R.string.doctor_tip_hospital), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text("• " + stringResource(R.string.doctor_tip_bring), style = MaterialTheme.typography.bodyMedium)
            }

            DermCard(color = Derm.colors.red.container) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = Derm.colors.red.content)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.doctor_emergency), color = Derm.colors.red.content, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(stringResource(R.string.doctor_footer), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted, modifier = Modifier.padding(bottom = 24.dp))
        }
    }
}

@Composable
private fun OptionCard(icon: ImageVector, tint: Tint, title: String, desc: String, onClick: () -> Unit) {
    DermCard(color = tint.container, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint.content)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = tint.content)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = tint.content)
            }
        }
    }
}

@Composable
private fun DemoContact(initials: String, name: String, place: String, onCall: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Derm.colors.teal.container), contentAlignment = Alignment.Center) {
            Text(initials, fontWeight = FontWeight.Bold, color = Derm.colors.teal.content)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.Bold)
            Text(place, style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
        }
        IconButton(
            onClick = onCall,
            colors = IconButtonDefaults.iconButtonColors(containerColor = Derm.colors.teal.container, contentColor = Derm.colors.teal.content)
        ) { Icon(Icons.Rounded.Call, contentDescription = stringResource(R.string.doctor_demo_call, name)) }
    }
}

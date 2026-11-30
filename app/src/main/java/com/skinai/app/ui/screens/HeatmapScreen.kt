package com.skinai.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.skinai.app.AppViewModel
import com.skinai.app.R
import com.skinai.app.ui.components.BackTopBar
import com.skinai.app.ui.components.DermCard
import com.skinai.app.ui.components.TintButton
import com.skinai.app.ui.theme.Derm

/** "Where the model looked": a Grad-CAM heatmap over the user's photo. */
@Composable
fun HeatmapScreen(scanId: Long, viewModel: AppViewModel, onBack: () -> Unit, onRetake: () -> Unit) {
    val scan by remember(scanId) { viewModel.observeScan(scanId) }.collectAsState(initial = null)
    var overlay by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }
    var showHeat by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(scan?.id) {
        val s = scan ?: return@LaunchedEffect
        loading = true
        overlay = viewModel.heatmap(s)
        loading = false
    }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.heatmap_title), onBack) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val image = overlay
                when {
                    loading -> CircularProgressIndicator()
                    showHeat && image != null -> Image(image.asImageBitmap(), stringResource(R.string.heatmap_title), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else -> AsyncImage(model = scan?.imagePath, contentDescription = stringResource(R.string.result_photo), modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }

            if (!loading && overlay == null) {
                Text(stringResource(R.string.heatmap_unavailable), style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted)
            } else {
                // Photo / Heatmap switch
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(4.dp)) {
                    listOf(false to R.string.heatmap_photo, true to R.string.heatmap_heat).forEach { (heat, label) ->
                        val selected = showHeat == heat
                        Text(
                            stringResource(label),
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable(role = Role.Tab) { showHeat = heat }.padding(vertical = 11.dp),
                            textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else Derm.colors.muted
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.heatmap_less), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
                    Box(
                        Modifier.weight(1f).padding(horizontal = 10.dp).height(10.dp).clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(Color(0xFFF5D76E), Color(0xFFF2A541), Color(0xFFE4572E))))
                    )
                    Text(stringResource(R.string.heatmap_more), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
                }
            }

            DermCard {
                Text(stringResource(R.string.heatmap_explain), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.heatmap_caution), style = MaterialTheme.typography.bodySmall,
                    color = Derm.colors.muted, modifier = Modifier.padding(top = 8.dp)
                )
            }
            TintButton(stringResource(R.string.unclear_retake), onRetake, Modifier.fillMaxWidth())
        }
    }
}

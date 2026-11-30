package com.skinai.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skinai.app.R
import com.skinai.app.ui.components.BackTopBar
import com.skinai.app.ui.components.DermCard
import com.skinai.app.ui.theme.Derm

/** One fixed question and its checked answer. Written in advance, so nothing is made up. */
private data class Faq(@StringRes val q: Int, @StringRes val a: Int)

private val FAQS = listOf(
    Faq(R.string.faq_q_which_scan, R.string.faq_a_which_scan),
    Faq(R.string.faq_q_photo, R.string.faq_a_photo),
    Faq(R.string.faq_q_colours, R.string.faq_a_colours),
    Faq(R.string.faq_q_unclear, R.string.faq_a_unclear),
    Faq(R.string.faq_q_doctor_rule, R.string.faq_a_doctor_rule),
    Faq(R.string.faq_q_accuracy, R.string.faq_a_accuracy),
    Faq(R.string.faq_q_skin_tone, R.string.faq_a_skin_tone),
    Faq(R.string.faq_q_replace_doctor, R.string.faq_a_replace_doctor),
    Faq(R.string.faq_q_urgent, R.string.faq_a_urgent),
    Faq(R.string.faq_q_heatmap, R.string.faq_a_heatmap),
    Faq(R.string.faq_q_tracking, R.string.faq_a_tracking),
    Faq(R.string.faq_q_routine, R.string.faq_a_routine),
    Faq(R.string.faq_q_report, R.string.faq_a_report),
    Faq(R.string.faq_q_internet, R.string.faq_a_internet),
    Faq(R.string.faq_q_privacy, R.string.faq_a_privacy),
    Faq(R.string.faq_q_delete, R.string.faq_a_delete),
    Faq(R.string.faq_q_settings, R.string.faq_a_settings),
    Faq(R.string.faq_q_chatbot, R.string.faq_a_chatbot)
)

/** Questions and answers: tap a question to open its answer. */
@Composable
fun FaqScreen(onBack: () -> Unit) {
    var open by rememberSaveable { mutableIntStateOf(-1) }
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.faq_title), onBack) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(stringResource(R.string.faq_intro), style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted)
            }
            itemsIndexed(FAQS) { i, faq ->
                val expanded = open == i
                DermCard(Modifier.animateContentSize(), onClick = { open = if (expanded) -1 else i }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(faq.q), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold
                        )
                        Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                    }
                    if (expanded) {
                        Text(
                            stringResource(faq.a), Modifier.padding(top = 8.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.home_disclaimer), Modifier.padding(top = 8.dp, bottom = 24.dp),
                    style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted
                )
            }
        }
    }
}

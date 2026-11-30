package com.skinai.app.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skinai.app.R
import com.skinai.app.data.model.ConditionInfo
import com.skinai.app.data.model.ScanCategory
import com.skinai.app.data.offline.OfflineContentRepository
import com.skinai.app.data.offline.UrduNames
import com.skinai.app.util.AppLanguage
import com.skinai.app.util.LanguageManager
import com.skinai.app.ui.components.BackTopBar
import com.skinai.app.ui.components.BulletList
import com.skinai.app.ui.components.DermCard
import com.skinai.app.ui.components.ExpandableRow
import com.skinai.app.ui.components.SectionTitle
import com.skinai.app.ui.components.urgencyTint
import com.skinai.app.ui.components.urgencyTitle
import com.skinai.app.ui.theme.Derm

/** The Learn tab: every condition the app knows. Typing an Urdu name also finds it (nothing Urdu is shown in English mode). */
@Composable
fun LearnScreen(onOpen: (ConditionInfo) -> Unit, onOpenFaq: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<String?>(null) } // ScanCategory name or null for all
    val all = remember { OfflineContentRepository.allEntries().distinctBy { it.category to it.displayName } }
    val shown = all.filter { e ->
        (filter == null || e.category.name == filter) &&
            (query.isBlank() || e.displayName.contains(query.trim(), ignoreCase = true) ||
                e.label.contains(query.trim(), ignoreCase = true) ||
                (UrduNames.of(e.label)?.contains(query.trim()) == true) ||
                (OfflineContentRepository.english(e.category, e.label)?.displayName?.contains(query.trim(), ignoreCase = true) == true))
    }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text(stringResource(R.string.learn_title), style = MaterialTheme.typography.headlineSmall) }
        item {
            DermCard(color = Derm.colors.teal.container, onClick = onOpenFaq) {
                Text(stringResource(R.string.faq_title), fontWeight = FontWeight.Bold, color = Derm.colors.teal.content)
                Text(stringResource(R.string.faq_intro), style = MaterialTheme.typography.bodySmall, color = Derm.colors.teal.content)
            }
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.learn_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true, shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chips: List<Pair<String?, Int>> = listOf<Pair<String?, Int>>(null to R.string.learn_all) + listOf(
                    ScanCategory.MOLE_CHECK.name to R.string.learn_filter_moles,
                    ScanCategory.GENERAL_CHECK.name to R.string.learn_filter_conditions,
                    ScanCategory.COSMETIC_CHECK.name to R.string.learn_filter_care
                )
                items(chips) { (key, label) ->
                    val selected = filter == key
                    Text(
                        stringResource(label),
                        modifier = Modifier.clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Derm.colors.teal.container)
                            .clickable(role = Role.Tab) { filter = key }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else Derm.colors.teal.content,
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
        if (query.isBlank() && filter == null) {
            item {
                DermCard(color = Derm.colors.teal.container, contentPadding = PaddingValues(0.dp)) {
                    ExpandableRow(stringResource(R.string.abcde_title)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.abcde_intro), style = MaterialTheme.typography.bodySmall)
                            listOf(R.string.abcde_a, R.string.abcde_b, R.string.abcde_c, R.string.abcde_d, R.string.abcde_e)
                                .forEach { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        }
        item {
            DermCard(contentPadding = PaddingValues(0.dp)) {
                if (shown.isEmpty()) {
                    Text(stringResource(R.string.learn_no_match), modifier = Modifier.padding(16.dp), color = Derm.colors.muted)
                }
                shown.forEachIndexed { i, e ->
                    if (i > 0) HorizontalDivider(color = Derm.colors.line)
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(e) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(e.displayName, fontWeight = FontWeight.Bold)
                            Text(stringResource(categoryGroup(e.category)), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
                        }
                        otherName(e)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Derm.colors.muted) }
                    }
                }
            }
        }
    }
}

/** One Learn entry, all sections open. */
@Composable
fun LearnDetailScreen(info: ConditionInfo, onBack: () -> Unit) {
    Scaffold(topBar = { BackTopBar(info.displayName, onBack) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            otherName(info)?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = Derm.colors.muted) }
            val tint = urgencyTint(info.urgency)
            Row(
                Modifier.clip(CircleShape).background(tint.container).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(tint.content))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.learn_usually, stringResource(urgencyTitle(info.urgency))), color = tint.content, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            }
            DermCard { Text(info.overview, style = MaterialTheme.typography.bodyMedium) }
            Section(stringResource(R.string.result_warning_signs), info.warningSigns)
            Section(stringResource(R.string.result_symptoms), info.symptoms)
            Section(stringResource(R.string.result_precautions), info.precautions)
            Section(stringResource(R.string.result_care_tips), info.careTips + info.lifestyleAdvice)
            if (info.whenToSeeDoctor.isNotBlank()) {
                SectionTitle(stringResource(R.string.result_when_to_see_doctor))
                DermCard { Text(info.whenToSeeDoctor, style = MaterialTheme.typography.bodyMedium) }
            }
            Text(stringResource(R.string.result_disclaimer), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted, modifier = Modifier.padding(vertical = 16.dp))
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Section(title: String, items: List<String>) {
    if (items.isEmpty()) return
    SectionTitle(title)
    DermCard { BulletList(items) }
}

fun categoryGroup(category: ScanCategory): Int = when (category) {
    ScanCategory.MOLE_CHECK -> R.string.learn_filter_moles
    ScanCategory.GENERAL_CHECK -> R.string.learn_filter_conditions
    ScanCategory.COSMETIC_CHECK -> R.string.learn_filter_care
}

/**
 * In Urdu mode, the English name under the Urdu one (it is what a doctor will use).
 * In English mode nothing: Urdu text appears only when the user has picked Urdu.
 */
private fun otherName(info: ConditionInfo): String? =
    if (LanguageManager.getCurrentLanguage() == AppLanguage.URDU)
        OfflineContentRepository.english(info.category, info.label)?.displayName
    else null

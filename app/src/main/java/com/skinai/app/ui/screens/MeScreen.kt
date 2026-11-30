package com.skinai.app.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import com.skinai.app.ui.theme.AppPalette
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.biometric.BiometricManager
import com.skinai.app.AppViewModel
import com.skinai.app.R
import com.skinai.app.network.City
import com.skinai.app.ui.components.DermCard
import com.skinai.app.ui.components.ProfileDialog
import com.skinai.app.ui.components.genderLabel
import com.skinai.app.ui.components.SectionTitle
import com.skinai.app.ui.components.TintButton
import com.skinai.app.ui.theme.Derm
import com.skinai.app.util.AppLanguage
import com.skinai.app.util.Cnic
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.skinai.app.util.LanguageManager
import com.skinai.app.util.Reminders

@Composable
fun MeScreen(viewModel: AppViewModel, onShowIntro: () -> Unit, onOpenFaq: () -> Unit, onShowGuide: () -> Unit, onFindDoctor: () -> Unit, onDataDeleted: () -> Unit) {
    val context = LocalContext.current
    val name by viewModel.userName.collectAsState()
    val age by viewModel.userAge.collectAsState()
    val cnic by viewModel.userCnic.collectAsState()
    val gender by viewModel.userGender.collectAsState()
    val lock by viewModel.appLockEnabled.collectAsState()
    val theme by viewModel.themeModeString.collectAsState()
    val colorTheme by viewModel.colorTheme.collectAsState()
    val sunCity by viewModel.sunCity.collectAsState()
    val sunReminder by viewModel.sunReminder.collectAsState()

    var editProfile by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var pickCity by rememberSaveable { mutableStateOf(false) }
    val noLockMsg = stringResource(R.string.me_lock_unavailable)
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(stringResource(R.string.me_title), style = MaterialTheme.typography.headlineSmall)

        DermCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Person, contentDescription = null, tint = Derm.colors.teal.content,
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(Derm.colors.teal.container).padding(12.dp)
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(name ?: stringResource(R.string.me_your_name), fontWeight = FontWeight.Bold)
                    Text(
                        age?.let { stringResource(R.string.me_age_value, it) } ?: stringResource(R.string.me_age_not_set),
                        style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted
                    )
                    genderLabel(gender)?.let {
                        Text(
                            stringResource(R.string.me_gender_value, stringResource(it)),
                            style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted
                        )
                    }
                    cnic?.let {
                        Text(
                            stringResource(R.string.me_cnic_value, Cnic.masked(it)),
                            style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted
                        )
                    }
                }
                TintButton(stringResource(R.string.me_edit), { editProfile = true })
            }
        }

        SectionTitle(stringResource(R.string.me_privacy), Modifier.padding(top = 10.dp))
        DermCard(contentPadding = PaddingValues(0.dp)) {
            SwitchRow(stringResource(R.string.me_lock_title), stringResource(R.string.me_lock_desc), lock == true) { on ->
                if (on && !canUseLock(context)) Toast.makeText(context, noLockMsg, Toast.LENGTH_LONG).show()
                else viewModel.setAppLock(on)
            }
            HorizontalDivider(color = Derm.colors.line)
            Text(
                stringResource(R.string.me_delete),
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { confirmDelete = true }.padding(16.dp),
                color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold
            )
        }

        SectionTitle(stringResource(R.string.me_sun), Modifier.padding(top = 10.dp))
        DermCard(contentPadding = PaddingValues(0.dp)) {
            ValueRow(
                stringResource(R.string.me_city),
                sunCity?.let { c -> City.entries.find { it.name == c }?.displayName } ?: stringResource(R.string.me_city_not_set)
            ) { pickCity = true }
            HorizontalDivider(color = Derm.colors.line)
            SwitchRow(stringResource(R.string.me_sun_reminder), stringResource(R.string.me_sun_reminder_desc), sunReminder) { on ->
                if (on && Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(context)) {
                    notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                viewModel.setSunReminder(on)
            }
        }

        SectionTitle(stringResource(R.string.me_preferences), Modifier.padding(top = 10.dp))
        DermCard {
            Text(stringResource(R.string.settings_language_title), fontWeight = FontWeight.Bold)
            val current = LanguageManager.getCurrentLanguage()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)) {
                AppLanguage.entries.forEach { lang ->
                    ChoiceChip(lang.displayName, lang == current, Modifier.weight(1f)) { LanguageManager.setLanguage(lang) }
                }
            }
            Text(stringResource(R.string.settings_theme_title), fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                listOf("system" to R.string.settings_theme_system, "light" to R.string.settings_theme_light, "dark" to R.string.settings_theme_dark)
                    .forEach { (mode, label) -> ChoiceChip(stringResource(label), theme == mode, Modifier.weight(1f)) { viewModel.setThemeMode(mode) } }
            }
            Text(stringResource(R.string.settings_color_title), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                AppPalette.entries.forEach { p ->
                    PaletteSwatch(p, selected = colorTheme == p.key) { viewModel.setColorTheme(p.key) }
                }
            }
        }

        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onOpenFaq) { Text(stringResource(R.string.me_faq), fontWeight = FontWeight.Bold) }
            TextButton(onClick = onShowIntro) { Text(stringResource(R.string.me_how_it_works), fontWeight = FontWeight.Bold) }
            TextButton(onClick = onShowGuide) { Text(stringResource(R.string.me_show_guide), fontWeight = FontWeight.Bold) }
            TextButton(onClick = onFindDoctor) { Text(stringResource(R.string.doctor_find), fontWeight = FontWeight.Bold) }
        }
        Text(stringResource(R.string.home_disclaimer), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted, modifier = Modifier.padding(bottom = 24.dp))
    }

    if (editProfile) {
        ProfileDialog(viewModel, forReport = false, onDismiss = { editProfile = false }, onSaved = { editProfile = false })
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.me_delete_title)) },
            text = { Text(stringResource(R.string.me_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteAllData(onDataDeleted)
                }) { Text(stringResource(R.string.me_delete_confirm), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (pickCity) {
        AlertDialog(
            onDismissRequest = { pickCity = false },
            title = { Text(stringResource(R.string.me_city)) },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    City.entries.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { viewModel.setSunCity(c); pickCity = false },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = sunCity == c.name, onClick = { viewModel.setSunCity(c); pickCity = false })
                            Text(c.displayName)
                        }
                    }
                    Text(stringResource(R.string.me_city_note), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = { TextButton(onClick = { pickCity = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun SwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!checked) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ValueRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(value, color = Derm.colors.muted)
    }
}

/** A round sample of one colour theme: its dark colour with its accent, and its name under it. */
@Composable
private fun PaletteSwatch(palette: AppPalette, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(palette.light.hero)
                .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.secondary else Derm.colors.line, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(palette.dark.accent))
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Text(
            stringResource(palette.label), style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Text(
        label,
        modifier = modifier.clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else Derm.colors.teal.container)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 10.dp),
        color = if (selected) MaterialTheme.colorScheme.onPrimary else Derm.colors.teal.content,
        fontWeight = FontWeight.Bold,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
}

/** Fingerprint, face, or (Android 11+) the device PIN/pattern. */
fun lockAuthenticators(): Int =
    if (Build.VERSION.SDK_INT >= 30) BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    else BiometricManager.Authenticators.BIOMETRIC_WEAK

fun canUseLock(context: android.content.Context): Boolean =
    BiometricManager.from(context).canAuthenticate(lockAuthenticators()) == BiometricManager.BIOMETRIC_SUCCESS

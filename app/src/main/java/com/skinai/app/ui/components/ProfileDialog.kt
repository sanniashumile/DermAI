package com.skinai.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.skinai.app.AppViewModel
import com.skinai.app.R
import com.skinai.app.ui.theme.Derm
import com.skinai.app.util.Cnic
import kotlinx.coroutines.launch

/** Stored gender values and their labels. */
val GENDERS = listOf("female" to R.string.gender_female, "male" to R.string.gender_male, "other" to R.string.gender_other)

@StringRes
fun genderLabel(value: String?): Int? = GENDERS.firstOrNull { it.first == value }?.second

/**
 * Name, age, gender and CNIC.
 * forReport = true: every field is required (a PDF report is not made without them).
 * forReport = false (editing from Me): every field is optional.
 */
@Composable
fun ProfileDialog(viewModel: AppViewModel, forReport: Boolean, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var n by rememberSaveable { mutableStateOf(viewModel.userName.value.orEmpty()) }
    var a by rememberSaveable { mutableStateOf(viewModel.userAge.value?.toString().orEmpty()) }
    var g by rememberSaveable { mutableStateOf(viewModel.userGender.value.orEmpty()) }
    var c by rememberSaveable { mutableStateOf(viewModel.userCnic.value.orEmpty()) }   // digits only

    val scope = rememberCoroutineScope()
    val ageValue = a.toIntOrNull()?.takeIf { it in 1..120 }
    val cnicBad = c.isNotEmpty() && !Cnic.isValid(c)
    val ageBad = a.isNotEmpty() && ageValue == null
    val complete = n.isNotBlank() && ageValue != null && g.isNotBlank() && Cnic.isValid(c)
    val canSave = if (forReport) complete else !cnicBad && !ageBad

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (forReport) R.string.profile_report_title else R.string.me_edit_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (forReport) {
                    Text(stringResource(R.string.profile_report_why), style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedTextField(n, { n = it.take(40) }, label = { Text(stringResource(R.string.profile_name_label)) }, singleLine = true)
                OutlinedTextField(
                    a, { v -> a = v.filter { it.isDigit() }.take(3) },
                    label = { Text(stringResource(R.string.me_age_label)) }, singleLine = true, isError = ageBad,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                if (!forReport) Text(stringResource(R.string.me_age_why), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)

                Text(stringResource(R.string.gender_label), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GENDERS.forEach { (value, label) ->
                        Row(
                            Modifier.selectable(selected = g == value, role = Role.RadioButton) { g = value },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = g == value, onClick = null)
                            Text(stringResource(label), Modifier.padding(end = 10.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = TextFieldValue(Cnic.format(c), selection = TextRange(Cnic.format(c).length)),
                    onValueChange = { v -> c = Cnic.digits(v.text) },
                    label = { Text(stringResource(if (forReport) R.string.me_cnic_label_required else R.string.me_cnic_label)) },
                    placeholder = { Text("12345-1234567-1") },
                    singleLine = true, isError = cnicBad,
                    supportingText = if (cnicBad) {
                        { Text(stringResource(R.string.me_cnic_invalid)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Text(stringResource(R.string.profile_privacy_note), style = MaterialTheme.typography.bodySmall, color = Derm.colors.muted)
            }
        },
        confirmButton = {
            TextButton(enabled = canSave, onClick = {
                // Wait for the save, so a report made right after already has the details
                scope.launch {
                    viewModel.saveProfile(n, ageValue, g.ifBlank { null }, c.takeIf { Cnic.isValid(it) }).join()
                    onSaved()
                }
            }) { Text(stringResource(if (forReport) R.string.profile_save_continue else R.string.profile_save), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/**
 * Wraps a report action (share or save PDF). If name, age, gender or CNIC is missing,
 * the details form opens first and the action runs only after they are saved.
 */
@Composable
fun rememberReportGate(viewModel: AppViewModel): ((() -> Unit) -> Unit) {
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    pending?.let { action ->
        ProfileDialog(
            viewModel = viewModel,
            forReport = true,
            onDismiss = { pending = null },
            onSaved = {
                pending = null
                action()
            }
        )
    }
    return { action -> if (viewModel.profileCompleteForReport()) action() else pending = action }
}

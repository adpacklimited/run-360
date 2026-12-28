package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Child
import com.example.data.ParentContact
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachTextMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditChildScreen(
    existingChildId: String?,
    data: CoachDataState,
    onBack: () -> Unit,
    onSaveSchool: (name: String, onSaved: (String) -> Unit) -> Unit,
    onSaveChild: (child: Child, onSaved: (String) -> Unit) -> Unit,
    onSendTermsNow: (Child) -> Unit,
) {
    val existing = existingChildId?.let { data.childrenById[it] }
    var firstName by remember(existing) { mutableStateOf(existing?.firstName.orEmpty()) }
    var lastName by remember(existing) { mutableStateOf(existing?.lastName.orEmpty()) }
    var schoolId by remember(existing, data.activeSchools) {
        mutableStateOf(existing?.schoolId ?: data.activeSchools.firstOrNull()?.id.orEmpty())
    }
    var dobIso by remember(existing) { mutableStateOf(existing?.dobIso.orEmpty()) }
    var ageText by remember(existing) { mutableStateOf(existing?.ageFallback?.takeIf { it > 0 }?.toString().orEmpty()) }
    var selectedSquadIds by remember(existing) { mutableStateOf(existing?.squadIds?.toSet() ?: emptySet()) }
    var parent1Name by remember(existing) { mutableStateOf(existing?.parents?.getOrNull(0)?.name.orEmpty()) }
    var parent1Phone by remember(existing) { mutableStateOf(existing?.parents?.getOrNull(0)?.phone.orEmpty()) }
    var parent1Email by remember(existing) { mutableStateOf(existing?.parents?.getOrNull(0)?.email.orEmpty()) }
    var medicalNotes by remember(existing) { mutableStateOf(existing?.medicalNotes.orEmpty()) }
    var emergencyName by remember(existing) { mutableStateOf(existing?.emergencyContactName.orEmpty()) }
    var emergencyPhone by remember(existing) { mutableStateOf(existing?.emergencyContactPhone.orEmpty()) }
    var nameShareAllowed by remember(existing) { mutableStateOf(existing?.nameShareAllowed ?: false) }
    var feeOverrideText by remember(existing) { mutableStateOf(existing?.feeOverrideKes?.toString().orEmpty()) }

    var errorText by remember { mutableStateOf<String?>(null) }
    var showAddSchool by remember { mutableStateOf(false) }
    var savedNewChild by remember { mutableStateOf<Child?>(null) }

    Scaffold(
        containerColor = CoachBackground,
        topBar = {
            CoachTopBar(
                title = if (existing == null) "Add child" else "Edit ${existing.firstName}",
                onBack = onBack,
            )
        },
        bottomBar = {
            // Save button is always visible at the bottom
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachBackground)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        color = CoachAlertRed,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                BigPrimaryButton(
                    text = "Save athlete",
                    onClick = {
                        val ageVal = ageText.trim().toLongOrNull() ?: 0L
                        when {
                            firstName.isBlank() -> errorText = "Please enter the child's first name."
                            schoolId.isBlank() -> errorText = "Please pick or add a school."
                            dobIso.isBlank() && ageVal !in 1..30 -> errorText = "Please enter age or date of birth."
                            else -> {
                                errorText = null
                                val parents = if (parent1Name.isNotBlank() || parent1Phone.isNotBlank() || parent1Email.isNotBlank()) {
                                    listOf(ParentContact(parent1Name.trim(), parent1Phone.trim(), parent1Email.trim()))
                                } else {
                                    emptyList()
                                }
                                val overrideKes = feeOverrideText.trim().toLongOrNull()
                                val updated = Child(
                                    id = existing?.id.orEmpty(),
                                    firstName = firstName.trim(),
                                    lastName = lastName.trim(),
                                    schoolId = schoolId,
                                    dobIso = dobIso.trim(),
                                    ageFallback = ageVal,
                                    squadIds = selectedSquadIds.toList(),
                                    parents = parents,
                                    medicalNotes = medicalNotes.trim(),
                                    emergencyContactName = emergencyName.trim(),
                                    emergencyContactPhone = emergencyPhone.trim(),
                                    nameShareAllowed = nameShareAllowed,
                                    termsStatus = existing?.termsStatus ?: Child.TERMS_NOT_SENT,
                                    termsAcceptedAtIso = existing?.termsAcceptedAtIso.orEmpty(),
                                    feeOverrideKes = overrideKes,
                                    feeOverrideModel = if (overrideKes != null) data.profile.feeModel else null,
                                    active = existing?.active ?: true,
                                )
                                onSaveChild(updated) { newId ->
                                    if (existing == null) {
                                        savedNewChild = updated.copy(id = newId)
                                    } else {
                                        onBack()
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("save_child_button"),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard {
                Text("Required", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text("First name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_first_name_input"),
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text("Last name (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { ageText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Age * (or enter DOB below)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_age_input"),
                )
                DatePickerField(
                    label = "Date of birth (optional)",
                    dateIso = dobIso.ifBlank { "2015-01-01" },
                    onDateSelected = { dobIso = it },
                )

                Text("School *", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.activeSchools.forEach { school ->
                        FilterChip(
                            selected = schoolId == school.id,
                            onClick = { schoolId = school.id },
                            label = { Text(school.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoachTealSoft,
                                selectedLabelColor = CoachTeal,
                            ),
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showAddSchool = true },
                        label = { Text("+ Add school") },
                    )
                }
            }

            SectionCard {
                Text("Squads", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.activeSquads.forEach { squad ->
                        val picked = squad.id in selectedSquadIds
                        FilterChip(
                            selected = picked,
                            onClick = {
                                selectedSquadIds = if (picked) selectedSquadIds - squad.id else selectedSquadIds + squad.id
                            },
                            label = { Text(squad.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoachTealSoft,
                                selectedLabelColor = CoachTeal,
                            ),
                        )
                    }
                }
            }

            SectionCard {
                Text("Parent / guardian", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = parent1Name,
                    onValueChange = { parent1Name = it },
                    label = { Text("Parent name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = parent1Phone,
                    onValueChange = { parent1Phone = it },
                    label = { Text("WhatsApp phone (07... or +2547...)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = parent1Email,
                    onValueChange = { parent1Email = it },
                    label = { Text("Email (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SectionCard {
                Text("Health & safety", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = medicalNotes,
                    onValueChange = { medicalNotes = it },
                    label = { Text("Medical notes (e.g. Asthma, carries inhaler)") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = emergencyName,
                    onValueChange = { emergencyName = it },
                    label = { Text("Emergency contact name (if different)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = emergencyPhone,
                    onValueChange = { emergencyPhone = it },
                    label = { Text("Emergency phone") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SectionCard {
                Text("Privacy & fees", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Name may be shared in messages", style = MaterialTheme.typography.bodyLarge)
                        Text("Default is No until parent accepts terms.", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                    }
                    Switch(checked = nameShareAllowed, onCheckedChange = { nameShareAllowed = it })
                }
                OutlinedTextField(
                    value = feeOverrideText,
                    onValueChange = { feeOverrideText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Custom fee KES (leave blank for default)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAddSchool) {
        var newSchoolName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSchool = false },
            title = { Text("Add school") },
            text = {
                OutlinedTextField(
                    value = newSchoolName,
                    onValueChange = { newSchoolName = it },
                    label = { Text("School name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newSchoolName.isNotBlank()) {
                            onSaveSchool(newSchoolName) { id -> schoolId = id }
                            showAddSchool = false
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Add", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddSchool = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    savedNewChild?.let { child ->
        AlertDialog(
            onDismissRequest = {
                savedNewChild = null
                onBack()
            },
            title = { Text("${child.firstName} saved") },
            text = { Text("Send terms to parent now on WhatsApp?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        savedNewChild = null
                        onSendTermsNow(child)
                        onBack()
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Send terms now", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        savedNewChild = null
                        onBack()
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Later", color = CoachTextMuted) }
            },
        )
    }
}

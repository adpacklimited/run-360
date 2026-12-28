package com.example.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CoachProfile
import com.example.data.PinState
import com.example.data.Routine
import com.example.data.TrainingLocation
import com.example.domain.CoachIntents
import com.example.domain.CsvExport
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachTextMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    data: CoachDataState,
    pinState: PinState,
    userEmail: String,
    onBack: () -> Unit,
    onUpdateProfile: (Map<String, Any?>) -> Unit,
    onSaveTermsVersion: (String) -> Unit,
    onSaveSchool: (String) -> Unit,
    onSaveLocation: (name: String, loopLengthMeters: Long?) -> Unit,
    onUpdateLocation: (locationId: String, name: String, notes: String, loopLengthMeters: Long?) -> Unit,
    onAddCustomWarmupItem: (String) -> Unit,
    onRemoveCustomWarmupItem: (String) -> Unit,
    onAddCustomCooldownItem: (String) -> Unit,
    onRemoveCustomCooldownItem: (String) -> Unit,
    onAddCustomActivityItem: (String) -> Unit,
    onRemoveCustomActivityItem: (String) -> Unit,
    onSaveRoutine: (kind: String, name: String, steps: String) -> Unit,
    onSetupPin: () -> Unit,
    onDisablePin: () -> Unit,
    onClearTestData: () -> Unit,
    onReloadTestData: () -> Unit,
    onSignOut: () -> Unit,
    installedVersionName: String = "1.0",
    updateStatusText: String = "",
    isCheckingUpdates: Boolean = false,
    availableUpdate: com.example.domain.ReleaseInfo? = null,
    onCheckForUpdates: () -> Unit = {},
    onUpdateNow: (com.example.domain.ReleaseInfo) -> Unit = {},
) {
    val context = LocalContext.current
    var coachName by remember(data.profile.coachName) { mutableStateOf(data.profile.coachName) }
    var feeModel by remember(data.profile.feeModel) { mutableStateOf(data.profile.feeModel) }
    var defaultFeeText by remember(data.profile.defaultFeeKes) { mutableStateOf(data.profile.defaultFeeKes.toString()) }
    var discountType by remember(data.profile.siblingDiscountType) { mutableStateOf(data.profile.siblingDiscountType) }
    var discountValueText by remember(data.profile.siblingDiscountValue) { mutableStateOf(data.profile.siblingDiscountValue.toString()) }
    var termStart by remember(data.profile.termStartDate) { mutableStateOf(data.profile.termStartDate) }
    var termEnd by remember(data.profile.termEndDate) { mutableStateOf(data.profile.termEndDate) }
    var termsText by remember(data.currentTermsVersion?.text) { mutableStateOf(data.currentTermsVersion?.text.orEmpty()) }
    var newSchool by remember { mutableStateOf("") }
    var newLocation by remember { mutableStateOf("") }
    var newLocationLoop by remember { mutableStateOf("") }
    var editingLocation by remember { mutableStateOf<TrainingLocation?>(null) }
    var newType by remember { mutableStateOf("") }
    var newWarmupItem by remember { mutableStateOf("") }
    var newCooldownItem by remember { mutableStateOf("") }
    var newActivityItem by remember { mutableStateOf("") }
    var newRoutineName by remember { mutableStateOf("") }
    var newRoutineSteps by remember { mutableStateOf("") }
    var newRoutineKind by remember { mutableStateOf(Routine.KIND_WARMUP) }
    var confirmClearTest by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = CoachBackground,
        topBar = { CoachTopBar("Settings", onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Coach & Fee Settings
            SectionCard {
                Text("Coach & fees", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = coachName,
                    onValueChange = { coachName = it },
                    label = { Text("Coach name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Default fee model", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        CoachProfile.FEE_PER_SESSION to "Per session",
                        CoachProfile.FEE_MONTHLY to "Monthly",
                        CoachProfile.FEE_PER_TERM to "Per term",
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = feeModel == key,
                            onClick = { feeModel = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CoachTealSoft, selectedLabelColor = CoachTeal),
                        )
                    }
                }
                OutlinedTextField(
                    value = defaultFeeText,
                    onValueChange = { defaultFeeText = it.filter { c -> c.isDigit() } },
                    label = { Text("Default fee (KES)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Sibling discount (2nd+ child)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        CoachProfile.DISCOUNT_NONE to "None",
                        CoachProfile.DISCOUNT_PERCENT to "Percent (%)",
                        CoachProfile.DISCOUNT_FIXED_KES to "Fixed KES",
                    ).forEach { (key, label) ->
                        FilterChip(selected = discountType == key, onClick = { discountType = key }, label = { Text(label) })
                    }
                }
                if (discountType != CoachProfile.DISCOUNT_NONE) {
                    OutlinedTextField(
                        value = discountValueText,
                        onValueChange = { discountValueText = it.filter { c -> c.isDigit() } },
                        label = { Text(if (discountType == CoachProfile.DISCOUNT_PERCENT) "Discount %" else "Discount KES") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                DatePickerField("Term start", termStart, { termStart = it })
                DatePickerField("Term end", termEnd, { termEnd = it })
                BigPrimaryButton(
                    text = "Save fee settings",
                    onClick = {
                        onUpdateProfile(
                            mapOf(
                                "coachName" to coachName.trim().ifBlank { "RUN 360" },
                                "feeModel" to feeModel,
                                "defaultFeeKes" to (defaultFeeText.toLongOrNull() ?: 1500L),
                                "siblingDiscountType" to discountType,
                                "siblingDiscountValue" to (discountValueText.toLongOrNull() ?: 0L),
                                "termStartDate" to termStart,
                                "termEndDate" to termEnd,
                            )
                        )
                    },
                    modifier = Modifier.testTag("save_fee_settings_button"),
                )
            }

            // Saved lists: Schools, Locations, Custom session types, Routines
            SectionCard {
                Text("Schools (${data.activeSchools.size})", style = MaterialTheme.typography.titleMedium)
                Text(data.activeSchools.joinToString(" · ") { it.name }, style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newSchool, onValueChange = { newSchool = it }, label = { Text("Add school") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        if (newSchool.isNotBlank()) { onSaveSchool(newSchool); newSchool = "" }
                    }, modifier = Modifier.height(48.dp)) { Text("Add", color = CoachTeal, fontWeight = FontWeight.Bold) }
                }
            }

            SectionCard {
                Text("Locations & loop lengths (${data.activeLocations.size})", style = MaterialTheme.typography.titleMedium)
                data.activeLocations.forEach { loc ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(loc.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            val loopLabel = if (loc.loopLengthMeters != null && loc.loopLengthMeters > 0L) {
                                "1 loop = ${loc.loopLengthMeters} m"
                            } else {
                                "No loop length set"
                            }
                            Text(loopLabel, style = MaterialTheme.typography.bodySmall, color = CoachTextMuted)
                        }
                        IconButton(onClick = { editingLocation = loc }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit ${loc.name}", tint = CoachTeal)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newLocation, onValueChange = { newLocation = it }, label = { Text("Add location") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = newLocationLoop,
                        onValueChange = { newLocationLoop = it.filter { c -> c.isDigit() } },
                        label = { Text("Loop (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.6f),
                    )
                    TextButton(onClick = {
                        if (newLocation.isNotBlank()) {
                            onSaveLocation(newLocation, newLocationLoop.toLongOrNull()?.takeIf { it > 0L })
                            newLocation = ""
                            newLocationLoop = ""
                        }
                    }, modifier = Modifier.height(48.dp)) { Text("Add", color = CoachTeal, fontWeight = FontWeight.Bold) }
                }
            }

            SectionCard {
                Text("My warm-up list", style = MaterialTheme.typography.titleMedium)
                if (data.profile.customWarmupItems.isEmpty()) {
                    Text("No custom items added yet — defaults are always shown.", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.profile.customWarmupItems.forEach { item ->
                            FilterChip(
                                selected = true,
                                onClick = { onRemoveCustomWarmupItem(item) },
                                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove $item") },
                                label = { Text(item) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newWarmupItem, onValueChange = { newWarmupItem = it }, label = { Text("Add warm-up item") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        if (newWarmupItem.isNotBlank()) { onAddCustomWarmupItem(newWarmupItem); newWarmupItem = "" }
                    }, modifier = Modifier.height(48.dp)) { Text("Add", color = CoachTeal, fontWeight = FontWeight.Bold) }
                }
            }

            SectionCard {
                Text("My activities & exercises", style = MaterialTheme.typography.titleMedium)
                if (data.profile.customActivityItems.isEmpty()) {
                    Text("No custom items added yet — defaults are always shown.", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.profile.customActivityItems.forEach { item ->
                            FilterChip(
                                selected = true,
                                onClick = { onRemoveCustomActivityItem(item) },
                                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove $item") },
                                label = { Text(item) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newActivityItem, onValueChange = { newActivityItem = it }, label = { Text("Add activity") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        if (newActivityItem.isNotBlank()) { onAddCustomActivityItem(newActivityItem); newActivityItem = "" }
                    }, modifier = Modifier.height(48.dp)) { Text("Add", color = CoachTeal, fontWeight = FontWeight.Bold) }
                }
            }

            SectionCard {
                Text("My cool-down list", style = MaterialTheme.typography.titleMedium)
                if (data.profile.customCooldownItems.isEmpty()) {
                    Text("No custom items added yet — defaults are always shown.", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.profile.customCooldownItems.forEach { item ->
                            FilterChip(
                                selected = true,
                                onClick = { onRemoveCustomCooldownItem(item) },
                                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remove $item") },
                                label = { Text(item) },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newCooldownItem, onValueChange = { newCooldownItem = it }, label = { Text("Add cool-down item") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        if (newCooldownItem.isNotBlank()) { onAddCustomCooldownItem(newCooldownItem); newCooldownItem = "" }
                    }, modifier = Modifier.height(48.dp)) { Text("Add", color = CoachTeal, fontWeight = FontWeight.Bold) }
                }
            }

            SectionCard {
                Text("Custom session types", style = MaterialTheme.typography.titleMedium)
                Text(data.allSessionTypes.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newType, onValueChange = { newType = it }, label = { Text("New type (e.g. Drills)") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        if (newType.isNotBlank()) {
                            val next = (data.profile.customSessionTypes + newType.trim()).distinct().take(20)
                            onUpdateProfile(mapOf("customSessionTypes" to next))
                            newType = ""
                        }
                    }, modifier = Modifier.height(48.dp)) { Text("Add", color = CoachTeal, fontWeight = FontWeight.Bold) }
                }
            }

            SectionCard {
                Text("Saved warm-ups & cool-downs", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = newRoutineKind == Routine.KIND_WARMUP, onClick = { newRoutineKind = Routine.KIND_WARMUP }, label = { Text("Warm-up") })
                    FilterChip(selected = newRoutineKind == Routine.KIND_COOLDOWN, onClick = { newRoutineKind = Routine.KIND_COOLDOWN }, label = { Text("Cool-down") })
                }
                OutlinedTextField(value = newRoutineName, onValueChange = { newRoutineName = it }, label = { Text("Routine name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = newRoutineSteps, onValueChange = { newRoutineSteps = it }, label = { Text("Steps") }, modifier = Modifier.fillMaxWidth())
                BigOutlinedButton(
                    text = "Save routine",
                    onClick = {
                        if (newRoutineName.isNotBlank()) {
                            onSaveRoutine(newRoutineKind, newRoutineName, newRoutineSteps)
                            newRoutineName = ""
                            newRoutineSteps = ""
                        }
                    },
                )
            }

            // Parent Terms (versioned)
            SectionCard {
                Text("Parent terms (Version ${data.currentTermsVersion?.versionNumber ?: 1})", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = termsText,
                    onValueChange = { termsText = it },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                BigOutlinedButton(
                    text = "Save as new terms version",
                    onClick = { if (termsText.isNotBlank()) onSaveTermsVersion(termsText) },
                )
            }

            // PIN lock
            SectionCard {
                Text("Privacy & PIN lock", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("4-digit PIN lock", style = MaterialTheme.typography.bodyLarge)
                        Text("Locks automatically after 5 minutes idle.", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                    }
                    Switch(
                        checked = pinState.pinEnabled,
                        onCheckedChange = { enable ->
                            if (enable) onSetupPin() else onDisablePin()
                        },
                        modifier = Modifier.testTag("settings_pin_switch"),
                    )
                }
                if (pinState.pinEnabled) {
                    BigOutlinedButton(text = "Change PIN", onClick = onSetupPin)
                }
            }

            // Backup, export & test data
            SectionCard {
                Text("Backup & test data", style = MaterialTheme.typography.titleMedium)
                Text("Signed in as $userEmail", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                BigPrimaryButton(
                    text = "Export everything (CSV)",
                    onClick = {
                        val csv = CsvExport.exportAllCsv(data.children, data.schools, data.locations, data.sessions, data.payments, data.results)
                        CoachIntents.shareText(context, csv, "Export RUN 360 CSV")
                    },
                    modifier = Modifier.testTag("export_all_csv_button"),
                )
                if (data.profile.testDataSeeded) {
                    BigOutlinedButton(
                        text = "Clear test data",
                        onClick = { confirmClearTest = true },
                        borderColor = CoachAlertRed,
                        textColor = CoachAlertRed,
                        modifier = Modifier.testTag("clear_test_data_button"),
                    )
                } else {
                    BigOutlinedButton(
                        text = "Reload sample test data",
                        onClick = onReloadTestData,
                    )
                }
                BigOutlinedButton(
                    text = "Sign out of Google",
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button"),
                )
            }

            // About card (Part C + Part D Check for updates)
            SectionCard(modifier = Modifier.testTag("settings_about_card")) {
                Text("About", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "RUN 360",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = CoachTeal,
                )
                Text(
                    text = "Version $installedVersionName",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag("settings_about_version"),
                )
                Text(
                    text = "Built by Saheel Shah",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoachTextMuted,
                )
                Text(
                    text = "\u00A9 2026 Saheel Shah. All rights reserved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoachTextMuted,
                    modifier = Modifier.testTag("settings_about_copyright"),
                )
                if (updateStatusText.isNotBlank()) {
                    Text(
                        text = updateStatusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (availableUpdate != null) CoachTeal else CoachTextMuted,
                        fontWeight = if (availableUpdate != null) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
                if (availableUpdate != null) {
                    BigPrimaryButton(
                        text = "Update now (v${availableUpdate.version})",
                        onClick = { onUpdateNow(availableUpdate) },
                        modifier = Modifier.testTag("settings_update_now_button"),
                    )
                }
                BigOutlinedButton(
                    text = if (isCheckingUpdates) "Checking…" else "Check for updates",
                    enabled = !isCheckingUpdates,
                    onClick = onCheckForUpdates,
                    modifier = Modifier.testTag("settings_check_updates_button"),
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (confirmClearTest) {
        AlertDialog(
            onDismissRequest = { confirmClearTest = false },
            title = { Text("Clear sample test data?") },
            text = { Text("Removes only the fake sample athletes, sessions, schools, and payments. Anything you added yourself is kept.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearTest = false
                        onClearTestData()
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Clear test data", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearTest = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    editingLocation?.let { loc ->
        var editName by remember(loc.id) { mutableStateOf(loc.name) }
        var editNotes by remember(loc.id) { mutableStateOf(loc.notes) }
        var editLoop by remember(loc.id) { mutableStateOf(loc.loopLengthMeters?.toString().orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingLocation = null },
            title = { Text("Edit location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(
                        value = editLoop,
                        onValueChange = { editLoop = it.filter { c -> c.isDigit() } },
                        label = { Text("Loop length (metres, optional)") },
                        placeholder = { Text("e.g. 380") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    OutlinedTextField(value = editNotes, onValueChange = { editNotes = it }, label = { Text("Notes (optional)") })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editName.isNotBlank()) {
                            onUpdateLocation(loc.id, editName, editNotes, editLoop.toLongOrNull()?.takeIf { it > 0L })
                            editingLocation = null
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Save", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingLocation = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }
}

package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Child
import com.example.data.RaceResult
import com.example.domain.CoachFormat
import com.example.domain.CoachIntents
import com.example.domain.MessageComposer
import com.example.domain.PaymentStatus
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachAlertRedSoft
import com.example.ui.theme.CoachAmberSoft
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachPaidGreen
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachText
import com.example.ui.theme.CoachTextMuted

@Composable
fun ChildDetailScreen(
    childId: String,
    data: CoachDataState,
    onBack: () -> Unit,
    onEditChild: (String) -> Unit,
    onArchiveChild: (Child) -> Unit,
    onSendTerms: (Child) -> Unit,
    onRecordAcceptance: (childId: String, parentName: String, allowName: Boolean, notes: String) -> Unit,
    onOpenMessageDraft: (MessageDraftRequest) -> Unit,
    onSaveResult: (RaceResult) -> Unit,
) {
    val context = LocalContext.current
    val child = data.childrenById[childId]
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showAcceptDialog by remember { mutableStateOf(false) }
    var showAddResultDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    if (child == null) {
        Scaffold(
            containerColor = CoachBackground,
            topBar = { CoachTopBar("Athlete", onBack = onBack) },
        ) { p ->
            EmptyStateShoe("Athlete not found.", modifier = Modifier.padding(p))
        }
        return
    }

    val schoolName = data.schoolsById[child.schoolId] ?: "Unknown school"
    val age = CoachFormat.calculateAge(child.dobIso, child.ageFallback)
    val squadsLabel = child.squadIds.mapNotNull { data.squadsById[it]?.name }.joinToString(", ").ifBlank { "No squad yet" }
    val monthPrefix = CoachFormat.currentMonthPrefix()
    val childSessions = remember(data.sessions, childId) { data.sessions.filter { childId in it.childIds } }
    val sessionsThisMonth = remember(childSessions, monthPrefix) { childSessions.count { it.dateIso.startsWith(monthPrefix) } }
    val balance = data.childBalances.firstOrNull { it.child.id == childId }
    val childResults = remember(data.results, childId) { data.results.filter { it.childId == childId } }
    val latestAcceptance = remember(data.termsAcceptances, childId) { data.termsAcceptances.firstOrNull { it.childId == childId } }

    // Gather timed efforts grouped by distance for chart + PB display
    val timesByDistance = remember(childSessions, childId) {
        val grouped = mutableMapOf<String, MutableList<TimedPoint>>()
        childSessions.forEach { s ->
            s.times.filter { it.childId == childId && it.timeMs > 0L }.forEach { t ->
                val dist = t.distance.ifBlank { "Effort" }
                grouped.getOrPut(dist) { mutableListOf() }.add(
                    TimedPoint(dateIso = s.dateIso, timeMs = t.timeMs, display = t.timeDisplay.ifBlank { CoachFormat.formatMsShort(t.timeMs) })
                )
            }
        }
        grouped
    }

    Scaffold(
        containerColor = CoachBackground,
        topBar = {
            CoachTopBar(
                title = child.fullName.ifBlank { child.firstName },
                onBack = onBack,
                actions = {
                    TextButton(
                        onClick = { onEditChild(child.id) },
                        modifier = Modifier.testTag("edit_child_button"),
                    ) { Text("Edit", style = MaterialTheme.typography.labelLarge, color = CoachTeal) }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Medical notes in prominent red-bordered box at top
            if (child.hasMedicalNotes) {
                SectionCard(borderColor = CoachAlertRed, containerColor = CoachAlertRedSoft) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LineIcon(R.drawable.ic_medical, contentDescription = "Medical alert", size = 30.dp, tint = CoachAlertRed)
                        Text("Medical notes", style = MaterialTheme.typography.titleMedium, color = CoachAlertRed, fontWeight = FontWeight.Bold)
                    }
                    Text(child.medicalNotes, style = MaterialTheme.typography.bodyLarge, color = CoachText)
                }
            }

            // Key details
            SectionCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = CircleShape,
                        color = CoachTealSoft,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = child.firstName.take(1).uppercase(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = CoachTeal,
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("$schoolName · $age years old", style = MaterialTheme.typography.titleMedium)
                        Text("Squads: $squadsLabel", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                    }
                }
                child.parents.filter { it.name.isNotBlank() || it.phone.isNotBlank() }.forEach { parent ->
                    Text(
                        text = listOfNotNull(parent.name.ifBlank { null }, parent.phone.ifBlank { null }).joinToString(" · "),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (parent.email.isNotBlank()) {
                        Text(parent.email, style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                    }
                }
                if (child.emergencyContactName.isNotBlank() || child.emergencyContactPhone.isNotBlank()) {
                    Text(
                        text = "Emergency: ${child.emergencyContactName} ${child.emergencyContactPhone}".trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoachTextMuted,
                    )
                }
            }

            // Consent & Terms card
            SectionCard {
                val statusLabel = when (child.termsStatus) {
                    Child.TERMS_ACCEPTED -> "Accepted"
                    Child.TERMS_WAITING -> "Waiting for parent reply"
                    else -> "Not sent yet"
                }
                Text("Terms & name privacy", style = MaterialTheme.typography.titleMedium)
                Text("Terms status: $statusLabel", style = MaterialTheme.typography.bodyLarge)
                if (child.termsStatus == Child.TERMS_ACCEPTED && child.termsAcceptedAtIso.isNotBlank()) {
                    Text(
                        text = "Accepted ${CoachFormat.formatAcceptedAt(child.termsAcceptedAtIso)}" +
                            (latestAcceptance?.let { " · v${it.versionNumber} by ${it.parentName}" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoachTextMuted,
                    )
                }
                Text(
                    text = "Name may be shared in group messages: ${if (child.nameShareAllowed) "Yes" else "No"}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (child.nameShareAllowed) CoachPaidGreen else CoachAlertRed,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BigPrimaryButton(
                        text = "Send terms",
                        onClick = { onSendTerms(child) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_terms_button"),
                    )
                    BigOutlinedButton(
                        text = "Log reply",
                        onClick = { showAcceptDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("log_terms_acceptance_button"),
                    )
                }
            }

            // Attendance & payment balance
            SectionCard {
                Text("This month", style = MaterialTheme.typography.titleMedium)
                Text("Sessions attended: $sessionsThisMonth", style = MaterialTheme.typography.bodyLarge)
                if (balance != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentDot(status = balance.status, showLabel = true)
                        Text(
                            text = "· Balance: ${CoachFormat.formatKes(balance.balanceKes.coerceAtLeast(0L))}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(balance.feeModelLabel, style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                    if (balance.balanceKes > 0L) {
                        val parentRow = data.parentBalances.firstOrNull { r -> r.children.any { it.id == childId } }
                        BigOutlinedButton(
                            text = "Payment reminder",
                            onClick = {
                                if (parentRow != null) {
                                    val msg = MessageComposer.paymentReminder(
                                        parentRow,
                                        CoachFormat.formatMonthLabel(monthPrefix),
                                    )
                                    onOpenMessageDraft(
                                        MessageDraftRequest(
                                            type = MessageComposer.TYPE_PAYMENT_REMINDER,
                                            childId = child.id,
                                            parentPhone = parentRow.parentPhone,
                                            parentEmail = parentRow.parentEmail,
                                            recipientLabel = parentRow.parentName,
                                            prefilledText = msg,
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("child_payment_reminder_button"),
                        )
                    }
                }
            }

            // Times history line chart & PBs
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TintedLineIconBadge(
                        resId = R.drawable.ic_progress,
                        contentDescription = "Progress",
                        containerSize = 44.dp,
                        iconSize = 26.dp,
                        containerColor = CoachTealSoft,
                        iconTint = CoachTeal,
                        cornerRadius = 14.dp,
                    )
                    Text("Times history", style = MaterialTheme.typography.titleMedium)
                }
                if (timesByDistance.isEmpty()) {
                    Text("No timed efforts logged yet.", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                } else {
                    timesByDistance.forEach { (distance, pts) ->
                        val best = pts.minByOrNull { it.timeMs }
                        Text(
                            text = "$distance · PB: ${best?.display.orEmpty()}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TimesLineChart(points = pts)
                    }
                }
                BigOutlinedButton(
                    text = "Progress report",
                    onClick = { showReportDialog = true },
                    modifier = Modifier.testTag("progress_report_button"),
                )
            }

            // Sports day & race results
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TintedLineIconBadge(
                        resId = R.drawable.ic_medal,
                        contentDescription = "Results",
                        containerSize = 44.dp,
                        iconSize = 26.dp,
                        containerColor = CoachAmberSoft,
                        iconTint = Color(0xFFB37400),
                        cornerRadius = 14.dp,
                    )
                    Text("Sports day & race results", style = MaterialTheme.typography.titleMedium)
                }
                StoryIllustration(
                    resId = R.drawable.img_medal_finish_1798467626927,
                    contentDescription = "Child celebrating crossing a sports day finish line with a medal",
                    aspectRatio = 16f / 10f,
                    cornerRadius = 16.dp,
                )
                if (childResults.isEmpty()) {
                    Text("No race results yet.", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                } else {
                    childResults.forEach { r ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(r.event, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = listOfNotNull(
                                    CoachFormat.formatDateIso(r.dateIso).ifBlank { null },
                                    r.timeDisplay.ifBlank { null },
                                    r.position.ifBlank { null },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoachTextMuted,
                            )
                        }
                    }
                }
                BigOutlinedButton(
                    text = "+ Add result",
                    onClick = { showAddResultDialog = true },
                    modifier = Modifier.testTag("add_result_button"),
                )
            }

            // Recent sessions
            SectionCard {
                Text("Recent sessions", style = MaterialTheme.typography.titleMedium)
                if (childSessions.isEmpty()) {
                    Text("No sessions logged yet.", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                } else {
                    childSessions.take(5).forEach { s ->
                        val loc = data.locationsById[s.locationId]?.name.orEmpty()
                        Column {
                            Text(
                                text = "${CoachFormat.formatDateIso(s.dateIso)} · ${s.type}" + if (loc.isNotBlank()) " · $loc" else "",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(s.mainSet, style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                        }
                    }
                }
            }

            if (child.active) {
                BigOutlinedButton(
                    text = "Archive athlete (keeps history)",
                    onClick = { showArchiveConfirm = true },
                    borderColor = CoachAlertRed,
                    textColor = CoachAlertRed,
                    modifier = Modifier.testTag("archive_child_button"),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text("Archive ${child.firstName}?") },
            text = { Text("Their sessions, times, and payment history are always kept safely. You can restore them anytime from Athletes.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showArchiveConfirm = false
                        onArchiveChild(child)
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Archive", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    if (showAcceptDialog) {
        var parentName by remember { mutableStateOf(child.primaryParent?.name.orEmpty()) }
        var allowName by remember { mutableStateOf(child.nameShareAllowed) }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAcceptDialog = false },
            title = { Text("Record parent consent") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Log the parent's reply for terms version ${data.currentTermsVersion?.versionNumber ?: 1}.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = parentName,
                        onValueChange = { parentName = it },
                        label = { Text("Parent / guardian name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = allowName, onCheckedChange = { allowName = it })
                        Text("May ${child.firstName}'s name be shared in group messages?", style = MaterialTheme.typography.bodyMedium)
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Reply note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRecordAcceptance(child.id, parentName.ifBlank { "Parent" }, allowName, notes)
                        showAcceptDialog = false
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Save consent", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAcceptDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    if (showAddResultDialog) {
        var event by remember { mutableStateOf("") }
        var dateIso by remember { mutableStateOf(CoachFormat.todayIso()) }
        var distance by remember { mutableStateOf("100m") }
        var timeText by remember { mutableStateOf("") }
        var position by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddResultDialog = false },
            title = { Text("Add race result") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = event, onValueChange = { event = it }, label = { Text("Event (e.g. Sports day 100 m)") }, singleLine = true)
                    DatePickerField(label = "Date", dateIso = dateIso, onDateSelected = { dateIso = it })
                    OutlinedTextField(value = distance, onValueChange = { distance = it }, label = { Text("Distance (optional)") }, singleLine = true)
                    OutlinedTextField(value = timeText, onValueChange = { timeText = it }, label = { Text("Time (mm:ss or ss.hh)") }, singleLine = true)
                    OutlinedTextField(value = position, onValueChange = { position = it }, label = { Text("Position (e.g. 1st)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (event.isNotBlank()) {
                            val ms = CoachFormat.parseTimeToMs(timeText).takeIf { it > 0L }
                            onSaveResult(
                                RaceResult(
                                    childId = child.id,
                                    event = event,
                                    dateIso = dateIso,
                                    distance = distance,
                                    timeDisplay = timeText.trim(),
                                    timeMs = ms,
                                    position = position.trim(),
                                )
                            )
                            showAddResultDialog = false
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Save", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddResultDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    if (showReportDialog) {
        var comment by remember { mutableStateOf("") }
        val bestList = timesByDistance.mapNotNull { (dist, pts) ->
            pts.minByOrNull { it.timeMs }?.let { dist to it.display }
        }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("${child.firstName}'s progress report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sent only to ${child.firstName}'s own parent.", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("Short coach comment") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val report = MessageComposer.progressReport(
                            child = child,
                            sessionsThisTerm = childSessions.size,
                            bestTimes = bestList,
                            results = childResults,
                            coachComment = comment,
                        )
                        showReportDialog = false
                        CoachIntents.openWhatsApp(context, child.primaryParent?.phone.orEmpty(), report)
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Send on WhatsApp", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }
}

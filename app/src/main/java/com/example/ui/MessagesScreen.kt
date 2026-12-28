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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CoachFormat
import com.example.domain.CoachIntents
import com.example.domain.MessageComposer
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachTextMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessagesScreen(
    data: CoachDataState,
    initialDraft: MessageDraftRequest?,
    onBack: () -> Unit,
    onLogMessage: (type: String, recipients: String, namesShown: Boolean, channel: String, preview: String) -> Unit,
) {
    val context = LocalContext.current

    var selectedType by remember { mutableStateOf(initialDraft?.type ?: MessageComposer.TYPE_SESSION_UPDATE) }
    // Privacy rule: "Show children's names" defaults strictly to OFF!
    var showNames by remember { mutableStateOf(false) }
    var selectedSessionId by remember { mutableStateOf(initialDraft?.sessionId ?: data.sessions.firstOrNull()?.id.orEmpty()) }
    var selectedPlanId by remember { mutableStateOf(initialDraft?.planId ?: data.plans.firstOrNull()?.id.orEmpty()) }
    var selectedChildId by remember { mutableStateOf(initialDraft?.childId ?: data.activeChildren.firstOrNull()?.id.orEmpty()) }
    var cancelReason by remember { mutableStateOf(MessageComposer.CANCELLATION_REASONS.first()) }
    var nextSessionText by remember { mutableStateOf(data.nextPlannedSessionText()) }

    var recipientPhone by remember { mutableStateOf(initialDraft?.parentPhone.orEmpty()) }
    var recipientEmail by remember { mutableStateOf(initialDraft?.parentEmail.orEmpty()) }
    var recipientLabel by remember { mutableStateOf(initialDraft?.recipientLabel ?: "Parents group") }
    var draftText by remember { mutableStateOf(initialDraft?.prefilledText.orEmpty()) }
    var userEditedManually by remember { mutableStateOf(initialDraft?.prefilledText != null) }

    fun regenerate() {
        val text = when (selectedType) {
            MessageComposer.TYPE_SESSION_UPDATE -> {
                val session = data.sessions.firstOrNull { it.id == selectedSessionId } ?: data.sessions.firstOrNull()
                if (session == null) {
                    "Hi everyone, here's today's training update. Great effort from the group today."
                } else {
                    val loc = data.locationsById[session.locationId]
                    val plannedNext = nextSessionText.ifBlank { data.nextPlannedSessionText(session.dateIso) }
                    MessageComposer.sessionUpdate(
                        session = session,
                        locationName = loc?.name.orEmpty(),
                        childrenById = data.childrenById,
                        showNames = showNames,
                        nextSessionText = plannedNext,
                        locationLoopMeters = loc?.loopLengthMeters,
                    )
                }
            }
            MessageComposer.TYPE_PLAN_AHEAD -> {
                val plan = data.plans.firstOrNull { it.id == selectedPlanId } ?: data.plans.firstOrNull()
                if (plan == null) {
                    "Hi everyone, here is our training plan for the week."
                } else {
                    MessageComposer.planAhead(
                        plan = plan,
                        locationsById = data.locationsById,
                        templatesById = data.templatesById,
                        squadNames = plan.squadIds.mapNotNull { data.squadsById[it]?.name },
                        showNames = showNames,
                        namedChildren = plan.childIds.mapNotNull { data.childrenById[it] },
                    )
                }
            }
            MessageComposer.TYPE_CANCELLATION -> {
                val loc = data.activeLocations.firstOrNull()?.name.orEmpty()
                MessageComposer.cancellation(loc, cancelReason, nextSessionText)
            }
            MessageComposer.TYPE_PAYMENT_REMINDER -> {
                val row = data.parentBalances.firstOrNull { r -> r.balanceKes > 0L && (selectedChildId.isBlank() || r.children.any { it.id == selectedChildId }) }
                    ?: data.parentBalances.firstOrNull()
                if (row != null) {
                    recipientPhone = row.parentPhone
                    recipientEmail = row.parentEmail
                    recipientLabel = row.parentName
                    MessageComposer.paymentReminder(row, CoachFormat.formatMonthLabel(CoachFormat.currentMonthPrefix()))
                } else {
                    "Hi, thank you — all training fees are up to date."
                }
            }
            MessageComposer.TYPE_TERMS_REQUEST -> {
                val child = data.childrenById[selectedChildId] ?: data.activeChildren.firstOrNull()
                val terms = data.currentTermsVersion
                if (child != null && terms != null) {
                    recipientPhone = child.primaryParent?.phone.orEmpty()
                    recipientEmail = child.primaryParent?.email.orEmpty()
                    recipientLabel = child.primaryParent?.name?.ifBlank { "${child.firstName}'s parent" } ?: "${child.firstName}'s parent"
                    MessageComposer.termsRequest(child, terms.text, terms.versionNumber)
                } else {
                    "Please read and confirm our youth running training terms."
                }
            }
            MessageComposer.TYPE_PROGRESS_REPORT -> {
                val child = data.childrenById[selectedChildId] ?: data.activeChildren.firstOrNull()
                if (child != null) {
                    recipientPhone = child.primaryParent?.phone.orEmpty()
                    recipientEmail = child.primaryParent?.email.orEmpty()
                    recipientLabel = child.primaryParent?.name?.ifBlank { "${child.firstName}'s parent" } ?: "${child.firstName}'s parent"
                    val sessionsCount = data.sessions.count { child.id in it.childIds }
                    val results = data.results.filter { it.childId == child.id }
                    MessageComposer.progressReport(child, sessionsCount, emptyList(), results, "")
                } else {
                    "Athlete progress report"
                }
            }
            else -> draftText
        }
        draftText = text
        userEditedManually = false
    }

    LaunchedEffect(selectedType, showNames, selectedSessionId, selectedPlanId, selectedChildId, cancelReason) {
        if (!userEditedManually) {
            regenerate()
        }
    }

    Scaffold(
        containerColor = CoachBackground,
        topBar = { CoachTopBar("Messages", onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Message type picker
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TintedLineIconBadge(
                        resId = R.drawable.ic_messages,
                        contentDescription = "Messages",
                        containerSize = 44.dp,
                        iconSize = 26.dp,
                        containerColor = CoachTealSoft,
                        iconTint = CoachTeal,
                        cornerRadius = 14.dp,
                    )
                    Text("1. Message type", style = MaterialTheme.typography.titleMedium)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MessageComposer.ALL_TYPES.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = {
                                selectedType = t
                                userEditedManually = false
                            },
                            label = { Text(t) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CoachTealSoft, selectedLabelColor = CoachTeal),
                        )
                    }
                }

                if (selectedType == MessageComposer.TYPE_CANCELLATION) {
                    Text("Quick reason", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MessageComposer.CANCELLATION_REASONS.forEach { r ->
                            val reasonIcon = when (r) {
                                "Rain" -> Icons.Filled.WaterDrop
                                "Venue unavailable" -> Icons.Filled.LocationOff
                                "Coach unwell" -> Icons.Filled.MedicalServices
                                else -> Icons.Filled.Info
                            }
                            FilterChip(
                                selected = cancelReason == r,
                                onClick = {
                                    cancelReason = r
                                    userEditedManually = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = reasonIcon,
                                        contentDescription = null,
                                        tint = if (cancelReason == r) CoachTeal else CoachTextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                label = { Text(r) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CoachTealSoft, selectedLabelColor = CoachTeal),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = nextSessionText,
                        onValueChange = {
                            nextSessionText = it
                            userEditedManually = false
                        },
                        label = { Text("Next session") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (selectedType == MessageComposer.TYPE_SESSION_UPDATE && data.sessions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.sessions.take(4).forEach { s ->
                            FilterChip(
                                selected = selectedSessionId == s.id,
                                onClick = {
                                    selectedSessionId = s.id
                                    userEditedManually = false
                                },
                                label = { Text("${CoachFormat.formatDateIso(s.dateIso)} ${s.type}") },
                            )
                        }
                    }
                }

                if (selectedType in listOf(MessageComposer.TYPE_PAYMENT_REMINDER, MessageComposer.TYPE_TERMS_REQUEST, MessageComposer.TYPE_PROGRESS_REPORT)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.activeChildren.take(8).forEach { ch ->
                            FilterChip(
                                selected = selectedChildId == ch.id,
                                onClick = {
                                    selectedChildId = ch.id
                                    userEditedManually = false
                                },
                                label = { Text(ch.firstName) },
                            )
                        }
                    }
                }
            }

            // Privacy switch (default OFF)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show children's names", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (showNames) {
                                "Only children whose parent said Yes will be named."
                            } else {
                                "Off by default — uses \"the group\" with no names."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoachTextMuted,
                        )
                    }
                    Switch(
                        checked = showNames,
                        onCheckedChange = {
                            showNames = it
                            userEditedManually = false
                        },
                        modifier = Modifier.testTag("messages_show_names_switch"),
                    )
                }
            }

            // Editable message box
            SectionCard {
                Text("2. Review & edit message", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = draftText,
                    onValueChange = {
                        draftText = it
                        userEditedManually = true
                    },
                    minLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("message_draft_input"),
                )
            }

            // Sending buttons (nothing sends automatically)
            BigPrimaryButton(
                text = "Send on WhatsApp to one parent",
                onClick = {
                    onLogMessage(selectedType, recipientLabel, showNames, "WhatsApp", draftText.take(180))
                    CoachIntents.openWhatsApp(context, recipientPhone, draftText)
                },
                modifier = Modifier.testTag("send_whatsapp_parent_button"),
            )
            BigOutlinedButton(
                text = "Share to a WhatsApp group",
                onClick = {
                    onLogMessage(selectedType, "Group share", showNames, "Share Sheet", draftText.take(180))
                    CoachIntents.shareText(context, draftText, "Share to WhatsApp group")
                },
                modifier = Modifier.testTag("share_whatsapp_group_button"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BigOutlinedButton(
                    text = "Copy",
                    onClick = {
                        onLogMessage(selectedType, recipientLabel, showNames, "Copy", draftText.take(180))
                        CoachIntents.copyToClipboard(context, draftText)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("copy_message_button"),
                )
                BigOutlinedButton(
                    text = "Email",
                    onClick = {
                        onLogMessage(selectedType, recipientEmail.ifBlank { recipientLabel }, showNames, "Email", draftText.take(180))
                        CoachIntents.openEmail(context, recipientEmail, "RUN 360: $selectedType", draftText)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("email_message_button"),
                )
            }

            // Message log
            if (data.messageLogs.isNotEmpty()) {
                SectionCard {
                    Text("Recent messages made", style = MaterialTheme.typography.titleMedium)
                    data.messageLogs.take(6).forEach { log ->
                        Column {
                            Text(
                                text = "${CoachFormat.formatDateIso(log.dateIso)} · ${log.type} (${log.channel})",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "To: ${log.recipients} · Names: ${if (log.namesShown) "On" else "Off"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoachTextMuted,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

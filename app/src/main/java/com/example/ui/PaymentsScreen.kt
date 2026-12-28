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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Payment
import com.example.domain.CoachFormat
import com.example.domain.CoachIntents
import com.example.domain.CsvExport
import com.example.domain.FeeCalculator
import com.example.domain.MessageComposer
import com.example.domain.ParentBalanceRow
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachAmberSoft
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachText
import com.example.ui.theme.CoachTextMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentsScreen(
    data: CoachDataState,
    onBack: () -> Unit,
    onRecordPayment: (Payment) -> Unit,
    onReversePayment: (Payment) -> Unit,
    onOpenReminderMessage: (MessageDraftRequest) -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val monthPrefix = CoachFormat.currentMonthPrefix()
    val monthLabel = CoachFormat.formatMonthLabel(monthPrefix)
    val summary = remember(data.childBalances, data.parentBalances, data.sessions, data.payments, data.schoolsById) {
        FeeCalculator.buildMonthlySummary(monthPrefix, data.schoolsById, data.childBalances, data.parentBalances, data.sessions, data.payments)
    }

    var reverseTarget by remember { mutableStateOf<Payment?>(null) }

    Scaffold(
        containerColor = CoachBackground,
        topBar = { CoachTopBar("Payments", onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CoachBackground,
                contentColor = CoachTeal,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = CoachTeal,
                    )
                },
            ) {
                listOf("Who owes", "Record", "Summary").forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.height(52.dp).testTag("payments_tab_$idx"),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    0 -> WhoOwesTab(
                        rows = data.parentBalances,
                        monthLabel = monthLabel,
                        onRemind = { row ->
                            val msg = MessageComposer.paymentReminder(row, monthLabel)
                            onOpenReminderMessage(
                                MessageDraftRequest(
                                    type = MessageComposer.TYPE_PAYMENT_REMINDER,
                                    parentPhone = row.parentPhone,
                                    parentEmail = row.parentEmail,
                                    recipientLabel = row.parentName,
                                    prefilledText = msg,
                                )
                            )
                        },
                        onQuickRecord = { selectedTab = 1 },
                    )
                    1 -> RecordPaymentTab(
                        data = data,
                        onSavePayment = { payment ->
                            onRecordPayment(payment)
                            selectedTab = 0
                        },
                        onRequestReverse = { reverseTarget = it },
                    )
                    2 -> {
                        SectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TintedLineIconBadge(
                                    resId = R.drawable.ic_payments,
                                    contentDescription = "Monthly summary",
                                    containerSize = 44.dp,
                                    iconSize = 26.dp,
                                    containerColor = CoachAmberSoft,
                                    iconTint = Color(0xFFB37400),
                                    cornerRadius = 14.dp,
                                )
                                Text("Summary · $monthLabel", style = MaterialTheme.typography.titleLarge)
                            }
                            Text("Sessions run: ${summary.sessionsRun}", style = MaterialTheme.typography.bodyLarge)
                            Text("Child-sessions attended: ${summary.childSessionsAttended}", style = MaterialTheme.typography.bodyLarge)
                            Text("Fees due: ${CoachFormat.formatKes(summary.feesDueKes)}", style = MaterialTheme.typography.bodyLarge)
                            Text("Collected: ${CoachFormat.formatKes(summary.collectedKes)}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = CoachTeal)
                            Text(
                                text = "Outstanding: ${CoachFormat.formatKes(summary.outstandingKes)}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.outstandingKes > 0) CoachAlertRed else CoachTeal,
                            )
                        }

                        SectionCard {
                            Text("By school", style = MaterialTheme.typography.titleMedium)
                            summary.bySchool.forEach { s ->
                                Text(
                                    text = "${s.schoolName}: ${s.childCount} athletes · Due ${CoachFormat.formatKes(s.dueKes)} · Owing ${CoachFormat.formatKes(s.outstandingKes)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoachText,
                                )
                            }
                        }

                        BigPrimaryButton(
                            text = "Share monthly summary",
                            onClick = {
                                CoachIntents.shareText(context, CsvExport.monthlySummaryText(summary), "Share summary")
                            },
                            modifier = Modifier.testTag("share_monthly_summary_button"),
                        )
                        BigOutlinedButton(
                            text = "Share summary CSV",
                            onClick = {
                                CoachIntents.shareText(context, CsvExport.monthlySummaryCsv(summary), "Share CSV")
                            },
                            modifier = Modifier.testTag("share_monthly_csv_button"),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    reverseTarget?.let { payment ->
        AlertDialog(
            onDismissRequest = { reverseTarget = null },
            title = { Text("Reverse this payment?") },
            text = {
                Text(
                    "Payments are never silently deleted. RUN 360 will add a reversing entry of ${CoachFormat.formatKes(-kotlin.math.abs(payment.amountKes))} for ${payment.parentName}."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onReversePayment(payment)
                        reverseTarget = null
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Add reversal", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { reverseTarget = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }
}

@Composable
private fun WhoOwesTab(
    rows: List<ParentBalanceRow>,
    monthLabel: String,
    onRemind: (ParentBalanceRow) -> Unit,
    onQuickRecord: () -> Unit,
) {
    if (rows.isEmpty()) {
        EmptyStateShoe("No balances yet. Add athletes and log sessions first.")
        return
    }
    Text("Showing $monthLabel · Largest balance first", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
    BigPrimaryButton(text = "+ Record payment", onClick = onQuickRecord, modifier = Modifier.testTag("record_payment_shortcut"))
    rows.forEach { row ->
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.parentName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = row.children.joinToString(", ") { it.firstName },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoachTextMuted,
                    )
                }
                PaymentDot(status = row.status, showLabel = true)
            }
            Text(
                text = "${row.sessionsAttendedThisMonth} session${if (row.sessionsAttendedThisMonth == 1) "" else "s"} · " +
                    "Paid ${CoachFormat.formatKes(row.totalPaidKes)} · " +
                    "Balance ${CoachFormat.formatKes(row.balanceKes.coerceAtLeast(0L))}",
                style = MaterialTheme.typography.bodyLarge,
            )
            if (row.balanceKes > 0L) {
                BigOutlinedButton(
                    text = "Remind on WhatsApp",
                    onClick = { onRemind(row) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordPaymentTab(
    data: CoachDataState,
    onSavePayment: (Payment) -> Unit,
    onRequestReverse: (Payment) -> Unit,
) {
    var selectedParentKey by remember { mutableStateOf(data.parentBalances.firstOrNull()?.groupKey.orEmpty()) }
    var amountText by remember { mutableStateOf(data.profile.defaultFeeKes.toString()) }
    var dateIso by remember { mutableStateOf(CoachFormat.todayIso()) }
    var method by remember { mutableStateOf(Payment.METHOD_MPESA) }
    var mpesaCode by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val activeRow = data.parentBalances.firstOrNull { it.groupKey == selectedParentKey } ?: data.parentBalances.firstOrNull()

    SectionCard {
        Text("Record a payment", style = MaterialTheme.typography.titleMedium)
        Text("Parent / family", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            data.parentBalances.forEach { row ->
                FilterChip(
                    selected = selectedParentKey == row.groupKey,
                    onClick = {
                        selectedParentKey = row.groupKey
                        if (row.balanceKes > 0L) amountText = row.balanceKes.toString()
                    },
                    label = { Text("${row.parentName} (${row.children.joinToString("&") { it.firstName }})") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CoachTealSoft, selectedLabelColor = CoachTeal),
                )
            }
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { c -> c.isDigit() } },
            label = { Text("Amount (KES)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"),
        )
        DatePickerField(label = "Date", dateIso = dateIso, onDateSelected = { dateIso = it })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Payment.METHODS.forEach { m ->
                val methodIcon = when (m) {
                    Payment.METHOD_MPESA -> Icons.Filled.PhoneAndroid
                    Payment.METHOD_CASH -> Icons.Filled.Payments
                    else -> Icons.Filled.AccountBalance
                }
                FilterChip(
                    selected = method == m,
                    onClick = { method = m },
                    leadingIcon = {
                        Icon(
                            imageVector = methodIcon,
                            contentDescription = null,
                            tint = if (method == m) CoachTeal else CoachTextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = { Text(m) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CoachTealSoft, selectedLabelColor = CoachTeal),
                )
            }
        }
        if (method == Payment.METHOD_MPESA) {
            OutlinedTextField(
                value = mpesaCode,
                onValueChange = { mpesaCode = it.uppercase() },
                label = { Text("M-Pesa code (optional, e.g. SLK4XXXXXX)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        BigPrimaryButton(
            text = "Save payment",
            onClick = {
                val amount = amountText.toLongOrNull() ?: 0L
                if (activeRow != null && amount > 0L) {
                    onSavePayment(
                        Payment(
                            childIds = activeRow.children.map { it.id },
                            parentName = activeRow.parentName,
                            amountKes = amount,
                            dateIso = dateIso,
                            method = method,
                            mpesaCode = mpesaCode,
                            note = note,
                        )
                    )
                }
            },
            modifier = Modifier.testTag("save_payment_button"),
        )
    }

    if (data.payments.isNotEmpty()) {
        SectionCard {
            Text("Recent entries", style = MaterialTheme.typography.titleMedium)
            data.payments.take(10).forEach { p ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${p.parentName.ifBlank { "Payment" }} · ${CoachFormat.formatKes(p.amountKes)}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (p.reversal) CoachAlertRed else CoachText,
                        )
                        Text(
                            text = "${CoachFormat.formatDateIso(p.dateIso)} · ${p.method}" +
                                (if (p.mpesaCode.isNotBlank()) " · ${p.mpesaCode}" else "") +
                                (if (p.reversal) " (reversal)" else ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoachTextMuted,
                        )
                    }
                    if (!p.reversal && p.amountKes > 0L) {
                        TextButton(onClick = { onRequestReverse(p) }) {
                            Text("Reverse", color = CoachAlertRed)
                        }
                    }
                }
            }
        }
    }
}

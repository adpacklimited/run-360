package com.example.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CoachFormat
import com.example.ui.theme.CoachAmber
import com.example.ui.theme.CoachAmberSoft
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachOutline
import com.example.ui.theme.CoachSurface
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachText
import com.example.ui.theme.CoachTextMuted

@Composable
fun HomeScreen(
    data: CoachDataState,
    availableUpdate: com.example.domain.ReleaseInfo? = null,
    onUpdateNow: (com.example.domain.ReleaseInfo) -> Unit = {},
    onDismissUpdate: (com.example.domain.ReleaseInfo) -> Unit = {},
    onOpenAthletes: () -> Unit,
    onOpenLogSession: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartPlannedSession: (SessionPrefill) -> Unit,
) {
    val todayPlanned = data.todayPlannedSession
    val todayFormatted = CoachFormat.formatDateIso(CoachFormat.todayIso())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(modifier = Modifier.height(2.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = CoachFormat.greeting(),
                style = MaterialTheme.typography.displaySmall,
                color = CoachText,
            )
            Text(
                text = todayFormatted,
                style = MaterialTheme.typography.bodyLarge,
                color = CoachTextMuted,
            )
        }

        if (availableUpdate != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_update_banner"),
                shape = RoundedCornerShape(16.dp),
                color = CoachTealSoft,
                border = BorderStroke(1.5.dp, CoachTeal.copy(alpha = 0.7f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "A new version is ready (v${availableUpdate.version})",
                        style = MaterialTheme.typography.titleMedium,
                        color = CoachText,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigPrimaryButton(
                            text = "Update now",
                            onClick = { onUpdateNow(availableUpdate) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_update_now_button"),
                        )
                        BigOutlinedButton(
                            text = "Later",
                            onClick = { onDismissUpdate(availableUpdate) },
                            modifier = Modifier
                                .weight(0.7f)
                                .height(48.dp)
                                .testTag("home_update_later_button"),
                        )
                    }
                }
            }
        }

        if (todayPlanned != null) {
            val (plan, indexedDay) = todayPlanned
            val (dayIdx, day) = indexedDay
            val timeStr = CoachFormat.formatTime12(day.timeText)
            val locName = data.locationsById[day.locationId]?.name.orEmpty()
            val resolvedSquads = if (day.squadIds.isNotEmpty()) day.squadIds else plan.squadIds
            val squadLabel = resolvedSquads.mapNotNull { data.squadsById[it]?.name }.joinToString(", ")
            val summary = day.summary.ifBlank { day.type }.ifBlank { "Planned session" }
            val detailLine = listOfNotNull(
                if (timeStr.isNotBlank()) "Today $timeStr: $summary" else "Today: $summary",
                locName.ifBlank { null },
                squadLabel.ifBlank { null },
            ).joinToString(" · ")
            val startAction = {
                onStartPlannedSession(
                    com.example.domain.PlanDomain.planDayToSessionPrefill(
                        plan = plan,
                        dayIndex = dayIdx,
                        day = day,
                        activeChildren = data.activeChildren,
                        locationsById = data.locationsById,
                        templatesById = data.templatesById,
                        warmupsById = data.warmupsById,
                        cooldownsById = data.cooldownsById,
                    )
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_today_plan_banner"),
                shape = RoundedCornerShape(16.dp),
                color = CoachAmberSoft,
                border = BorderStroke(1.5.dp, Color(0xFFE5B43B)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = detailLine,
                        style = MaterialTheme.typography.titleMedium,
                        color = CoachText,
                        fontWeight = FontWeight.Bold,
                    )
                    BigPrimaryButton(
                        text = "Start session",
                        onClick = startAction,
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("home_start_session_button"),
                    )
                }
            }
        }

        StoryIllustration(
            resId = R.drawable.img_hero_runners_1798467625618,
            contentDescription = "Young athletes running happily on a sunny trail",
            aspectRatio = 16f / 7.8f,
            cornerRadius = 22.dp,
            alignment = BiasAlignment(0f, -0.35f),
            borderColor = CoachOutline.copy(alpha = 0.5f),
        )

        // Five large illustrated tiles (2 + 2 + 1 full-width)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            HomeTile(
                iconRes = R.drawable.ic_athletes,
                label = "Athletes",
                helper = "${data.activeChildren.size} active",
                badgeColor = CoachTealSoft,
                iconTint = CoachTeal,
                onClick = onOpenAthletes,
                tag = "tile_athletes",
                modifier = Modifier.weight(1f),
            )
            HomeTile(
                iconRes = R.drawable.ic_log_session,
                label = "Log a session",
                helper = "Under 1 min",
                badgeColor = CoachAmberSoft,
                iconTint = Color(0xFFB37400),
                onClick = onOpenLogSession,
                tag = "tile_log_session",
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            HomeTile(
                iconRes = R.drawable.ic_plans,
                label = "Plans",
                helper = "${data.plans.size} saved",
                badgeColor = CoachAmberSoft,
                iconTint = Color(0xFFB37400),
                onClick = onOpenPlans,
                tag = "tile_plans",
                modifier = Modifier.weight(1f),
            )
            HomeTile(
                iconRes = R.drawable.ic_messages,
                label = "Messages",
                helper = "WhatsApp & email",
                badgeColor = CoachTealSoft,
                iconTint = CoachTeal,
                onClick = onOpenMessages,
                tag = "tile_messages",
                modifier = Modifier.weight(1f),
            )
        }

        val dueCount = data.parentBalances.count { it.balanceKes > 0L }
        HomeWideTile(
            iconRes = R.drawable.ic_payments,
            label = "Payments",
            helper = if (dueCount > 0) "$dueCount parent${if (dueCount == 1) "" else "s"} due" else "All up to date",
            badgeColor = if (dueCount > 0) CoachAmberSoft else CoachTealSoft,
            iconTint = if (dueCount > 0) Color(0xFFB37400) else CoachTeal,
            onClick = onOpenPayments,
            tag = "tile_payments",
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .height(52.dp)
                    .testTag("home_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = CoachTextMuted,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.bodyLarge,
                    color = CoachTextMuted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun HomeTile(
    @DrawableRes iconRes: Int,
    label: String,
    helper: String,
    badgeColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(158.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(22.dp),
        color = CoachSurface,
        border = BorderStroke(1.2.dp, CoachOutline.copy(alpha = 0.7f)),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            TintedLineIconBadge(
                resId = iconRes,
                contentDescription = label,
                containerSize = 64.dp,
                iconSize = 40.dp,
                containerColor = badgeColor,
                iconTint = iconTint,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = CoachText,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = helper,
                style = MaterialTheme.typography.bodyMedium,
                color = CoachTextMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HomeWideTile(
    @DrawableRes iconRes: Int,
    label: String,
    helper: String,
    badgeColor: Color,
    iconTint: Color,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(22.dp),
        color = CoachSurface,
        border = BorderStroke(1.2.dp, CoachOutline.copy(alpha = 0.7f)),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TintedLineIconBadge(
                resId = iconRes,
                contentDescription = label,
                containerSize = 64.dp,
                iconSize = 40.dp,
                containerColor = badgeColor,
                iconTint = iconTint,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = label, style = MaterialTheme.typography.titleLarge, color = CoachText)
                Text(text = helper, style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
            }
        }
    }
}

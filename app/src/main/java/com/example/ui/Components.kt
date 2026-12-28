package com.example.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SessionTemplate
import com.example.domain.CoachFormat
import com.example.domain.PaymentStatus
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachAmber
import com.example.ui.theme.CoachAmberSoft
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachOutline
import com.example.ui.theme.CoachPaidGreen
import com.example.ui.theme.CoachSurface
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachText
import com.example.ui.theme.CoachTextMuted
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = CoachText,
            )
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("top_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go back",
                        tint = CoachText,
                    )
                }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = CoachBackground,
            titleContentColor = CoachText,
        ),
    )
}

@Composable
fun LineIcon(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color = Color.Unspecified,
) {
    Icon(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}

@Composable
fun TintedLineIconBadge(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    containerSize: Dp = 64.dp,
    iconSize: Dp = 40.dp,
    containerColor: Color = CoachTealSoft,
    iconTint: Color = CoachTeal,
    cornerRadius: Dp = 18.dp,
) {
    Surface(
        modifier = modifier.size(containerSize),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            LineIcon(
                resId = resId,
                contentDescription = contentDescription,
                size = iconSize,
                tint = iconTint,
            )
        }
    }
}

@Composable
fun StoryIllustration(
    @DrawableRes resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 4f / 3f,
    cornerRadius: Dp = 20.dp,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    containerColor: Color = CoachBackground,
    borderColor: Color? = CoachOutline.copy(alpha = 0.45f),
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(id = resId)
    } else {
        null
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = if (borderColor != null) BorderStroke(1.dp, borderColor) else null,
        shadowElevation = 2.dp,
    ) {
        AsyncImage(
            model = resId,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = contentScale,
            alignment = alignment,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun StoryThumbnail(
    @DrawableRes resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    width: Dp = 88.dp,
    height: Dp = 66.dp,
    cornerRadius: Dp = 14.dp,
    containerColor: Color = CoachBackground,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(id = resId)
    } else {
        null
    }
    Surface(
        modifier = modifier.size(width = width, height = height),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, CoachOutline.copy(alpha = 0.4f)),
    ) {
        AsyncImage(
            model = resId,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@DrawableRes
fun sessionTypeIconRes(type: String): Int = when (type) {
    SessionTemplate.TYPE_SPRINTS -> R.drawable.ic_sprints
    SessionTemplate.TYPE_SHORT_DISTANCE -> R.drawable.ic_short_distance
    SessionTemplate.TYPE_LONG_DISTANCE -> R.drawable.ic_long_distance
    SessionTemplate.TYPE_BIKE -> R.drawable.ic_bike
    else -> R.drawable.ic_log_session
}

@DrawableRes
fun sessionTypeIllustrationRes(type: String): Int = when (type) {
    SessionTemplate.TYPE_BIKE -> R.drawable.img_child_cycling_1798467626916
    else -> R.drawable.img_child_running_1798467626384
}

@Composable
fun BigPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = CoachTeal,
    contentColor: Color = Color.White,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BigOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color = CoachTeal,
    textColor: Color = CoachTeal,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.8.dp, if (enabled) borderColor else CoachOutline),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = if (enabled) textColor else CoachTextMuted)
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    containerColor: Color = CoachSurface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(if (borderColor != null) 2.dp else 1.dp, borderColor ?: CoachOutline.copy(alpha = 0.55f)),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun MedicalCrossBadge(
    onClick: (() -> Unit)? = null,
    label: String? = null,
) {
    val baseModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    } else {
        Modifier
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = baseModifier,
    ) {
        LineIcon(
            resId = R.drawable.ic_medical,
            contentDescription = "Has medical notes",
            size = 24.dp,
            tint = CoachAlertRed,
        )
        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = CoachAlertRed)
        }
    }
}

@Composable
fun PaymentDot(
    status: PaymentStatus,
    showLabel: Boolean = false,
) {
    val dotColor = when (status) {
        PaymentStatus.PAID -> CoachPaidGreen
        PaymentStatus.PART_PAID -> CoachAmber
        PaymentStatus.DUE -> CoachAlertRed
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        if (showLabel) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium,
                color = dotColor,
            )
        }
    }
}

@Composable
fun EmptyStateShoe(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.size(92.dp),
            shape = CircleShape,
            color = CoachTealSoft,
        ) {
            Box(contentAlignment = Alignment.Center) {
                LineIcon(
                    resId = R.drawable.ic_empty_shoe,
                    contentDescription = "Running shoe",
                    size = 56.dp,
                    tint = CoachTeal,
                )
            }
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = CoachTextMuted,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            BigPrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun IllustratedEmptyState(
    @DrawableRes imageRes: Int,
    imageDescription: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        StoryIllustration(
            resId = imageRes,
            contentDescription = imageDescription,
            aspectRatio = 4f / 3f,
            cornerRadius = 22.dp,
            modifier = Modifier.width(260.dp),
            containerColor = CoachAmberSoft.copy(alpha = 0.25f),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = CoachTextMuted,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            BigPrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    dateIso: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = { open = true },
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, CoachOutline),
    ) {
        Icon(
            imageVector = Icons.Filled.CalendarMonth,
            contentDescription = "Pick date",
            tint = CoachTeal,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "$label: ${CoachFormat.formatDateIso(dateIso)}",
            style = MaterialTheme.typography.bodyLarge,
            color = CoachText,
            modifier = Modifier.weight(1f),
        )
    }

    if (open) {
        val initialMillis = try {
            LocalDate.parse(dateIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } catch (_: Exception) {
            CoachFormat.todayNairobi().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onDateSelected(picked.format(DateTimeFormatter.ISO_LOCAL_DATE))
                        }
                        open = false
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Use date", style = MaterialTheme.typography.labelLarge, color = CoachTeal)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { open = false },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge, color = CoachTextMuted)
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

data class TimedPoint(val dateIso: String, val timeMs: Long, val display: String)

@Composable
fun TimesLineChart(
    points: List<TimedPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val sorted = remember(points) { points.sortedBy { it.dateIso } }
    val minMs = sorted.minOf { it.timeMs }
    val maxMs = sorted.maxOf { it.timeMs }
    val span = (maxMs - minMs).coerceAtLeast(1L)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .padding(horizontal = 12.dp, vertical = 14.dp),
        ) {
            val w = size.width
            val h = size.height
            val stepX = if (sorted.size == 1) 0f else w / (sorted.size - 1)

            // Baseline grid
            drawLine(color = CoachOutline, start = Offset(0f, h), end = Offset(w, h), strokeWidth = 2f)
            drawLine(color = CoachOutline.copy(alpha = 0.5f), start = Offset(0f, h / 2f), end = Offset(w, h / 2f), strokeWidth = 1.5f)

            val coords = sorted.mapIndexed { idx, p ->
                val x = if (sorted.size == 1) w / 2f else idx * stepX
                // Faster (lower timeMs) plots higher!
                val norm = (p.timeMs - minMs).toFloat() / span.toFloat()
                val y = norm * (h - 20f) + 10f
                Offset(x, y)
            }

            if (coords.size > 1) {
                val path = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    coords.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path, color = CoachTeal, style = Stroke(width = 6f, cap = StrokeCap.Round))
            }

            coords.forEachIndexed { idx, pt ->
                val isPb = sorted[idx].timeMs == minMs
                drawCircle(
                    color = if (isPb) CoachAmber else CoachTeal,
                    radius = if (isPb) 12f else 8f,
                    center = pt,
                )
                drawCircle(
                    color = Color.White,
                    radius = if (isPb) 5f else 3f,
                    center = pt,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            sorted.forEach { p ->
                val isPb = p.timeMs == minMs
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isPb) "${p.display} PB" else p.display,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPb) CoachTeal else CoachTextMuted,
                        fontWeight = if (isPb) FontWeight.Bold else FontWeight.Normal,
                    )
                    Text(
                        text = CoachFormat.formatDateIso(p.dateIso),
                        style = MaterialTheme.typography.labelMedium,
                        color = CoachTextMuted,
                    )
                }
            }
        }
    }
}

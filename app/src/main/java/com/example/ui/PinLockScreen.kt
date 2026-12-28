package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachOutline
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachText
import com.example.ui.theme.CoachTextMuted

@Composable
fun PinLockScreen(
    title: String = "Enter your 4-digit PIN",
    subtitle: String = "Keeps children's details private.",
    errorText: String? = null,
    onCancel: (() -> Unit)? = null,
    onPinComplete: (String) -> Unit,
) {
    var digits by remember { mutableStateOf("") }

    fun pushDigit(d: String) {
        if (digits.length < 4) {
            val next = digits + d
            digits = next
            if (next.length == 4) {
                onPinComplete(next)
                digits = ""
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachBackground)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted, textAlign = TextAlign.Center)

            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(4) { idx ->
                    val filled = idx < digits.length
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (filled) CoachTeal else Color.Transparent)
                            .border(2.5.dp, if (filled) CoachTeal else CoachOutline, CircleShape),
                    )
                }
            }

            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoachAlertRed,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Spacer(modifier = Modifier.height(22.dp))
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "DEL"),
            )
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        row.forEach { key ->
                            when (key) {
                                "" -> Spacer(modifier = Modifier.size(72.dp))
                                "DEL" -> Surface(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .clickable { if (digits.isNotEmpty()) digits = digits.dropLast(1) }
                                        .testTag("pin_backspace"),
                                    color = Color.Transparent,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = "Delete digit",
                                            tint = CoachText,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                else -> Surface(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .clickable { pushDigit(key) }
                                        .testTag("pin_key_$key"),
                                    shape = CircleShape,
                                    color = Color.White,
                                    shadowElevation = 1.dp,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CoachText,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (onCancel != null) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("pin_cancel_button"),
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge, color = CoachTeal)
                }
            }
        }
    }
}

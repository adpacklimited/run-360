package com.example.domain

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.Period
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object CoachFormat {
    val NAIROBI_ZONE: ZoneId = ZoneId.of("Africa/Nairobi")

    private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val isoDateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    private val time24Formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val time12Formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val timestampFormatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.ENGLISH)
    private val numberFormat = NumberFormat.getIntegerInstance(Locale.ENGLISH)

    fun todayNairobi(): LocalDate = LocalDate.now(NAIROBI_ZONE)

    fun todayIso(): String = todayNairobi().format(isoDateFormatter)

    fun nowTimeText(): String = LocalTime.now(NAIROBI_ZONE).format(time24Formatter)

    fun nowIsoTimestamp(): String = ZonedDateTime.now(NAIROBI_ZONE).toOffsetDateTime().toString()

    fun currentMonthPrefix(): String = todayIso().take(7) // yyyy-MM

    fun greeting(): String {
        val hour = LocalTime.now(NAIROBI_ZONE).hour
        return when {
            hour < 12 -> "Good morning, Coach"
            hour < 17 -> "Good afternoon, Coach"
            else -> "Good evening, Coach"
        }
    }

    fun formatKes(amountKes: Long): String {
        val prefix = if (amountKes < 0) "-KES " else "KES "
        return prefix + numberFormat.format(kotlin.math.abs(amountKes))
    }

    fun formatNumber(value: Long): String = numberFormat.format(value)

    fun formatDateIso(dateIso: String): String {
        if (dateIso.isBlank()) return ""
        return try {
            LocalDate.parse(dateIso, isoDateFormatter).format(shortDateFormatter)
        } catch (_: Exception) {
            dateIso
        }
    }

    fun formatMonthLabel(monthPrefix: String): String {
        return try {
            LocalDate.parse("$monthPrefix-01", isoDateFormatter).format(monthYearFormatter)
        } catch (_: Exception) {
            monthPrefix
        }
    }

    fun formatTime12(timeText: String): String {
        if (timeText.isBlank()) return ""
        return try {
            val t = LocalTime.parse(timeText.take(5), time24Formatter)
            val raw = t.format(time12Formatter).lowercase(Locale.ENGLISH)
            raw.replace(":00 ", " ")
        } catch (_: Exception) {
            timeText
        }
    }

    fun formatAcceptedAt(iso: String): String {
        if (iso.isBlank()) return ""
        return try {
            val zdt = Instant.parse(iso).atZone(NAIROBI_ZONE)
            zdt.format(timestampFormatter)
        } catch (_: Exception) {
            try {
                java.time.OffsetDateTime.parse(iso).atZoneSameInstant(NAIROBI_ZONE).format(timestampFormatter)
            } catch (_: Exception) {
                iso
            }
        }
    }

    fun calculateAge(dobIso: String, fallbackAge: Long): Long {
        if (dobIso.isNotBlank()) {
            try {
                val dob = LocalDate.parse(dobIso, isoDateFormatter)
                val years = Period.between(dob, todayNairobi()).years
                if (years in 0..30) return years.toLong()
            } catch (_: Exception) {
                // Fall back to manual age
            }
        }
        return fallbackAge
    }

    fun normalizeKenyanPhone(input: String): String {
        val cleaned = input.filter { it.isDigit() || it == '+' }.trim()
        if (cleaned.isBlank()) return ""
        return when {
            cleaned.startsWith("+254") -> cleaned
            cleaned.startsWith("254") && cleaned.length >= 12 -> "+$cleaned"
            cleaned.startsWith("0") && cleaned.length >= 9 -> "+254${cleaned.drop(1)}"
            cleaned.length == 9 && (cleaned.startsWith("7") || cleaned.startsWith("1")) -> "+254$cleaned"
            else -> cleaned
        }
    }

    fun phoneForWaMe(phone: String): String = normalizeKenyanPhone(phone).filter { it.isDigit() }

    /**
     * Parses `mm:ss`, `mm:ss.hh`, `ss.hh`, or `ss` into milliseconds. Returns 0 if invalid.
     */
    fun parseTimeToMs(raw: String): Long {
        val text = raw.trim().replace(',', '.')
        if (text.isBlank()) return 0L
        return try {
            if (text.contains(':')) {
                val parts = text.split(':')
                if (parts.size != 2) return 0L
                val minutes = parts[0].toLong()
                val secondsDouble = parts[1].toDouble()
                ((minutes * 60.0 + secondsDouble) * 1000.0).toLong()
            } else {
                (text.toDouble() * 1000.0).toLong()
            }
        } catch (_: Exception) {
            0L
        }
    }

    data class SmartTimeResult(
        val ms: Long,
        val display: String,
        val unit: String, // "min_sec" or "sec"
        val isAmbiguous: Boolean = false,
        val asMinSecDisplay: String = "",
        val asMinSecMs: Long = 0L,
        val asSecDisplay: String = "",
        val asSecMs: Long = 0L,
    )

    /**
     * Parses coach-friendly entries:
     * - `2:50` -> 2 min 50 s (`2:50`)
     * - `2.50` on loops/long/km -> 2 min 50 s (`2:50`)
     * - `9.8` on sprints -> 9.8 s (`9.8 s`)
     * - Ambiguous `m.ss` (e.g. `1.45` with no clear preference) flags `isAmbiguous = true`
     *   so the UI can offer a 2-tap choice between min:sec and seconds.
     */
    fun parseSmartTime(
        raw: String,
        preferMinSec: Boolean,
        preferSeconds: Boolean,
        forcedUnit: String = "",
    ): SmartTimeResult {
        val text = raw.trim().replace(',', '.')
        if (text.isBlank()) return SmartTimeResult(0L, "", "")
        return try {
            if (text.contains(':')) {
                val parts = text.split(':')
                if (parts.size != 2) return SmartTimeResult(0L, text, "")
                val mins = parts[0].trim().toLong()
                val secs = parts[1].trim().toDouble()
                val ms = ((mins * 60.0 + secs) * 1000.0).toLong()
                val wholeSecs = secs.toLong()
                val disp = if (kotlin.math.abs(secs - wholeSecs) < 0.001) {
                    String.format(Locale.ENGLISH, "%d:%02d", mins, wholeSecs)
                } else {
                    String.format(Locale.ENGLISH, "%d:%05.2f", mins, secs)
                }
                return SmartTimeResult(ms, disp, "min_sec")
            }

            if (text.contains('.')) {
                val parts = text.split('.')
                val whole = parts[0].toLongOrNull() ?: return SmartTimeResult(0L, text, "")
                val fracStr = parts.getOrNull(1).orEmpty()
                val secCandidate = text.toDoubleOrNull() ?: return SmartTimeResult(0L, text, "")
                val secMs = (secCandidate * 1000.0).toLong()
                val secDisp = if (fracStr.length <= 1) {
                    String.format(Locale.ENGLISH, "%.1f s", secCandidate)
                } else {
                    String.format(Locale.ENGLISH, "%.2f s", secCandidate)
                }

                val twoDigitSecs = fracStr.toIntOrNull()
                val canBeMinSec = fracStr.length == 2 && twoDigitSecs != null && twoDigitSecs in 0..59 && whole >= 0L
                val minSecMs = if (canBeMinSec) ((whole * 60L + twoDigitSecs!!) * 1000L) else 0L
                val minSecDisp = if (canBeMinSec) String.format(Locale.ENGLISH, "%d:%02d", whole, twoDigitSecs!!) else ""

                if (forcedUnit == "min_sec" && canBeMinSec) {
                    return SmartTimeResult(minSecMs, minSecDisp, "min_sec", false, minSecDisp, minSecMs, secDisp, secMs)
                }
                if (forcedUnit == "sec") {
                    return SmartTimeResult(secMs, secDisp, "sec", false, minSecDisp, minSecMs, secDisp, secMs)
                }
                if (preferMinSec && canBeMinSec) {
                    return SmartTimeResult(minSecMs, minSecDisp, "min_sec", false, minSecDisp, minSecMs, secDisp, secMs)
                }
                if (preferSeconds) {
                    return SmartTimeResult(secMs, secDisp, "sec", false, minSecDisp, minSecMs, secDisp, secMs)
                }
                if (canBeMinSec && whole in 1..20) {
                    // Unclear unit (e.g. 2.45 on a custom block) — let coach choose!
                    return SmartTimeResult(minSecMs, minSecDisp, "min_sec", true, minSecDisp, minSecMs, secDisp, secMs)
                }
                return SmartTimeResult(secMs, secDisp, "sec", false, minSecDisp, minSecMs, secDisp, secMs)
            }

            // Whole number only
            val num = text.toDoubleOrNull() ?: return SmartTimeResult(0L, text, "")
            val ms = (num * 1000.0).toLong()
            SmartTimeResult(ms, "${num.toLong()} s", "sec")
        } catch (_: Exception) {
            SmartTimeResult(0L, text, "")
        }
    }

    fun formatMsShort(ms: Long): String {
        if (ms <= 0L) return ""
        val totalSeconds = ms / 1000.0
        return if (totalSeconds >= 60.0) {
            val mins = (totalSeconds / 60).toLong()
            val secs = totalSeconds - (mins * 60)
            String.format(Locale.ENGLISH, "%d:%05.2f", mins, secs).removeSuffix(".00")
        } else {
            String.format(Locale.ENGLISH, "%.2f s", totalSeconds)
        }
    }

    fun shiftDaysIso(baseIso: String, days: Long): String {
        return try {
            LocalDate.parse(baseIso, isoDateFormatter).plusDays(days).format(isoDateFormatter)
        } catch (_: Exception) {
            baseIso
        }
    }

    fun monthStartIso(monthPrefix: String): String = "$monthPrefix-01"

    fun monthEndIso(monthPrefix: String): String {
        return try {
            val start = LocalDate.parse("$monthPrefix-01", isoDateFormatter)
            start.withDayOfMonth(start.lengthOfMonth()).format(isoDateFormatter)
        } catch (_: Exception) {
            "$monthPrefix-31"
        }
    }
}

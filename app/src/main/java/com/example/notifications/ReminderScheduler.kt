package com.example.notifications

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.model.AssistantTask
import com.example.model.TaskPriority
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val TAG_REMINDER = "lumina_reminder"
    private const val MIN_DELAY_MS = 5_000L
    private const val MAX_DELAY_MS = 30L * 24L * 60L * 60L * 1000L

    private val RELATIVE_REGEX = Regex(
        """\bin\s+(\d+)\s*(s|sec|secs|second|seconds|m|min|mins|minute|minutes|h|hr|hrs|hour|hours|d|day|days)\b""",
        RegexOption.IGNORE_CASE
    )
    private val TIME_12H_REGEX = Regex(
        """\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b""",
        RegexOption.IGNORE_CASE
    )
    private val TIME_24H_REGEX = Regex(
        """\b([01]?\d|2[0-3]):([0-5]\d)\b"""
    )
    private val ISO_DATE_REGEX = Regex(
        """\b(\d{4})-(\d{2})-(\d{2})\b"""
    )

    fun uniqueWorkName(taskId: String): String = "reminder_$taskId"

    fun computeDelayMillis(
        dueLabel: String,
        explicitDelayMinutes: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (explicitDelayMinutes != null && explicitDelayMinutes > 0L) {
            return (explicitDelayMinutes * 60_000L).coerceIn(MIN_DELAY_MS, MAX_DELAY_MS)
        }
        val trimmed = dueLabel.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.US)

        // 1. Relative durations ("in 15 minutes", "in 2 hours", "in 1 day")
        RELATIVE_REGEX.find(lower)?.let { match ->
            val value = match.groupValues[1].toLongOrNull() ?: return@let
            val unit = match.groupValues[2]
            val millis = when {
                unit.startsWith("s") -> value * 1_000L
                unit.startsWith("m") -> value * 60_000L
                unit.startsWith("h") -> value * 3_600_000L
                unit.startsWith("d") -> value * 86_400_000L
                else -> 0L
            }
            if (millis > 0L) return millis.coerceIn(MIN_DELAY_MS, MAX_DELAY_MS)
        }

        // Extract optional clock time if present
        val parsedTime = parseClockTime(lower)

        // 2. Explicit ISO date (e.g. 2026-12-30 or 2026-12-30 14:00)
        ISO_DATE_REGEX.find(lower)?.let { match ->
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = runCatching { sdf.parse(match.value) }.getOrNull()
            if (date != null) {
                val cal = Calendar.getInstance().apply {
                    time = date
                    set(Calendar.HOUR_OF_DAY, parsedTime?.first ?: 9)
                    set(Calendar.MINUTE, parsedTime?.second ?: 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val diff = cal.timeInMillis - nowMillis
                if (diff > 0L) return diff.coerceIn(MIN_DELAY_MS, MAX_DELAY_MS)
            }
        }

        val target = Calendar.getInstance().apply { timeInMillis = nowMillis }

        // 3. Relative day keywords ("tomorrow", "today", weekday name)
        val weekday = parseWeekday(lower)
        when {
            lower.contains("tomorrow") -> {
                target.add(Calendar.DAY_OF_YEAR, 1)
                target.set(Calendar.HOUR_OF_DAY, parsedTime?.first ?: 9)
                target.set(Calendar.MINUTE, parsedTime?.second ?: 0)
                target.set(Calendar.SECOND, 0)
                target.set(Calendar.MILLISECOND, 0)
                val diff = target.timeInMillis - nowMillis
                return if (diff > 0L) diff.coerceIn(MIN_DELAY_MS, MAX_DELAY_MS) else null
            }

            weekday != null -> {
                val currentDow = target.get(Calendar.DAY_OF_WEEK)
                var daysAhead = (weekday - currentDow + 7) % 7
                target.add(Calendar.DAY_OF_YEAR, daysAhead)
                target.set(Calendar.HOUR_OF_DAY, parsedTime?.first ?: 9)
                target.set(Calendar.MINUTE, parsedTime?.second ?: 0)
                target.set(Calendar.SECOND, 0)
                target.set(Calendar.MILLISECOND, 0)
                if (target.timeInMillis <= nowMillis) {
                    target.add(Calendar.DAY_OF_YEAR, 7)
                }
                val diff = target.timeInMillis - nowMillis
                return if (diff > 0L) diff.coerceIn(MIN_DELAY_MS, MAX_DELAY_MS) else null
            }

            lower.contains("today") || parsedTime != null -> {
                val hour = parsedTime?.first ?: 18
                val minute = parsedTime?.second ?: 0
                target.set(Calendar.HOUR_OF_DAY, hour)
                target.set(Calendar.MINUTE, minute)
                target.set(Calendar.SECOND, 0)
                target.set(Calendar.MILLISECOND, 0)
                if (target.timeInMillis <= nowMillis && !lower.contains("today")) {
                    target.add(Calendar.DAY_OF_YEAR, 1)
                }
                val diff = target.timeInMillis - nowMillis
                return if (diff > 0L) diff.coerceIn(MIN_DELAY_MS, MAX_DELAY_MS) else null
            }

            else -> return null
        }
    }

    fun scheduleReminder(
        context: Context,
        taskId: String,
        title: String,
        notes: String,
        priority: TaskPriority,
        dueLabel: String,
        explicitDelayMinutes: Long? = null
    ): Long? {
        val delayMs = computeDelayMillis(dueLabel, explicitDelayMinutes) ?: return null
        ReminderNotificationHelper.ensureChannel(context)

        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .addTag(TAG_REMINDER)
            .setInputData(
                workDataOf(
                    ReminderWorker.KEY_TASK_ID to taskId,
                    ReminderWorker.KEY_TITLE to title,
                    ReminderWorker.KEY_NOTES to notes,
                    ReminderWorker.KEY_PRIORITY to priority.label
                )
            )
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            uniqueWorkName(taskId),
            ExistingWorkPolicy.REPLACE,
            request
        )
        return delayMs
    }

    fun scheduleReminder(context: Context, task: AssistantTask): Boolean =
        scheduleReminder(
            context = context,
            taskId = task.id,
            title = task.title,
            notes = task.notes,
            priority = task.priority,
            dueLabel = task.dueLabel
        ) != null

    fun cancelReminder(context: Context, taskId: String) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(uniqueWorkName(taskId))
        }
    }

    private fun parseClockTime(lower: String): Pair<Int, Int>? {
        TIME_12H_REGEX.find(lower)?.let { match ->
            val rawHour = match.groupValues[1].toIntOrNull() ?: return@let
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            val amPm = match.groupValues[3]
            if (rawHour in 1..12 && minute in 0..59) {
                val hour24 = when {
                    amPm == "am" && rawHour == 12 -> 0
                    amPm == "pm" && rawHour != 12 -> rawHour + 12
                    else -> rawHour
                }
                return hour24 to minute
            }
        }
        TIME_24H_REGEX.find(lower)?.let { match ->
            val hour = match.groupValues[1].toIntOrNull() ?: return@let
            val minute = match.groupValues[2].toIntOrNull() ?: return@let
            if (hour in 0..23 && minute in 0..59) {
                return hour to minute
            }
        }
        return null
    }

    private fun parseWeekday(lower: String): Int? = when {
        lower.contains("sunday") || Regex("""\bsun\b""").containsMatchIn(lower) -> Calendar.SUNDAY
        lower.contains("monday") || Regex("""\bmon\b""").containsMatchIn(lower) -> Calendar.MONDAY
        lower.contains("tuesday") || Regex("""\btue(s)?\b""").containsMatchIn(lower) -> Calendar.TUESDAY
        lower.contains("wednesday") || Regex("""\bwed\b""").containsMatchIn(lower) -> Calendar.WEDNESDAY
        lower.contains("thursday") || Regex("""\bthu(rs)?\b""").containsMatchIn(lower) -> Calendar.THURSDAY
        lower.contains("friday") || Regex("""\bfri\b""").containsMatchIn(lower) -> Calendar.FRIDAY
        lower.contains("saturday") || Regex("""\bsat\b""").containsMatchIn(lower) -> Calendar.SATURDAY
        else -> null
    }
}

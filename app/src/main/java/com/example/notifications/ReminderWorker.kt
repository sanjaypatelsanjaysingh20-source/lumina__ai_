package com.example.notifications

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class ReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    override fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID).orEmpty().ifBlank { id.toString() }
        val title = inputData.getString(KEY_TITLE).orEmpty().trim()
        if (title.isEmpty()) {
            return Result.failure()
        }
        val notes = inputData.getString(KEY_NOTES).orEmpty()
        val priority = inputData.getString(KEY_PRIORITY).orEmpty().ifBlank { "Medium" }

        ReminderNotificationHelper.showReminderNotification(
            context = applicationContext,
            taskId = taskId,
            title = title,
            notes = notes,
            priorityLabel = priority
        )
        return Result.success()
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
        const val KEY_TITLE = "task_title"
        const val KEY_NOTES = "task_notes"
        const val KEY_PRIORITY = "task_priority"
    }
}

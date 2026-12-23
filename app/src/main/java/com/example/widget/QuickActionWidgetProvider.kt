package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * Lightweight Home Screen Widget providing 1-tap shortcuts to Summarize or open AI Chat.
 */
class QuickActionWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        const val EXTRA_LAUNCH_ACTION = "extra_launch_action"
        const val LAUNCH_AI_CHAT = "open_ai_chat"
        const val LAUNCH_SUMMARIZE = "open_summarize"

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_actions)

            val summarizeIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_LAUNCH_ACTION, LAUNCH_SUMMARIZE)
            }
            val summarizePending = PendingIntent.getActivity(
                context,
                101,
                summarizeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val chatIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_LAUNCH_ACTION, LAUNCH_AI_CHAT)
            }
            val chatPending = PendingIntent.getActivity(
                context,
                102,
                chatIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.widget_btn_summarize, summarizePending)
            views.setOnClickPendingIntent(R.id.widget_btn_ai_chat, chatPending)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.R
import com.example.data.local.StudyStatsStore

/**
 * Interactive Home Screen Widget displaying a saved flashcard.
 * Users can Flip between Question & Answer or cycle to Next directly without opening the app.
 */
class DailyFlashcardWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
        when (intent.action) {
            ACTION_FLIP_CARD -> {
                val flipped = !prefs.getBoolean(KEY_IS_FLIPPED, false)
                prefs.edit().putBoolean(KEY_IS_FLIPPED, flipped).apply()
                refreshAll(context)
            }
            ACTION_NEXT_CARD -> {
                val cards = StudyStatsStore(context).loadCardsForWidget()
                val nextIdx = if (cards.isEmpty()) 0 else (prefs.getInt(KEY_CARD_INDEX, 0) + 1) % cards.size
                prefs.edit()
                    .putInt(KEY_CARD_INDEX, nextIdx)
                    .putBoolean(KEY_IS_FLIPPED, false)
                    .apply()
                refreshAll(context)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
    }

    companion object {
        const val ACTION_FLIP_CARD = "com.example.widget.ACTION_FLIP_CARD"
        const val ACTION_NEXT_CARD = "com.example.widget.ACTION_NEXT_CARD"
        private const val WIDGET_PREFS = "daily_flashcard_widget_prefs"
        private const val KEY_CARD_INDEX = "card_index"
        private const val KEY_IS_FLIPPED = "is_flipped"

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DailyFlashcardWidgetProvider::class.java))
            ids.forEach { id -> updateWidget(context, manager, id) }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_daily_flashcard)
            val cards = StudyStatsStore(context).loadCardsForWidget()
            val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
            val flipped = prefs.getBoolean(KEY_IS_FLIPPED, false)

            if (cards.isEmpty()) {
                views.setTextViewText(R.id.flashcard_widget_badge, context.getString(R.string.widget_flashcard_title))
                views.setTextViewText(R.id.flashcard_widget_body, context.getString(R.string.widget_flashcard_empty))
            } else {
                val idx = prefs.getInt(KEY_CARD_INDEX, 0).mod(cards.size)
                val card = cards[idx]
                val badge = if (flipped) {
                    context.getString(R.string.widget_flashcard_answer)
                } else {
                    context.getString(R.string.widget_flashcard_question)
                }
                views.setTextViewText(R.id.flashcard_widget_badge, "$badge  •  ${idx + 1}/${cards.size}")
                views.setTextViewText(R.id.flashcard_widget_body, if (flipped) card.back else card.front)
            }

            val flipIntent = Intent(context, DailyFlashcardWidgetProvider::class.java).apply {
                action = ACTION_FLIP_CARD
            }
            val flipPending = PendingIntent.getBroadcast(
                context,
                201,
                flipIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val nextIntent = Intent(context, DailyFlashcardWidgetProvider::class.java).apply {
                action = ACTION_NEXT_CARD
            }
            val nextPending = PendingIntent.getBroadcast(
                context,
                202,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.flashcard_widget_btn_flip, flipPending)
            views.setOnClickPendingIntent(R.id.flashcard_widget_body, flipPending)
            views.setOnClickPendingIntent(R.id.flashcard_widget_btn_next, nextPending)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.FlashcardItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class PersistedStudyStats(
    val totalQuizzesTaken: Int = 0,
    val totalQuizScorePercentSum: Int = 0,
    val totalFlashcardsReviewed: Int = 0,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val lastStudyEpochDay: Long = -1L
)

class StudyStatsStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): PersistedStudyStats {
        val today = currentEpochDay()
        val lastDay = prefs.getLong(KEY_LAST_DAY, -1L)
        val rawStreak = prefs.getInt(KEY_CURRENT_STREAK, 0)
        val effectiveStreak = if (lastDay >= 0L && (today - lastDay) > 1L) 0 else rawStreak
        return PersistedStudyStats(
            totalQuizzesTaken = prefs.getInt(KEY_QUIZ_COUNT, 0),
            totalQuizScorePercentSum = prefs.getInt(KEY_QUIZ_SUM, 0),
            totalFlashcardsReviewed = prefs.getInt(KEY_CARDS_REVIEWED, 0),
            currentStreakDays = effectiveStreak,
            longestStreakDays = prefs.getInt(KEY_LONGEST_STREAK, 0),
            lastStudyEpochDay = lastDay
        )
    }

    fun recordStudyActivity() {
        val today = currentEpochDay()
        val lastDay = prefs.getLong(KEY_LAST_DAY, -1L)
        val current = prefs.getInt(KEY_CURRENT_STREAK, 0)
        val nextStreak = when {
            lastDay == today -> current.coerceAtLeast(1)
            lastDay == today - 1L -> current + 1
            else -> 1
        }
        val longest = maxOf(prefs.getInt(KEY_LONGEST_STREAK, 0), nextStreak)
        prefs.edit()
            .putLong(KEY_LAST_DAY, today)
            .putInt(KEY_CURRENT_STREAK, nextStreak)
            .putInt(KEY_LONGEST_STREAK, longest)
            .apply()
    }

    fun recordQuizResult(correct: Int, total: Int) {
        if (total <= 0) return
        val percent = ((correct * 100f) / total).toInt().coerceIn(0, 100)
        prefs.edit()
            .putInt(KEY_QUIZ_COUNT, prefs.getInt(KEY_QUIZ_COUNT, 0) + 1)
            .putInt(KEY_QUIZ_SUM, prefs.getInt(KEY_QUIZ_SUM, 0) + percent)
            .apply()
        recordStudyActivity()
    }

    fun recordFlashcardReview() {
        prefs.edit()
            .putInt(KEY_CARDS_REVIEWED, prefs.getInt(KEY_CARDS_REVIEWED, 0) + 1)
            .apply()
        recordStudyActivity()
    }

    fun saveCardsForWidget(cards: List<FlashcardItem>) {
        val arr = JSONArray()
        cards.take(50).forEach { c ->
            arr.put(JSONObject().put("f", c.front).put("b", c.back))
        }
        prefs.edit().putString(KEY_WIDGET_CARDS, arr.toString()).apply()
    }

    fun loadCardsForWidget(): List<FlashcardItem> {
        val raw = prefs.getString(KEY_WIDGET_CARDS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val f = obj.optString("f", "").trim()
                    val b = obj.optString("b", "").trim()
                    if (f.isNotEmpty() && b.isNotEmpty()) add(FlashcardItem(f, b))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun currentEpochDay(): Long {
        val now = System.currentTimeMillis()
        val offsetMs = java.util.TimeZone.getDefault().getOffset(now)
        return TimeUnit.MILLISECONDS.toDays(now + offsetMs)
    }

    companion object {
        const val PREFS_NAME = "mulakhis_study_stats"
        private const val KEY_QUIZ_COUNT = "quiz_count"
        private const val KEY_QUIZ_SUM = "quiz_percent_sum"
        private const val KEY_CARDS_REVIEWED = "cards_reviewed"
        private const val KEY_CURRENT_STREAK = "current_streak"
        private const val KEY_LONGEST_STREAK = "longest_streak"
        private const val KEY_LAST_DAY = "last_study_day"
        private const val KEY_WIDGET_CARDS = "widget_flashcards_json"
    }
}

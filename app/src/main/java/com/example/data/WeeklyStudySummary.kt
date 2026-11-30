package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyFocusSummary(
    val dayIndex: Int,
    val shortLabel: String,
    val fullDateLabel: String,
    val startMillis: Long,
    val focusMinutes: Int,
    val sessionCount: Int,
    val blockedCount: Int,
    val isToday: Boolean
) {
    val focusHours: Float get() = focusMinutes / 60f
}

data class WeeklyStudySummary(
    val weekOffset: Int = 0,
    val rangeLabel: String = "",
    val weekHeading: String = "This Week",
    val days: List<DailyFocusSummary> = emptyList(),
    val totalMinutes: Int = 0,
    val totalSessions: Int = 0,
    val dailyTargetMinutes: Int = 120
) {
    val totalHours: Float get() = totalMinutes / 60f
    val averageDailyHours: Float get() = if (days.isEmpty()) 0f else totalHours / days.size
    val peakDay: DailyFocusSummary? get() = days.filter { it.focusMinutes > 0 }.maxByOrNull { it.focusMinutes }
    val dailyTargetHours: Float get() = dailyTargetMinutes.coerceAtLeast(15) / 60f
    val daysMetTarget: Int get() = days.count { it.focusMinutes >= dailyTargetMinutes.coerceAtLeast(15) }
    val canStepForward: Boolean get() = weekOffset < 0
}

/**
 * Aggregates local Room [StudySessionEntity] rows into Monday-to-Sunday weekly summaries
 * measured in focus hours for the Weekly Study Summary bar chart.
 */
object WeeklyStudyAggregator {

    fun weekRangeMillis(
        weekOffset: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        val cal = mondayStartCalendar(weekOffset = weekOffset, nowMillis = nowMillis)
        val startMillis = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 7)
        val endMillis = cal.timeInMillis
        return startMillis to endMillis
    }

    fun buildSummary(
        sessions: List<StudySessionEntity>,
        weekOffset: Int,
        dailyTargetMinutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): WeeklyStudySummary {
        val startCal = mondayStartCalendar(weekOffset = weekOffset, nowMillis = nowMillis)
        val todayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayYear = todayCal.get(Calendar.YEAR)
        val todayDayOfYear = todayCal.get(Calendar.DAY_OF_YEAR)

        val shortDayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val fullDateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        val rangeDateFmt = SimpleDateFormat("MMM d", Locale.getDefault())

        val days = mutableListOf<DailyFocusSummary>()
        val dayCursor = startCal.clone() as Calendar
        var weekTotalMinutes = 0
        var weekTotalSessions = 0

        for (index in 0 until 7) {
            val dayStart = dayCursor.timeInMillis
            val nextDayCal = (dayCursor.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            val dayEnd = nextDayCal.timeInMillis

            val daySessions = sessions.filter { it.completedAtMillis in dayStart until dayEnd }
            val focusMins = daySessions.sumOf { it.actualMinutes.coerceAtLeast(0) }
            val blocked = daySessions.sumOf { it.blockedNotificationsCount.coerceAtLeast(0) }

            weekTotalMinutes += focusMins
            weekTotalSessions += daySessions.size

            val isToday = dayCursor.get(Calendar.YEAR) == todayYear &&
                dayCursor.get(Calendar.DAY_OF_YEAR) == todayDayOfYear

            days.add(
                DailyFocusSummary(
                    dayIndex = index,
                    shortLabel = shortDayFmt.format(Date(dayStart)).uppercase(Locale.getDefault()).take(3),
                    fullDateLabel = fullDateFmt.format(Date(dayStart)),
                    startMillis = dayStart,
                    focusMinutes = focusMins,
                    sessionCount = daySessions.size,
                    blockedCount = blocked,
                    isToday = isToday
                )
            )
            dayCursor.add(Calendar.DAY_OF_YEAR, 1)
        }

        val endLabelCal = (startCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 6)
        }
        val rangeLabel = "${rangeDateFmt.format(Date(startCal.timeInMillis))} – ${rangeDateFmt.format(Date(endLabelCal.timeInMillis))}"
        val weekHeading = when (weekOffset) {
            0 -> "This Week"
            -1 -> "Last Week"
            else -> rangeLabel
        }

        return WeeklyStudySummary(
            weekOffset = weekOffset,
            rangeLabel = rangeLabel,
            weekHeading = weekHeading,
            days = days,
            totalMinutes = weekTotalMinutes,
            totalSessions = weekTotalSessions,
            dailyTargetMinutes = dailyTargetMinutes.coerceAtLeast(15)
        )
    }

    private fun mondayStartCalendar(weekOffset: Int, nowMillis: Long): Calendar {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val dayOfWeek = get(Calendar.DAY_OF_WEEK)
            val daysFromMonday = (dayOfWeek - Calendar.MONDAY + 7) % 7
            add(Calendar.DAY_OF_YEAR, -daysFromMonday + (weekOffset * 7))
        }
    }
}

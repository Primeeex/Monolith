package com.example.data

import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

data class ScholarRank(
    val level: Int,
    val title: String,
    val minXp: Int,
    val nextRankXp: Int?
)

data class FlowMomentumStage(
    val title: String,
    val subtitle: String,
    val multiplierLabel: String,
    val stageIndex: Int
)

data class StudyBadge(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean
)

data class VariableRewardRoll(
    val tierLabel: String,
    val bonusXp: Int,
    val flavorText: String,
    val isRareOrHigher: Boolean
)

data class SessionXpBreakdown(
    val baseXp: Int,
    val strictnessBonusXp: Int,
    val taskBonusXp: Int,
    val streakBonusXp: Int
) {
    val totalXp: Int get() = baseXp + strictnessBonusXp + taskBonusXp + streakBonusXp

    fun toReadableSummary(): String {
        val parts = mutableListOf("+${baseXp}m focus")
        if (strictnessBonusXp > 0) parts.add("+$strictnessBonusXp iron")
        if (taskBonusXp > 0) parts.add("+$taskBonusXp tasks")
        if (streakBonusXp > 0) parts.add("+$streakBonusXp streak")
        return parts.joinToString(" • ")
    }
}

data class DopamineProfile(
    val totalXp: Int = 0,
    val bonusXp: Int = 0,
    val rank: ScholarRank = DopamineEngine.ranks.first(),
    val xpIntoRank: Int = 0,
    val xpRequiredForNextRank: Int = 250,
    val rankProgress: Float = 0f,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val streakMultiplier: Float = 1.0f,
    val badges: List<StudyBadge> = emptyList()
) {
    val unlockedBadgeCount: Int get() = badges.count { it.unlocked }
    val totalBadgeCount: Int get() = badges.size
}

/**
 * Behavioral reinforcement & habit-conditioning engine that turns focused studying into
 * predictable identity growth (Ranks, Streaks, Badges) + variable bonus rewards (Focus Sparks).
 */
object DopamineEngine {

    val ranks: List<ScholarRank> = listOf(
        ScholarRank(level = 1, title = "Initiate", minXp = 0, nextRankXp = 250),
        ScholarRank(level = 2, title = "Apprentice", minXp = 250, nextRankXp = 650),
        ScholarRank(level = 3, title = "Focused Mind", minXp = 650, nextRankXp = 1300),
        ScholarRank(level = 4, title = "Deep Thinker", minXp = 1300, nextRankXp = 2300),
        ScholarRank(level = 5, title = "Flow Architect", minXp = 2300, nextRankXp = 3800),
        ScholarRank(level = 6, title = "Iron Scholar", minXp = 3800, nextRankXp = 6000),
        ScholarRank(level = 7, title = "Obsidian Sage", minXp = 6000, nextRankXp = 9000),
        ScholarRank(level = 8, title = "Grand Monolith", minXp = 9000, nextRankXp = null)
    )

    fun rankForXp(totalXp: Int): ScholarRank {
        return ranks.lastOrNull { totalXp >= it.minXp } ?: ranks.first()
    }

    fun streakMultiplierFor(streakDays: Int): Float {
        return when {
            streakDays >= 14 -> 2.0f
            streakDays >= 7 -> 1.5f
            streakDays >= 4 -> 1.3f
            streakDays >= 2 -> 1.15f
            else -> 1.0f
        }
    }

    fun computeFlowStage(elapsedMinutes: Int): FlowMomentumStage = when {
        elapsedMinutes >= 50 -> FlowMomentumStage(
            title = "MONOLITH STATE",
            subtitle = "Peak cognitive mastery",
            multiplierLabel = "1.5x FLOW",
            stageIndex = 3
        )
        elapsedMinutes >= 25 -> FlowMomentumStage(
            title = "DEEP FLOW",
            subtitle = "Dopamine locked to effort",
            multiplierLabel = "1.25x FLOW",
            stageIndex = 2
        )
        elapsedMinutes >= 10 -> FlowMomentumStage(
            title = "LOCKED IN",
            subtitle = "Distraction urge fading",
            multiplierLabel = "1.1x FLOW",
            stageIndex = 1
        )
        else -> FlowMomentumStage(
            title = "IGNITION",
            subtitle = "Building neural momentum",
            multiplierLabel = "WARMING UP",
            stageIndex = 0
        )
    }

    fun computeSessionXp(
        actualMinutes: Int,
        strictnessModeName: String,
        noEmergencyEnd: Boolean,
        tasksCompleted: Int,
        completedFullSession: Boolean,
        streakDays: Int
    ): SessionXpBreakdown {
        val baseXp = (actualMinutes.coerceAtLeast(1) * 10)
        val isHardLock = noEmergencyEnd || strictnessModeName == StrictnessMode.IRONCLAD.name
        val strictnessBonus = if (completedFullSession && isHardLock) {
            (baseXp * 0.25f).roundToInt()
        } else if (completedFullSession) {
            (baseXp * 0.1f).roundToInt()
        } else {
            0
        }
        val taskBonus = tasksCompleted.coerceAtLeast(0) * 25
        val mult = streakMultiplierFor(streakDays)
        val streakBonus = if (mult > 1f) {
            ((baseXp + strictnessBonus) * (mult - 1f)).roundToInt()
        } else {
            0
        }
        return SessionXpBreakdown(
            baseXp = baseXp,
            strictnessBonusXp = strictnessBonus,
            taskBonusXp = taskBonus,
            streakBonusXp = streakBonus
        )
    }

    /**
     * Rolls a variable-ratio Focus Spark bonus reward on session completion.
     * Variable positive surprises strongly reinforce study-reward neural pathways.
     */
    fun rollVariableFocusSpark(durationMinutes: Int, streakDays: Int): VariableRewardRoll {
        val durationScale = when {
            durationMinutes >= 60 -> 1.5f
            durationMinutes >= 40 -> 1.25f
            else -> 1.0f
        }
        val streakLift = if (streakDays >= 3) 0.08f else 0f
        val roll = Random.nextFloat() + streakLift

        return when {
            roll >= 0.94f -> VariableRewardRoll(
                tierLabel = "MYTHIC FOCUS SURGE",
                bonusXp = (150 * durationScale).roundToInt(),
                flavorText = "Rare peak-flow jackpot! Your brain just linked deep work to a massive win.",
                isRareOrHigher = true
            )
            roll >= 0.74f -> VariableRewardRoll(
                tierLabel = "GOLDEN FLOW SPARK",
                bonusXp = (90 * durationScale).roundToInt(),
                flavorText = "Golden focus resonance unlocked — unstoppable study momentum.",
                isRareOrHigher = true
            )
            roll >= 0.40f -> VariableRewardRoll(
                tierLabel = "BRIGHT MOMENTUM",
                bonusXp = (55 * durationScale).roundToInt(),
                flavorText = "Clean discipline bonus awarded for finishing your lock unbroken.",
                isRareOrHigher = false
            )
            else -> VariableRewardRoll(
                tierLabel = "STEADY SPARK",
                bonusXp = (35 * durationScale).roundToInt(),
                flavorText = "Consistent focus wins the long game — another brick laid in your habit.",
                isRareOrHigher = false
            )
        }
    }

    fun computeProfile(
        sessions: List<StudySessionEntity>,
        bonusXp: Int,
        dailyTargetMinutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): DopamineProfile {
        val (currentStreak, bestStreak) = computeStreaks(sessions, nowMillis)

        // Deterministic base XP from all recorded sessions
        val sessionXp = sessions.sumOf { s ->
            val base = s.actualMinutes.coerceAtLeast(1) * 10
            val ironBonus = if (s.completed && s.strictnessMode == StrictnessMode.IRONCLAD.name) {
                (base * 0.25f).roundToInt()
            } else if (s.completed) {
                (base * 0.1f).roundToInt()
            } else {
                0
            }
            val taskBonus = s.tasksCompleted.coerceAtLeast(0) * 25
            base + ironBonus + taskBonus
        }

        val totalXp = (sessionXp + bonusXp.coerceAtLeast(0)).coerceAtLeast(0)
        val rank = rankForXp(totalXp)
        val nextXp = rank.nextRankXp
        val xpIntoRank = (totalXp - rank.minXp).coerceAtLeast(0)
        val xpSpan = if (nextXp != null) (nextXp - rank.minXp).coerceAtLeast(1) else 1
        val rankProgress = if (nextXp != null) {
            (xpIntoRank.toFloat() / xpSpan.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }

        val badges = computeBadges(
            sessions = sessions,
            bestStreak = bestStreak,
            dailyTargetMinutes = dailyTargetMinutes
        )

        return DopamineProfile(
            totalXp = totalXp,
            bonusXp = bonusXp.coerceAtLeast(0),
            rank = rank,
            xpIntoRank = xpIntoRank,
            xpRequiredForNextRank = if (nextXp != null) xpSpan else 0,
            rankProgress = rankProgress,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            streakMultiplier = streakMultiplierFor(currentStreak),
            badges = badges
        )
    }

    private fun computeBadges(
        sessions: List<StudySessionEntity>,
        bestStreak: Int,
        dailyTargetMinutes: Int
    ): List<StudyBadge> {
        val completedSessions = sessions.filter { it.completed }
        val totalBlocked = sessions.sumOf { it.blockedNotificationsCount }
        val totalTasksDone = sessions.sumOf { it.tasksCompleted }
        val hasIronFinish = completedSessions.any {
            it.strictnessMode == StrictnessMode.IRONCLAD.name && it.leaveAttempts == 0
        }
        val hasDeepFlow = completedSessions.any { it.actualMinutes >= 45 }

        val safeTarget = dailyTargetMinutes.coerceAtLeast(15)
        val minutesByDay = sessions.groupBy { dayKey(it.completedAtMillis) }
            .mapValues { (_, list) -> list.sumOf { it.actualMinutes } }
        val hitDailyTarget = minutesByDay.values.any { it >= safeTarget }

        return listOf(
            StudyBadge(
                id = "first_seal",
                title = "First Seal",
                description = "Finish your first study lock",
                unlocked = completedSessions.isNotEmpty()
            ),
            StudyBadge(
                id = "iron_will",
                title = "Iron Will",
                description = "Complete an Ironclad lock with 0 leave attempts",
                unlocked = hasIronFinish
            ),
            StudyBadge(
                id = "deep_flow",
                title = "Flow State",
                description = "Finish a 45+ minute uninterrupted session",
                unlocked = hasDeepFlow
            ),
            StudyBadge(
                id = "streak_3",
                title = "3-Day Spark",
                description = "Study 3 consecutive days",
                unlocked = bestStreak >= 3
            ),
            StudyBadge(
                id = "streak_7",
                title = "7-Day Flame",
                description = "Maintain a 7-day study streak",
                unlocked = bestStreak >= 7
            ),
            StudyBadge(
                id = "target_crusher",
                title = "Goal Crusher",
                description = "Hit your Daily Study Target",
                unlocked = hitDailyTarget
            ),
            StudyBadge(
                id = "task_finisher",
                title = "Task Crusher",
                description = "Check off 10 study tasks while locked",
                unlocked = totalTasksDone >= 10
            ),
            StudyBadge(
                id = "distraction_slayer",
                title = "Noise Slayer",
                description = "Block 25+ distracting notifications",
                unlocked = totalBlocked >= 25
            )
        )
    }

    private fun computeStreaks(
        sessions: List<StudySessionEntity>,
        nowMillis: Long
    ): Pair<Int, Int> {
        if (sessions.isEmpty()) return 0 to 0

        val studiedDayNumbers = sessions
            .map { epochDayNumber(it.completedAtMillis) }
            .toSortedSet()

        if (studiedDayNumbers.isEmpty()) return 0 to 0

        // Best streak across history
        var best = 1
        var run = 1
        var prev: Long? = null
        for (day in studiedDayNumbers) {
            if (prev != null) {
                if (day == prev + 1L) {
                    run++
                    if (run > best) best = run
                } else {
                    run = 1
                }
            }
            prev = day
        }

        // Current streak (counts today or yesterday as active so streak doesn't vanish at 12:01 AM)
        val today = epochDayNumber(nowMillis)
        val anchorDay = when {
            studiedDayNumbers.contains(today) -> today
            studiedDayNumbers.contains(today - 1L) -> today - 1L
            else -> return 0 to best
        }

        var current = 0
        var cursor = anchorDay
        while (studiedDayNumbers.contains(cursor)) {
            current++
            cursor -= 1L
        }

        return current to maxOf(best, current)
    }

    private fun epochDayNumber(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis / 86_400_000L
    }

    private fun dayKey(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }
}

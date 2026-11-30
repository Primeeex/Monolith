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

enum class BadgeCategory(val label: String) {
    STREAK("Streaks"),
    MASTERY("Mastery")
}

enum class BadgeRarity(val label: String) {
    COMMON("COMMON"),
    RARE("RARE"),
    EPIC("EPIC"),
    MYTHIC("MYTHIC")
}

data class StudyBadge(
    val id: String,
    val title: String,
    val description: String,
    val category: BadgeCategory,
    val rarity: BadgeRarity,
    val unlocked: Boolean,
    val currentProgress: Int,
    val targetProgress: Int,
    val progressUnit: String,
    val rewardXp: Int,
    val unlockedAtMillis: Long? = null,
    val unlockedStreakDays: Int? = null
) {
    val progressFraction: Float
        get() = if (unlocked) {
            1f
        } else {
            (currentProgress.toFloat() / targetProgress.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        }
}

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

    fun toReadableSummary(badgeBonusXp: Int = 0): String {
        val parts = mutableListOf("+${baseXp}m focus")
        if (strictnessBonusXp > 0) parts.add("+$strictnessBonusXp iron")
        if (taskBonusXp > 0) parts.add("+$taskBonusXp tasks")
        if (streakBonusXp > 0) parts.add("+$streakBonusXp streak")
        if (badgeBonusXp > 0) parts.add("+$badgeBonusXp badges")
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
    val nextLockedStreakBadge: StudyBadge?
        get() = badges.firstOrNull { it.category == BadgeCategory.STREAK && !it.unlocked }
}

/**
 * Behavioral reinforcement & habit-conditioning engine that turns focused studying into
 * predictable identity growth (Ranks, Streaks, Room-persisted Focus Badges) + variable
 * bonus rewards (Focus Sparks).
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

    fun isHardLockMode(strictnessModeName: String): Boolean {
        return strictnessModeName == StrictnessMode.IRONCLAD.name ||
            strictnessModeName == "ZERO_ESCAPE"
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
        val isHardLock = noEmergencyEnd || isHardLockMode(strictnessModeName)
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
        persistedBadges: List<FocusBadgeEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): DopamineProfile {
        val (currentStreak, bestStreak) = computeStreaks(sessions, nowMillis)

        // Deterministic base XP from all recorded sessions
        val sessionXp = sessions.sumOf { s ->
            val base = s.actualMinutes.coerceAtLeast(1) * 10
            val ironBonus = if (s.completed && isHardLockMode(s.strictnessMode)) {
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
            dailyTargetMinutes = dailyTargetMinutes,
            persistedBadges = persistedBadges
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

    /**
     * Builds Room [FocusBadgeEntity] rows for any unlocked badge in [profile] that has not
     * yet been persisted in [persistedBadges].
     */
    fun collectNewlyUnlockedBadgeEntities(
        profile: DopamineProfile,
        persistedBadges: List<FocusBadgeEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<FocusBadgeEntity> {
        val persistedIds = persistedBadges.map { it.badgeId }.toSet()
        return profile.badges
            .filter { it.unlocked && it.id !in persistedIds }
            .map { badge ->
                FocusBadgeEntity(
                    badgeId = badge.id,
                    title = badge.title,
                    description = badge.description,
                    category = badge.category.name,
                    rarity = badge.rarity.name,
                    unlockedAtMillis = nowMillis,
                    unlockedStreakDays = maxOf(profile.currentStreakDays, profile.bestStreakDays),
                    bonusXpAwarded = badge.rewardXp
                )
            }
    }

    private fun computeBadges(
        sessions: List<StudySessionEntity>,
        bestStreak: Int,
        dailyTargetMinutes: Int,
        persistedBadges: List<FocusBadgeEntity>
    ): List<StudyBadge> {
        val persistedMap = persistedBadges.associateBy { it.badgeId }
        val completedSessions = sessions.filter { it.completed }
        val totalBlocked = sessions.sumOf { it.blockedNotificationsCount }
        val totalTasksDone = sessions.sumOf { it.tasksCompleted }
        val totalFocusedMinutes = sessions.sumOf { it.actualMinutes }
        val ironFinishCount = completedSessions.count {
            isHardLockMode(it.strictnessMode) && it.leaveAttempts == 0
        }
        val longestCompletedMin = completedSessions.maxOfOrNull { it.actualMinutes } ?: 0

        val safeTarget = dailyTargetMinutes.coerceAtLeast(15)
        val minutesByDay = sessions.groupBy { dayKey(it.completedAtMillis) }
            .mapValues { (_, list) -> list.sumOf { it.actualMinutes } }
        val bestDayMinutes = minutesByDay.values.maxOrNull() ?: 0

        fun buildBadge(
            id: String,
            title: String,
            description: String,
            category: BadgeCategory,
            rarity: BadgeRarity,
            currentProgress: Int,
            targetProgress: Int,
            progressUnit: String,
            rewardXp: Int,
            criteriaMet: Boolean
        ): StudyBadge {
            val saved = persistedMap[id]
            val unlocked = saved != null || criteriaMet
            return StudyBadge(
                id = id,
                title = title,
                description = description,
                category = category,
                rarity = rarity,
                unlocked = unlocked,
                currentProgress = if (unlocked) targetProgress else currentProgress.coerceIn(0, targetProgress),
                targetProgress = targetProgress,
                progressUnit = progressUnit,
                rewardXp = rewardXp,
                unlockedAtMillis = saved?.unlockedAtMillis,
                unlockedStreakDays = saved?.unlockedStreakDays
            )
        }

        return listOf(
            // Streak Focus Badges (rewarding consistent daily study streaks)
            buildBadge(
                id = "streak_2",
                title = "2-Day Ignition",
                description = "Study 2 consecutive days to spark your habit loop",
                category = BadgeCategory.STREAK,
                rarity = BadgeRarity.COMMON,
                currentProgress = bestStreak,
                targetProgress = 2,
                progressUnit = "days",
                rewardXp = 25,
                criteriaMet = bestStreak >= 2
            ),
            buildBadge(
                id = "streak_3",
                title = "3-Day Spark",
                description = "Maintain a 3-day study streak without breaking",
                category = BadgeCategory.STREAK,
                rarity = BadgeRarity.COMMON,
                currentProgress = bestStreak,
                targetProgress = 3,
                progressUnit = "days",
                rewardXp = 50,
                criteriaMet = bestStreak >= 3
            ),
            buildBadge(
                id = "streak_7",
                title = "7-Day Flame",
                description = "Maintain a full 7-day study streak",
                category = BadgeCategory.STREAK,
                rarity = BadgeRarity.RARE,
                currentProgress = bestStreak,
                targetProgress = 7,
                progressUnit = "days",
                rewardXp = 120,
                criteriaMet = bestStreak >= 7
            ),
            buildBadge(
                id = "streak_14",
                title = "14-Day Vanguard",
                description = "Hold a 14-day unbroken daily study streak",
                category = BadgeCategory.STREAK,
                rarity = BadgeRarity.EPIC,
                currentProgress = bestStreak,
                targetProgress = 14,
                progressUnit = "days",
                rewardXp = 250,
                criteriaMet = bestStreak >= 14
            ),
            buildBadge(
                id = "streak_30",
                title = "30-Day Monolith",
                description = "Forge an unstoppable 30-day study streak",
                category = BadgeCategory.STREAK,
                rarity = BadgeRarity.MYTHIC,
                currentProgress = bestStreak,
                targetProgress = 30,
                progressUnit = "days",
                rewardXp = 500,
                criteriaMet = bestStreak >= 30
            ),
            // Mastery & Discipline Focus Badges
            buildBadge(
                id = "first_seal",
                title = "First Seal",
                description = "Complete your very first locked study session",
                category = BadgeCategory.MASTERY,
                rarity = BadgeRarity.COMMON,
                currentProgress = completedSessions.size,
                targetProgress = 1,
                progressUnit = "session",
                rewardXp = 25,
                criteriaMet = completedSessions.isNotEmpty()
            ),
            buildBadge(
                id = "iron_will",
                title = "Iron Will",
                description = "Complete an Ironclad lock with 0 leave attempts",
                category = BadgeCategory.MASTERY,
                rarity = BadgeRarity.RARE,
                currentProgress = ironFinishCount,
                targetProgress = 1,
                progressUnit = "lock",
                rewardXp = 75,
                criteriaMet = ironFinishCount >= 1
            ),
            buildBadge(
                id = "deep_flow",
                title = "Flow State",
                description = "Finish a 45+ minute uninterrupted study session",
                category = BadgeCategory.MASTERY,
                rarity = BadgeRarity.RARE,
                currentProgress = longestCompletedMin,
                targetProgress = 45,
                progressUnit = "min",
                rewardXp = 80,
                criteriaMet = longestCompletedMin >= 45
            ),
            buildBadge(
                id = "target_crusher",
                title = "Goal Crusher",
                description = "Reach your Daily Study Target in a single day",
                category = BadgeCategory.MASTERY,
                rarity = BadgeRarity.RARE,
                currentProgress = bestDayMinutes,
                targetProgress = safeTarget,
                progressUnit = "min",
                rewardXp = 75,
                criteriaMet = bestDayMinutes >= safeTarget
            ),
            buildBadge(
                id = "task_finisher",
                title = "Task Crusher",
                description = "Check off 10 study tasks while locked in the vault",
                category = BadgeCategory.MASTERY,
                rarity = BadgeRarity.RARE,
                currentProgress = totalTasksDone,
                targetProgress = 10,
                progressUnit = "tasks",
                rewardXp = 90,
                criteriaMet = totalTasksDone >= 10
            ),
            buildBadge(
                id = "distraction_slayer",
                title = "Noise Slayer",
                description = "Block 25+ distracting notifications across sessions",
                category = BadgeCategory.MASTERY,
                rarity = BadgeRarity.EPIC,
                currentProgress = totalBlocked,
                targetProgress = 25,
                progressUnit = "blocked",
                rewardXp = 100,
                criteriaMet = totalBlocked >= 25
            ),
            buildBadge(
                id = "focus_centurion",
                title = "Focus Centurion",
                description = "Accumulate 600+ minutes (10 hours) of deep focus",
                category = BadgeCategory.MASTERY,
                rarity = BadgeRarity.MYTHIC,
                currentProgress = totalFocusedMinutes,
                targetProgress = 600,
                progressUnit = "min",
                rewardXp = 300,
                criteriaMet = totalFocusedMinutes >= 600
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

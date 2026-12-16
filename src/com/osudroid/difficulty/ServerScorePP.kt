package com.osudroid.difficulty

import com.osudroid.beatmaps.Beatmap
import com.osudroid.beatmaps.hitobjects.HitObject
import com.osudroid.beatmaps.sections.BeatmapDifficulty
import com.osudroid.mods.ModAutopilot
import com.osudroid.mods.ModDifficultyAdjust
import com.osudroid.mods.ModEasy
import com.osudroid.mods.ModHardRock
import com.osudroid.mods.ModPrecise
import com.osudroid.mods.ModReallyEasy
import com.osudroid.mods.ModRelax
import com.osudroid.utils.ModHashMap
import ru.nsu.ccfit.zuev.osu.scoring.StatisticV2
import kotlin.math.min

/**
 * Mirrors the server's per-mode PP systems for the result screen.
 *
 * The server stores three separate values for a score: DPP (normal play),
 * RXPP (Relax) and APPP (Autopilot). The result screen used to always show the
 * local DPP calculation, even when the submitted score was RX/AP and the server
 * ranked a different value.
 *
 * RX and AP result-screen values follow the server implementation:
 * - RX: standard PP with the server's OD-4/PR/RE adjustment (DA overrides the
 *   stats it sets), skillset caps and AR bonus; no extra multiplier.
 * - AP: speed/accuracy/flashlight, skillset caps and score envelope, times the
 *   server score multiplier.
 */
object ServerScorePP {

    // The server only passes these mods to rosu. Client-only mods (2B, SV2,
    // PR/RE and other conversion mods) must not influence the displayed RX/AP PP.
    private val STANDARD_MOD_ACRONYMS = setOf(
        "NF", "EZ", "HD", "HR", "SD", "DT", "NC", "HT",
        "FL", "SO", "PF", "WD", "WU", "DA", "CS", "RX", "AP", "AU"
    )

    class Result(
        @JvmField val label: String,
        @JvmField val value: Double,
        @JvmField val max: Double,
        @JvmField val stars: Double
    )

    @JvmStatic
    fun calculate(beatmap: Beatmap, mods: ModHashMap, stat: StatisticV2): Result? {
        val isRX = mods.containsKey(ModRelax::class.java)
        val isAP = mods.containsKey(ModAutopilot::class.java)

        if (!isRX && !isAP) {
            return null
        }

        // RX+AP is contradictory; DA/WD/WU are valid and must still score.
        if (isRX && isAP) {
            return Result("rxpp", 0.0, 0.0, 0.0)
        }

        // PR/RE are droid-only and are not passed to rosu; their stat changes are
        // applied explicitly below. RX is forwarded to the standard calculator,
        // matching the server's rosu mod list.
        val standardMods = ModHashMap(mods.values.filter { it.acronym in STANDARD_MOD_ACRONYMS })
        val playableBeatmap = beatmap.createStandardPlayableBeatmap(standardMods.values)
        val attributes = BeatmapDifficultyCalculator.calculateStandardDifficulty(beatmap, playableBeatmap)

        if (isRX) {
            val hasRE = mods.containsKey(ModReallyEasy::class.java)
            val da = mods.values.filterIsInstance<ModDifficultyAdjust>().firstOrNull()
            var od = da?.od?.toDouble() ?: (beatmap.difficulty.od.toDouble() - 4.0)

            if (da?.od == null) {
                if (mods.containsKey(ModPrecise::class.java)) {
                    od += 4.0
                }
                if (hasRE) {
                    od /= 2.0
                }
            }
            od = od.coerceIn(0.0, 10.0)

            if (mods.containsKey(ModEasy::class.java) && !hasRE) {
                od *= 0.5
            }
            if (mods.containsKey(ModHardRock::class.java)) {
                od = min(od * 1.4, 11.0)
            }

            attributes.overallDifficulty = od

            val ar = when {
                da?.ar != null -> da.ar!!.toDouble()
                hasRE -> beatmap.difficulty.ar - 0.5
                else -> attributes.approachRate
            }
            attributes.approachRate = ar

            val performance = BeatmapDifficultyCalculator.calculateStandardPerformance(
                playableBeatmap, attributes, stat
            )
            val maxPerformance = BeatmapDifficultyCalculator.calculateStandardPerformance(attributes)

            // StandardPerformanceCalculator now applies the server RX caps,
            // AR bonus and score envelope internally.
            return Result(
                "rxpp",
                performance.total,
                maxPerformance.total,
                attributes.starRating
            )
        }

        val performance = BeatmapDifficultyCalculator.calculateStandardPerformance(
            playableBeatmap, attributes, stat
        )
        val maxPerformance = BeatmapDifficultyCalculator.calculateStandardPerformance(attributes)

        // StandardPerformanceCalculator now applies the server APPP formula,
        // skillset caps, score envelope and score multiplier internally.
        return Result(
            "appp",
            performance.total,
            maxPerformance.total,
            attributes.starRating
        )
    }

    private fun rateAdjustedApproachRate(ar: Double, clockRate: Double): Double {
        val preempt = BeatmapDifficulty.difficultyRange(
            ar,
            HitObject.PREEMPT_MAX,
            HitObject.PREEMPT_MID,
            HitObject.PREEMPT_MIN
        ) / clockRate

        return BeatmapDifficulty.inverseDifficultyRange(
            preempt,
            HitObject.PREEMPT_MAX,
            HitObject.PREEMPT_MID,
            HitObject.PREEMPT_MIN
        )
    }
}

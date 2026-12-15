package com.osudroid.mods

import com.osudroid.beatmaps.Beatmap
import com.osudroid.beatmaps.IBeatmap
import com.osudroid.beatmaps.hitobjects.HitObject
import com.osudroid.math.Interpolation
import com.osudroid.mods.settings.BooleanModSetting
import com.osudroid.mods.settings.FloatModSetting
import com.osudroid.utils.isInstanceOfAny
import com.reco1l.framework.math.roundBy
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs
import kotlin.math.sign

/**
 * A port of osu!'s Adaptive Speed mod.
 *
 * The track rate is adjusted based on how early or late the player hits objects: rushing speeds
 * the track up, dragging slows it down. The change is smoothed over time so the track does not
 * jolt on a single badly-timed hit.
 */
class ModAdaptiveSpeed : Mod(), IModApplicableToTrackRate, IModApplicableToBeatmap {

    /**
     * The starting speed of the track.
     */
    var initialRate by FloatModSetting(
        name = "Initial rate",
        key = "initialRate",
        valueFormatter = { "${it.roundBy(2)}x" },
        defaultValue = 1f,
        minValue = 0.5f,
        maxValue = 2f,
        step = 0.01f,
        precision = 2,
        orderPosition = 0
    )

    /**
     * Whether the pitch should be adjusted together with the speed.
     */
    var adjustPitch by BooleanModSetting(
        name = "Adjust pitch",
        key = "adjustPitch",
        defaultValue = true,
        orderPosition = 1
    )

    override val name = "Adaptive Speed"
    override val acronym = "AS"
    override val isLazerMod = true
    override val description = "Let track speed adapt to you."
    override val type = ModType.Fun
    override val isRanked = false
    override val isValidForMultiplayer = false
    override val isValidForMultiplayerAsFreeMod = false
    override val iconTextureNameSuffix = "adaptivespeed"

    override fun isCompatibleWith(other: Mod) =
        !other.isInstanceOfAny(ModRateAdjust::class, ModTimeRamp::class, ModAutoplay::class) &&
            super.isCompatibleWith(other)

    /**
     * The instantaneous rate of the track.
     *
     * Written by [update] and read by [applyToRate], both on the gameplay thread.
     */
    @Volatile
    var speedChange = 1f
        private set

    /**
     * The rate the track is currently converging to.
     */
    private var targetRate = 1f

    /**
     * The most recent approximated track rates which are averaged to calculate [targetRate].
     */
    private val recentRates = ArrayDeque<Double>()

    /**
     * For each hit object, the latest end time of any object preceding it.
     */
    private val precedingEndTimes = HashMap<HitObject, Double>()

    /**
     * For each hit object, the rate that was dequeued from [recentRates] when it was hit.
     */
    private val ratesForRewinding = HashMap<HitObject, Double>()

    override fun applyToRate(time: Double, rate: Float) = rate * speedChange

    override fun applyToBeatmap(beatmap: Beatmap, scope: CoroutineScope?) {
        prepare(beatmap)

        reset()
    }

    /**
     * Precomputes the latest end time of any object preceding each object in [beatmap].
     *
     * This must be called for the [HitObject] instances that are actually played. When a play is
     * restarted with the same beatmap and mods, the beatmap is not converted again and
     * [applyToBeatmap] is not called, so the gameplay code calls this explicitly.
     */
    fun prepare(beatmap: IBeatmap) {
        precedingEndTimes.clear()

        val hitObjects = beatmap.hitObjects.objects

        if (hitObjects.isEmpty()) {
            return
        }

        // For each object, find the latest end time that is strictly before its start time.
        //
        // The upstream osu! implementation bounds the search by the object's own end time. That
        // relies on hit objects not overlapping. Droid beatmaps can overlap (a slider's tail may
        // extend past the next object's start), which makes the "preceding end time" later than
        // the object's start. That flips the sign of the interval in [onHitResult], so early hits
        // are read as late and the mod can only slow down. Bounding by the start time keeps the
        // interval positive and the rate direction correct.
        val endTimes = hitObjects.map { it.endTime }.sorted()

        for (hitObject in hitObjects) {
            val index = endTimes.binarySearch(hitObject.startTime)
            val insertionPoint = if (index >= 0) index else -(index + 1)

            if (insertionPoint > 0) {
                precedingEndTimes[hitObject] = endTimes[insertionPoint - 1]
            }
        }
    }

    /**
     * Resets the dynamic rate state, keeping the precomputed object timings.
     *
     * Used when a play is restarted with the same beatmap and mods, in which case the beatmap is
     * not converted again and [applyToBeatmap] is not called.
     */
    fun reset() {
        ratesForRewinding.clear()

        recentRates.clear()
        repeat(RECENT_RATE_COUNT) { recentRates.addLast(initialRate.toDouble()) }

        speedChange = initialRate
        targetRate = initialRate
    }

    /**
     * Updates the target rate from a hit result.
     *
     * @param hitObject The object that was hit.
     * @param hitTime The time at which the object was hit, in milliseconds.
     * @param isHit Whether the object was hit, as opposed to missed.
     * @param objectTime The time of the object that the judgement refers to, in milliseconds. This
     * is the start time for circles and slider heads and the end time for spinners.
     */
    @JvmOverloads
    fun onHitResult(
        hitObject: HitObject,
        hitTime: Double,
        isHit: Boolean,
        objectTime: Double = hitObject.startTime
    ) {
        if (ratesForRewinding.containsKey(hitObject)) {
            return
        }

        val precedingEndTime = precedingEndTimes[hitObject] ?: return

        ratesForRewinding[hitObject] = recentRates.first()
        recentRates.removeFirst()

        val relativeRateChange = if (!isHit) {
            RATE_CHANGE_ON_MISS
        } else {
            val interval = objectTime - precedingEndTime
            val elapsed = hitTime - precedingEndTime

            when {
                // No usable interval (e.g. stacked objects): treat the hit as neutral instead of
                // letting a non-positive denominator flip the direction of the rate change.
                interval <= 0 -> 1.0
                // Hit before the preceding object ended: the player is rushing hard.
                elapsed <= 0 -> MAX_ALLOWABLE_RATE_CHANGE
                else -> (interval / elapsed)
                    .coerceIn(MIN_ALLOWABLE_RATE_CHANGE, MAX_ALLOWABLE_RATE_CHANGE)
            }
        }

        recentRates.addLast(
            (relativeRateChange * speedChange).coerceIn(MIN_ALLOWABLE_RATE, MAX_ALLOWABLE_RATE)
        )

        updateTargetRate()
    }

    /**
     * Smoothly moves [speedChange] towards [targetRate].
     *
     * @param deltaTimeSec The elapsed time since the last update, in seconds.
     */
    fun update(deltaTimeSec: Float) {
        speedChange = Interpolation.dampContinuously(
            speedChange, targetRate, RATE_CHANGE_HALF_TIME, deltaTimeSec * 1000
        )
    }

    /**
     * Recalculates [targetRate] from [recentRates].
     */
    private fun updateTargetRate() {
        // Compare values in recentRates to see how consistent the player's speed is.
        // If the player hits half of the notes too fast and the other half too slow:  Abs(consistency) = 0
        // If the player hits all their notes too fast or too slow:                    Abs(consistency) = RECENT_RATE_COUNT - 1
        var consistency = 0

        for (i in 1 until recentRates.size) {
            consistency += sign(recentRates[i] - recentRates[i - 1]).toInt()
        }

        targetRate = Interpolation.linear(
            targetRate,
            recentRates.average().toFloat(),
            abs(consistency) / (RECENT_RATE_COUNT - 1f)
        )
    }

    companion object {
        /**
         * The number of most recent track rates which are averaged to calculate the target rate.
         */
        private const val RECENT_RATE_COUNT = 8

        /**
         * The maximum allowable range of rates that [speedChange] can take.
         */
        private const val MIN_ALLOWABLE_RATE = 0.4
        private const val MAX_ALLOWABLE_RATE = 2.5

        /**
         * The maximum allowable change in rate caused by a single hit.
         */
        private const val MIN_ALLOWABLE_RATE_CHANGE = 0.9
        private const val MAX_ALLOWABLE_RATE_CHANGE = 1.11

        /**
         * The fixed rate change applied when missing, allowing the player to catch up.
         */
        private const val RATE_CHANGE_ON_MISS = 0.95

        /**
         * The time taken for [speedChange] to reach the middle value between itself and [targetRate].
         */
        private const val RATE_CHANGE_HALF_TIME = 50f
    }
}

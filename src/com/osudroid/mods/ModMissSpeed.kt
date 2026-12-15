package com.osudroid.mods

import com.osudroid.math.Interpolation

/**
 * A mod that speeds the track up whenever the player misses.
 *
 * A miss multiplies the track rate by 5%. Hitting objects does not speed the track up; instead
 * the raised rate smoothly returns to normal again while the player keeps hitting objects.
 */
class ModMissSpeed : Mod(), IModApplicableToTrackRate {

    override val name = "Miss Speed"
    override val acronym = "MS"
    override val description = "Missing makes the track faster, hitting recovers the speed."
    override val type = ModType.Fun
    override val isRanked = false
    override val isValidForMultiplayer = false
    override val isValidForMultiplayerAsFreeMod = false
    override val hasIconTexture = false

    /**
     * The current rate multiplier accumulated from misses.
     *
     * Written by the gameplay thread when a hit is judged and read by [applyToRate] on the same
     * thread, so it is volatile to keep the audio thread in sync.
     */
    @Volatile
    var speedMultiplier = 1f
        private set

    /**
     * Whether a successful hit has been registered since the last miss, meaning the rate should
     * smoothly return to normal.
     */
    private var returningToNormal = false

    override fun applyToRate(time: Double, rate: Float) = rate * speedMultiplier

    /**
     * Applies the rate change for a judgement.
     *
     * Only a miss speeds the track up. Any successful judgement starts the smooth return to the
     * normal rate.
     *
     * @param judgement The judgement of the hit: 300, 100, 50, or 0 for a miss.
     */
    fun onHitResult(judgement: Int) {
        if (judgement == 0) {
            speedMultiplier = (speedMultiplier * MISS_BOOST).coerceAtMost(MAX_RATE)
            returningToNormal = false
        } else {
            returningToNormal = true
        }
    }

    /**
     * Smoothly moves [speedMultiplier] back towards the normal rate.
     *
     * @param deltaTimeSec The elapsed time since the last update, in seconds.
     */
    fun update(deltaTimeSec: Float) {
        if (!returningToNormal || speedMultiplier <= 1f) {
            return
        }

        speedMultiplier = Interpolation.dampContinuously(
            speedMultiplier, 1f, RETURN_HALF_TIME, deltaTimeSec * 1000
        )

        if (speedMultiplier <= 1f + RETURN_EPSILON) {
            speedMultiplier = 1f
        }
    }

    /**
     * Resets the accumulated rate, used when a play is restarted.
     */
    fun reset() {
        speedMultiplier = 1f
        returningToNormal = false
    }

    companion object {
        /**
         * The rate increase applied on every miss.
         */
        private const val MISS_BOOST = 1.05f

        /**
         * The maximum rate the track can reach.
         */
        private const val MAX_RATE = 2.5f

        /**
         * The time taken for [speedMultiplier] to reach the middle value between itself and the
         * normal rate while the player keeps hitting objects, in milliseconds.
         */
        private const val RETURN_HALF_TIME = 2000f

        /**
         * The distance from the normal rate at which [speedMultiplier] snaps back to it.
         */
        private const val RETURN_EPSILON = 0.001f
    }
}

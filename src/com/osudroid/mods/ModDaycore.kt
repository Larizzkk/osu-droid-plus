package com.osudroid.mods

import com.osudroid.utils.isInstanceOfAny

/**
 * A port of osu!lazer's Daycore mod.
 *
 * The track is played slower while keeping the original pitch, unlike Half Time which changes
 * the pitch together with the speed.
 */
class ModDaycore : ModRateAdjust() {

    override var trackRateMultiplier = 0.75f

    override val name = "Daycore"
    override val acronym = "DC"
    override val isLazerMod = true
    override val description = "Whoaaaaa..."
    override val type = ModType.DifficultyReduction
    override val isRanked = true

    override fun isCompatibleWith(other: Mod) =
        !other.isInstanceOfAny(
            ModDoubleTime::class,
            ModNightCore::class,
            ModHalfTime::class,
            ModCustomSpeed::class,
            ModTimeRamp::class
        ) && super.isCompatibleWith(other)
}

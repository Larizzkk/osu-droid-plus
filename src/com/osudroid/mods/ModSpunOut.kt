package com.osudroid.mods

import com.osudroid.utils.isInstanceOfAny

/**
 * Represents the Spun Out mod.
 *
 * Spinners are completed automatically, without spinning the finger.
 */
class ModSpunOut : Mod() {
    override val name = "Spun Out"
    override val acronym = "SO"
    override val description = "Spinners will be automatically completed."
    override val type = ModType.DifficultyReduction
    override val isRanked = true

    override fun isCompatibleWith(other: Mod) =
        !other.isInstanceOfAny(
            ModAutoplay::class,
            ModAutopilot::class,
            ModRelax::class
        ) && super.isCompatibleWith(other)
}

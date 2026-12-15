package com.osudroid.mods

import com.osudroid.mods.settings.FloatModSetting
import com.osudroid.utils.isInstanceOfAny
import com.reco1l.framework.math.roundBy

/**
 * A port of osu!lazer's Accuracy Challenge mod.
 *
 * The play fails as soon as the current accuracy drops below the configured minimum.
 */
class ModAccuracyChallenge : Mod() {

    /**
     * The accuracy below which the play fails.
     */
    var minimumAccuracy by FloatModSetting(
        name = "Minimum accuracy",
        key = "minimumAccuracy",
        valueFormatter = { "${(it * 100).roundBy(1)}%" },
        defaultValue = 0.9f,
        minValue = 0.6f,
        maxValue = 0.999f,
        step = 0.001f,
        precision = 3,
        orderPosition = 0
    )

    override val name = "Accuracy Challenge"
    override val acronym = "AC"
    override val isLazerMod = true
    override val description = "Fail if your accuracy drops too low!"
    override val type = ModType.DifficultyIncrease
    override val isRanked = true

    override fun isCompatibleWith(other: Mod) =
        !other.isInstanceOfAny(ModPerfect::class, ModEasy::class) && super.isCompatibleWith(other)
}

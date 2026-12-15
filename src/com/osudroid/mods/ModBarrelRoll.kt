package com.osudroid.mods

import com.osudroid.mods.settings.EnumModSetting
import com.osudroid.mods.settings.FloatModSetting
import java.util.Locale

/**
 * A port of osu!'s Barrel Roll mod.
 *
 * The whole playfield is rotated around its centre at a configurable speed and direction. The
 * rotation is purely visual: hit objects and the cursor are counter-rotated so they stay readable,
 * and touch input is transformed back into the unrotated playfield space.
 */
class ModBarrelRoll : Mod() {
    /**
     * The number of full rotations per minute.
     */
    var spinSpeed by FloatModSetting(
        name = "Roll speed",
        key = "spinSpeed",
        valueFormatter = { String.format(Locale.US, "%.2f rpm", it) },
        defaultValue = 0.5f,
        minValue = 0.02f,
        maxValue = 12f,
        step = 0.01f,
        precision = 2,
        orderPosition = 0
    )

    /**
     * The direction of the rotation.
     */
    var direction by EnumModSetting(
        name = "Direction",
        key = "direction",
        valueFormatter = { it.displayName },
        defaultValue = Direction.Clockwise
    )

    override val name = "Barrel Roll"
    override val acronym = "BR"
    override val isLazerMod = true
    override val description = "The whole playfield is on a wheel!"
    override val type = ModType.Fun
    override val isRanked = false
    override val iconTextureNameSuffix = "barrelroll"

    /**
     * The current playfield rotation in degrees.
     *
     * Written by the gameplay update thread and read by the draw thread, so it is volatile.
     */
    @Volatile
    var currentRotation = 0f

    /**
     * Recomputes [currentRotation] for the given gameplay time.
     *
     * @param timeMs The current gameplay time in milliseconds.
     */
    fun updateRotation(timeMs: Double) {
        val sign = if (direction == Direction.Counterclockwise) -1 else 1
        currentRotation = sign * 360f * (timeMs / 60000.0 * spinSpeed).toFloat()
    }

    enum class Direction(val displayName: String) {
        Clockwise("Clockwise"),
        Counterclockwise("Counterclockwise")
    }
}

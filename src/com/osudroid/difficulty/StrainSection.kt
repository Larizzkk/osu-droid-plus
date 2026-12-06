package com.osudroid.difficulty

/**
 * One 400 ms strain section of a beatmap, used by the HUD strain graph.
 *
 * @param startTime The section start time, in milliseconds (clock-rate adjusted).
 * @param value The peak combined strain of all difficulty skills in this section.
 */
data class StrainSection(
    @JvmField val startTime: Double,
    @JvmField val value: Double
)

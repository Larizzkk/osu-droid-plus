package com.osudroid.mods

import com.osudroid.GameMode
import com.osudroid.beatmaps.sections.BeatmapDifficulty

/**
 * An internal mod used by the Circle Size cheat.
 *
 * It is never registered in the mod menu and is only injected into the mods used to build the
 * playable beatmap, so the cheat never ends up in the saved replay. The replay keeps the circle
 * size the beatmap had with the player's real mods.
 *
 * @param circleSize The circle size to force.
 */
class ModCheatCircleSize(private val circleSize: Float) : Mod(), IModApplicableToDifficulty {

    override val name = "Cheat Circle Size"
    override val acronym = "CCS"
    override val description = "Forces the circle size for gameplay only."
    override val type = ModType.System
    override val isRanked = false
    override val isUserPlayable = false
    override val isValidForMultiplayer = false
    override val isValidForMultiplayerAsFreeMod = false

    override fun applyToDifficulty(
        mode: GameMode,
        difficulty: BeatmapDifficulty,
        adjustmentMods: Iterable<IModFacilitatesAdjustment>
    ) {
        difficulty.difficultyCS = circleSize
        difficulty.gameplayCS = circleSize
    }
}

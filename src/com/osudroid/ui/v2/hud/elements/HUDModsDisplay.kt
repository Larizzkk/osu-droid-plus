package com.osudroid.ui.v2.hud.elements

import com.osudroid.ui.v2.hud.HUDElement
import com.osudroid.ui.v2.modmenu.ModIcon
import com.osudroid.utils.ModHashMap
import com.reco1l.andengine.container.Orientation
import com.reco1l.andengine.container.UILinearContainer
import ru.nsu.ccfit.zuev.osu.game.GameScene

/**
 * Port of danser-go's mods overlay (`app/states/components/overlays/scoreoverlay.go`).
 *
 * Like danser, the active mods are drawn with their icons. [ModIcon] already resolves
 * the `selection-mod-*` texture of each mod (and falls back to the acronym when a skin
 * is missing that texture), so the HUD looks the same as the mod menu and the in-game
 * mod intro.
 */
class HUDModsDisplay : HUDElement() {

    override val name = "Mods"

    private val icons = UILinearContainer().apply {
        orientation = Orientation.Horizontal
        spacing = ICON_SPACING
    }

    private var lastMods: ModHashMap? = null


    init {
        attachChild(icons)
    }


    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        val mods = game.stat.mod ?: return

        if (mods !== lastMods) {
            lastMods = mods
            rebuild(mods)
        }
    }

    override fun onSeek() {
        // Re-read the mods of the score we jumped to.
        lastMods = null
    }


    private fun rebuild(mods: ModHashMap) {
        icons.detachChildren()

        // Same set the in-game mod intro shows.
        val visibleMods = mods.values
            .filter { it.isUserPlayable }
            .sortedBy { it.acronym }

        visibleMods.forEach { mod ->
            icons.attachChild(ModIcon(mod).apply {
                setSize(ICON_SIZE, ICON_SIZE)
            })
        }

        val count = visibleMods.size

        setSize(
            if (count == 0) 0f else count * ICON_SIZE + (count - 1) * ICON_SPACING,
            if (count == 0) 0f else ICON_SIZE
        )
    }


    private companion object {
        const val ICON_SIZE = 48f
        const val ICON_SPACING = 4f
    }
}

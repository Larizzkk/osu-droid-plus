package com.osudroid.ui.v2.hud.elements

import ru.nsu.ccfit.zuev.osu.game.GameScene
import ru.nsu.ccfit.zuev.osu.scoring.StatisticV2

/**
 * Port of danser-go's "SB" hit counter (`app/states/components/overlays/play/hitdisplay.go`).
 *
 * osu!droid's [StatisticV2] does not track slider breaks, so they are derived from the
 * combo: a combo reset that is not accompanied by a new miss is a slider break.
 */
class HUDSliderBreakCounter : HUDStatisticCounter("SB") {

    override val name = "Slider break counter"

    private var trackedStatistics: StatisticV2? = null

    private var lastCombo = 0
    private var lastMisses = 0
    private var lastTime = -1f

    private var breaks = 0

    /** Set by a seek so the next frame only resynchronises the combo instead of counting it. */
    private var resyncRequested = false


    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        val statistics = game.stat
        val combo = statistics.combo
        val misses = statistics.misses
        val time = game.elapsedTime

        // A new score (a retry included) always starts from zero.
        if (trackedStatistics !== statistics) {
            trackedStatistics = statistics
            breaks = 0
            displayedValue = 0
            resyncRequested = false
            resync(combo, misses, time)
            return
        }

        // A seek jumps the score (forwards or backwards), which is not a combo reset.
        if (resyncRequested || (lastTime >= 0f && time < lastTime)) {
            resyncRequested = false
            resync(combo, misses, time)
            return
        }

        if (combo < lastCombo && misses == lastMisses) {
            breaks++
            displayedValue = breaks
        }

        resync(combo, misses, time)
    }

    override fun onSeek() {
        resyncRequested = true
    }


    private fun resync(combo: Int, misses: Int, time: Float) {
        lastCombo = combo
        lastMisses = misses
        lastTime = time
    }
}

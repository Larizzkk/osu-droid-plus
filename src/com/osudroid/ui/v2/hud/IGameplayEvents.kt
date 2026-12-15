package com.osudroid.ui.v2.hud

import android.graphics.PointF
import android.view.MotionEvent
import com.osudroid.beatmaps.constants.HitObjectType
import com.osudroid.beatmaps.hitobjects.HitObject
import ru.nsu.ccfit.zuev.osu.game.GameScene
import ru.nsu.ccfit.zuev.osu.scoring.StatisticV2

interface IGameplayEvents {

    fun onGameplayUpdate(gameScene: GameScene, secondsElapsed: Float)

    /**
     * Called when a [MotionEvent.ACTION_DOWN] event occurs in gameplay.
     *
     * @param time The time in seconds when the event occurred with respect to gameplay time.
     */
    fun onGameplayTouchDown(time: Float)

    /**
     * Called for every press of a cursor (real touches and replay touches).
     * The index is the cursor id: 0 is the first key, 1 is the second key.
     */
    fun onKeyPress(cursorId: Int) {}

    /** Counterpart of [onKeyPress], fired when the cursor is released. */
    fun onKeyRelease(cursorId: Int) {}

    fun onHitObjectLifetimeStart(obj: HitObject)

    /**
     * Called when gameplay starts holding a key on the player's behalf (autoplay /
     * relax): on a slider head hit and at a spinner start. Paired with [onKeyHoldEnd]
     * at the slider/spinner end so the key counter can show the key held for the whole
     * object instead of a short flash.
     */
    fun onKeyHoldStart() {}

    /** Counterpart of [onKeyHoldStart], fired when the slider/spinner ends. */
    fun onKeyHoldEnd() {}

    fun onNoteHit(statistics: StatisticV2)

    fun onBreakStateChange(isBreak: Boolean)

    fun onAccuracyRegister(type: HitObjectType, accuracy: Float)

    /**
     * Called for non-miss judgements on circles and slider heads, with the object's and cursor's screen-space
     * positions at the time of the hit.
     *
     * @param objectPosition The screen-space position of the hit circle that was judged.
     * @param cursorPosition The screen-space position of the cursor that produced the judgement.
     * @param objectRadius The screen-space radius of the hit circle that was judged.
     */
    fun onAimJudgement(objectPosition: PointF, cursorPosition: PointF, objectRadius: Float)

    /**
     * Called when the gameplay is seeked to a new position.
     */
    fun onSeek()

}
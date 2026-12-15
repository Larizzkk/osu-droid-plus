package com.osudroid.ui.v2.hud.elements

import com.osudroid.ui.v2.hud.HUDElement
import com.reco1l.andengine.Anchor
import com.reco1l.andengine.UIEngine
import com.reco1l.andengine.container.UIContainer
import com.reco1l.andengine.shape.UIBox
import com.reco1l.andengine.text.UIText
import com.reco1l.framework.math.Vec2
import org.anddev.andengine.engine.camera.Camera
import ru.nsu.ccfit.zuev.osu.game.GameHelper
import ru.nsu.ccfit.zuev.osu.game.GameScene
import ru.nsu.ccfit.zuev.osu.scoring.StatisticV2
import javax.microedition.khronos.opengles.GL10
import kotlin.math.roundToInt

/*
 * Native ports of the three key overlays from github.com/tosuapp/counters:
 *  - "KeyOverlay by HosizoraN": vertical rows, growing trail and a tap bar,
 *  - "BTMC Key Overlay by L1te": vertical rows, sliding notes and a lit key,
 *  - "KeyOverlay by cyperdark": vertical rows, shrinking press block and trail.
 *
 * Both touch pointers (m1, m2) are two rows stacked from top to bottom, the
 * same way the original counters stack their keys. Trails are pooled and clipped
 * to the track, and an off-screen element does no animation work.
 */

/** Text whose font is loaded on the first visible frame. */
class TosuLabel(
    val view: UIText,
    val x: Float,
    val y: Float,
    val size: Float,
    val family: String,
    val origin: Vec2 = Anchor.TopLeft,
) {
    private var loaded = false

    fun loadFont() {
        if (loaded) {
            return
        }
        loaded = true
        view.font = UIEngine.current.resources.getOrStoreFont(TOSU_FONT_BASE, family)
        val scale = size / TOSU_FONT_BASE
        view.setScale(scale)
        view.x = x - origin.x * view.width * (1f - scale)
        view.y = y - origin.y * view.height * (1f - scale)
    }
}

/**
 * Trail blocks for one key row. A press starts a block at the right edge of the
 * track; while pressed it grows to the left at [speed] px/s (or slides as a
 * fixed note when [grow] is false). After release the block keeps sliding left
 * and is clipped at the track edge, so nothing jumps back to the start.
 */
class KeyTrail(
    private val content: UIContainer,
    private val trackX: Float,
    private val trackY: Float,
    private val trackWidth: Float,
    private val trackHeight: Float,
    private val radius: Float,
    private val speed: Float,
    private val color: com.reco1l.framework.Color4,
    private val baseAlpha: Float = 1f,
    private val grow: Boolean = true,
) {
    private class Tile(val box: UIBox) {
        var x = 0f
        var width = 0f
        var active = false
    }

    private val tiles = ArrayList<Tile>()
    private val pool = ArrayList<Tile>()
    private var current: Tile? = null

    fun press() {
        val tile = if (pool.isNotEmpty()) {
            pool.removeAt(pool.size - 1)
        } else {
            val box = UIBox().apply {
                cornerRadius = radius
                this.color = color
                alpha = baseAlpha
                isVisible = false
            }
            content.attachChild(box)
            Tile(box)
        }

        tile.x = trackX + trackWidth
        tile.width = if (grow) 0f else trackWidth
        tile.active = true
        tile.box.color = color
        tile.box.alpha = baseAlpha
        tile.box.isVisible = true
        current = tile
        tiles += tile
    }

    fun release() {
        current?.active = false
        current = null
    }

    fun update(deltaTimeSec: Float) {
        if (tiles.isEmpty()) {
            return
        }

        val dx = speed * deltaTimeSec
        var i = 0

        while (i < tiles.size) {
            val tile = tiles[i]
            tile.x -= dx

            if (tile.active) {
                if (tile.x < trackX) {
                    tile.x = trackX
                    tile.width = trackWidth
                } else {
                    tile.width = (trackX + trackWidth - tile.x).coerceIn(0f, trackWidth)
                }
            }

            val left = maxOf(tile.x, trackX)
            val right = minOf(tile.x + tile.width, trackX + trackWidth)

            if (right <= left) {
                tile.box.isVisible = false
                tiles.removeAt(i)
                if (pool.size < MAX_POOL) {
                    pool += tile
                }
                continue
            }

            tile.box.x = left
            tile.box.y = trackY
            tile.box.width = right - left
            tile.box.height = trackHeight
            tile.box.isVisible = true
            i++
        }
    }

    fun reset() {
        for (tile in tiles) {
            tile.box.isVisible = false
            if (pool.size < MAX_POOL) {
                pool += tile
            }
        }
        tiles.clear()
        current = null
    }

    private companion object {
        const val MAX_POOL = 16
    }
}

abstract class TosuKeyOverlayElement(width: Float, height: Float) : HUDElement() {

    protected val content = UIContainer()

    private val labels = ArrayList<TosuLabel>()
    private val trails = ArrayList<KeyTrail>()
    private val binds = ArrayList<KeyBind>()
    private val keySim = TosuKeySimulator()

    private var fontsLoaded = false
    private var visibleOnScreen = true

    private inner class KeyBind(
        val key: String,
        val onPress: () -> Unit,
        val onRelease: () -> Unit,
    ) {
        var pressed = false
    }

    init {
        setSize(width, height)
        content.setSize(width, height)
        attachChild(content)
    }

    protected fun label(
        text: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        family: String,
        origin: Vec2 = Anchor.TopLeft,
    ): TosuLabel {
        val view = UIText().apply {
            this.text = text
            this.color = tosuColor(color)
            this.origin = origin
            this.x = x
            this.y = y
        }
        content.attachChild(view)
        return TosuLabel(view, x, y, size, family, origin).also { labels += it }
    }

    protected fun box(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int): UIBox {
        val box = UIBox().apply {
            this.color = tosuColor(color)
            width = w
            height = h
            cornerRadius = radius
            this.x = x
            this.y = y
        }
        content.attachChild(box)
        return box
    }

    protected fun trail(
        x: Float, y: Float, w: Float, h: Float, radius: Float,
        speed: Float, color: Int, alpha: Float = 1f, grow: Boolean = true,
    ): KeyTrail {
        val trail = KeyTrail(content, x, y, w, h, radius, speed, tosuColor(color), alpha, grow)
        trails += trail
        return trail
    }

    protected fun bind(key: String, onPress: () -> Unit, onRelease: () -> Unit) {
        binds += KeyBind(key, onPress, onRelease)
    }

    protected fun keyPressCount(key: String): Int = keySim.count(key)

    private fun applyBind(key: String, pressed: Boolean) {
        for (bind in binds) {
            if (bind.key == key && bind.pressed != pressed) {
                bind.pressed = pressed
                if (pressed) bind.onPress() else bind.onRelease()
            }
        }
    }

    override fun onKeyPress(cursorId: Int) {
        keySim.onKeyPress(cursorId)

        if (GameHelper.isAutoplay() || GameHelper.isRelax()) {
            return
        }
        when (cursorId) {
            0 -> applyBind("m1", true)
            1 -> applyBind("m2", true)
        }
    }

    override fun onKeyRelease(cursorId: Int) {
        keySim.onKeyRelease(cursorId)

        if (GameHelper.isAutoplay() || GameHelper.isRelax()) {
            return
        }
        when (cursorId) {
            0 -> applyBind("m1", false)
            1 -> applyBind("m2", false)
        }
    }

    override fun onDraw(gl: GL10, camera: Camera) {
        visibleOnScreen = isVisible && !isCulled(camera) && alpha > 0.001f
        super.onDraw(gl, camera)
    }

    override fun onNoteHit(statistics: StatisticV2) {
        keySim.onNoteHit()
    }

    override fun onKeyHoldStart() {
        keySim.onKeyHoldStart()
    }

    override fun onKeyHoldEnd() {
        keySim.onKeyHoldEnd()
    }

    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        keySim.update(game)

        if (!visibleOnScreen) {
            return
        }

        if (!fontsLoaded) {
            fontsLoaded = true
            labels.forEach(TosuLabel::loadFont)
        }

        for (bind in binds) {
            applyBind(bind.key, keySim.isDown(bind.key))
        }

        onKeysUpdate(game, secondsElapsed)
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        if (visibleOnScreen) {
            for (trail in trails) {
                trail.update(deltaTimeSec)
            }
            onFrame(deltaTimeSec)
        }
        super.onManagedUpdate(deltaTimeSec)
    }

    override fun onSeek() {
        keySim.reset()
        trails.forEach(KeyTrail::reset)
        binds.forEach { it.pressed = false }
        onRowsReset()
    }

    protected open fun onKeysUpdate(game: GameScene, secondsElapsed: Float) {}
    protected open fun onFrame(deltaTimeSec: Float) {}
    protected open fun onRowsReset() {}
}

/** tosu "KeyOverlay by HosizoraN" (two rows: K1, K2). */
class HUDTosuKeyOverlayHosizoran : TosuKeyOverlayElement(350f, 120f) {

    private val keys = arrayOf("m1", "m2")
    private val keyNames = arrayOf("K1", "K2")
    private val countLabels = ArrayList<TosuLabel>()

    init {
        val idle = 0xFF686868.toInt()
        val tapColor = 0xFFFFFFFF.toInt()

        for ((index, key) in keys.withIndex()) {
            val y = index * 60f
            val trail = trail(10f, y + 10f, 280f, 40f, 5f, 300f, idle, alpha = 0.5f)
            val tap = box(282f, y + 10f, 8f, 40f, 5f, idle)

            countLabels += label(
                "", 272f, y + 18f, 20f, TOSU_T_WHITE, TOSU_FONT_MONTSERRAT_REGULAR, Anchor.TopRight,
            )
            label(
                keyNames[index], 300f, y + 18f, 20f, TOSU_T_WHITE, TOSU_FONT_MONTSERRAT_REGULAR,
            )

            bind(
                key,
                onPress = {
                    trail.press()
                    tap.color = tosuColor(tapColor)
                },
                onRelease = {
                    trail.release()
                    tap.color = tosuColor(idle)
                },
            )
        }
    }

    override fun onKeysUpdate(game: GameScene, secondsElapsed: Float) {
        for ((index, key) in keys.withIndex()) {
            val count = keyPressCount(key)
            val text = if (count > 0) count.toString() else ""
            val view = countLabels[index].view
            if (view.text != text) {
                view.text = text
            }
        }
    }

    override fun onRowsReset() {
        countLabels.forEach { it.view.text = "" }
    }
}

/** tosu "BTMC Key Overlay by L1te" (two rows: K1, K2). */
class HUDTosuBtmcKeyOverlay : TosuKeyOverlayElement(520f, 120f) {

    private val keys = arrayOf("m1", "m2")
    private val keyNames = arrayOf("K1", "K2")
    private val counterLabels = ArrayList<TosuLabel>()
    private val bpmLabels = ArrayList<TosuLabel>()
    private val activeBars = ArrayList<UIBox>()
    private val activeAmount = FloatArray(2)
    private val pressedFlags = BooleanArray(2)
    private val pressTimes = FloatArray(2) { -1f }
    private val bpmValues = IntArray(2)
    private val bpmResetAt = FloatArray(2) { -1f }

    private var elapsed = 0f

    init {
        for ((index, key) in keys.withIndex()) {
            val y = index * 60f

            val trail = trail(0f, y, 400f, 50f, 5f, 400f, 0xFF4C4C4C.toInt(), grow = false)

            // Blue key bar with a dashed-looking outline and the yellow lit overlay.
            box(407f, y - 1f, 12f, 52f, 6f, 0xFF254982.toInt())
            box(409f, y + 1f, 8f, 48f, 4f, 0xFF16305A.toInt())
            val lit = box(409f, y + 1f, 8f, 48f, 4f, 0xFFF3F589.toInt())
            lit.alpha = 0f
            activeBars += lit

            counterLabels += label(
                keyNames[index], 426f, y + 4f, 18f, TOSU_T_WHITE, TOSU_FONT_BALOO,
            )
            bpmLabels += label(
                "0bpm", 426f, y + 28f, 15f, TOSU_T_SOFT, TOSU_FONT_BALOO,
            )

            bind(
                key,
                onPress = {
                    pressedFlags[index] = true
                    trail.press()

                    val last = pressTimes[index]
                    if (last >= 0f) {
                        val dt = elapsed - last
                        if (dt > 0.02f) {
                            bpmValues[index] = (30f / dt).roundToInt()
                            bpmResetAt[index] = elapsed + 1f
                        }
                    }
                    pressTimes[index] = elapsed

                    val count = keyPressCount(key)
                    val text = if (count > 0) count.toString() else keyNames[index]
                    if (counterLabels[index].view.text != text) {
                        counterLabels[index].view.text = text
                    }
                },
                onRelease = {
                    pressedFlags[index] = false
                    trail.release()
                },
            )
        }
    }

    override fun onKeysUpdate(game: GameScene, secondsElapsed: Float) {
        elapsed = game.elapsedTime

        for ((index, key) in keys.withIndex()) {
            val count = keyPressCount(key)
            val text = if (count > 0) count.toString() else keyNames[index]
            if (counterLabels[index].view.text != text) {
                counterLabels[index].view.text = text
            }

            if (bpmResetAt[index] > 0f && elapsed > bpmResetAt[index]) {
                bpmResetAt[index] = -1f
                bpmValues[index] = 0
            }
            val bpmText = "${bpmValues[index]}bpm"
            if (bpmLabels[index].view.text != bpmText) {
                bpmLabels[index].view.text = bpmText
            }
        }
    }

    override fun onFrame(deltaTimeSec: Float) {
        val step = (deltaTimeSec / 0.1f).coerceIn(0f, 1f)

        for (i in activeBars.indices) {
            val target = if (pressedFlags[i]) 1f else 0f
            val current = activeAmount[i]
            if (current == target) {
                continue
            }

            val next = current + (target - current) * step
            activeAmount[i] = next

            val bar = activeBars[i]
            val baseY = (i * 60f) + 1f
            bar.alpha = next
            // The lit key shrinks to 70% height, centred, like the CSS .active rule.
            bar.height = 48f * (1f - 0.3f * next)
            bar.y = baseY + 48f * 0.3f * next / 2f
        }
    }

    override fun onRowsReset() {
        counterLabels.forEachIndexed { index, label ->
            label.view.text = keyNames[index]
            bpmLabels[index].view.text = "0bpm"
        }
        bpmValues.fill(0)
        bpmResetAt.fill(-1f)
        pressTimes.fill(-1f)
    }
}

/** tosu "KeyOverlay by cyperdark" (two rows, without key letters). */
class HUDTosuKeyOverlay : TosuKeyOverlayElement(470f, 128f) {

    private val keys = arrayOf("m1", "m2")
    private val countLabels = ArrayList<TosuLabel>()
    private val pressBlocks = ArrayList<UIBox>()
    private val pressAmount = FloatArray(2)
    private val pressedFlags = BooleanArray(2)

    init {
        // Defaults from the counter settings: k1PressColor/k1PressedColor/k1TextColor
        // (K1 maps to the first touch) and the k2 colours for the second touch.
        val pressColors = intArrayOf(0xFF67B0FE.toInt(), 0xFF55DD82.toInt())
        val pressedColors = intArrayOf(0xFFFFFFFF.toInt(), 0xFFE0FFEB.toInt())
        val textColors = intArrayOf(0xFFA8D2FF.toInt(), 0xFF86FEAE.toInt())

        for ((index, key) in keys.withIndex()) {
            val y = index * 64f

            val trail = trail(0f, y + 12f, 310f, 40f, 4f, 300f, pressColors[index], alpha = 0.85f)
            val block = box(318f, y + 12f, 40f, 40f, 4f, pressColors[index])
            pressBlocks += block

            countLabels += label(
                "", 306f, y + 18f, 22f, textColors[index], TOSU_FONT_ROBOTO, Anchor.TopRight,
            )

            bind(
                key,
                onPress = {
                    pressedFlags[index] = true
                    block.color = tosuColor(pressedColors[index])
                    trail.press()
                },
                onRelease = {
                    pressedFlags[index] = false
                    block.color = tosuColor(pressColors[index])
                    trail.release()
                },
            )
        }
    }

    override fun onKeysUpdate(game: GameScene, secondsElapsed: Float) {
        for ((index, key) in keys.withIndex()) {
            val count = keyPressCount(key)

            // The counter hides a key that was not pressed yet, like .keys.hidden.
            val block = pressBlocks[index]
            val trailVisible = count > 0 || pressedFlags[index]
            block.alpha = if (trailVisible) 1f else 0.35f

            val text = if (count > 0) count.toString() else ""
            val view = countLabels[index].view
            if (view.text != text) {
                view.text = text
            }
        }
    }

    override fun onFrame(deltaTimeSec: Float) {
        val step = (deltaTimeSec / 0.1f).coerceIn(0f, 1f)

        for (i in pressBlocks.indices) {
            val target = if (pressedFlags[i]) 1f else 0f
            val current = pressAmount[i]
            if (current == target) {
                continue
            }

            val next = current + (target - current) * step
            pressAmount[i] = next

            val block = pressBlocks[i]
            val baseY = (i * 64f) + 12f
            // CSS: .press.active { transform: translate(-50%, -50%) scale(1, 0.6) }
            block.height = 40f * (1f - 0.4f * next)
            block.y = baseY + 40f * 0.4f * next / 2f
        }
    }

    override fun onRowsReset() {
        countLabels.forEach { it.view.text = "" }
        pressAmount.fill(0f)
    }
}

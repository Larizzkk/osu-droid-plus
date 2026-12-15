package com.osudroid.ui.v2.hud.elements

import com.edlplan.framework.easing.Easing
import com.osudroid.ui.v2.hud.HUDElement
import com.reco1l.andengine.Anchor
import com.reco1l.andengine.UIEngine
import com.reco1l.andengine.component.InvalidationFlag
import com.reco1l.andengine.container.Orientation
import com.reco1l.andengine.container.UIContainer
import com.reco1l.andengine.container.UILinearContainer
import com.reco1l.andengine.shape.UIBox
import com.reco1l.andengine.text.UIText
import com.reco1l.framework.Color4
import com.rian.framework.RollingDoubleCounter
import org.anddev.andengine.engine.camera.Camera
import ru.nsu.ccfit.zuev.osu.game.GameScene
import java.util.Locale
import javax.microedition.khronos.opengles.GL10

/*
 * Native ports of the "InGame" overlays from the official tosu counter
 * repository (github.com/tosuapp/counters, folders "InGame1/2/3 by Dartandr").
 *
 * The layout, colours, font (MPLUS Rounded 1c ExtraBold) and the animations are
 * taken from their index.html / index.css / index.js:
 *  - CountUp 0.5s on the pp and hit numbers -> RollingDoubleCounter(0.5s),
 *  - 300ms width transition of the progress bar,
 *  - 300ms opacity transition of the "if FC" panel,
 *  - 300ms slide-in of InGame1 while gameplay is running.
 */

private const val TOSU_FONT_FILE = "tosu-mplus-rounded-extrabold.ttf"

private val TOSU_WHITE = Color4(0xFFFFFFFF)
private val TOSU_PP_LABEL = Color4(0xFF582A7D)
private val TOSU_PANEL = Color4(0xFF0D0D0D)
private val TOSU_PROGRESS_BACKGROUND = Color4(0xFF272727)
private val TOSU_GREEN = Color4(0xFF2A7D3D)
private val TOSU_BLUE = Color4(0xFF2A377D)
private val TOSU_RED = Color4(0xFF7D2A2A)
private val TOSU_GREY = Color4(0xFF999999)

abstract class TosuCounterElement(canvasWidth: Float, canvasHeight: Float) : HUDElement() {

    /** True while the element is drawn; off-screen elements skip all update work. */
    protected var visibleOnScreen = true

    init {
        setSize(canvasWidth, canvasHeight)
    }

    override fun onDraw(gl: GL10, camera: Camera) {
        visibleOnScreen = isVisible && !isCulled(camera) && alpha > 0.001f
        super.onDraw(gl, camera)
    }

    protected fun font(size: Float) = UIEngine.current.resources.getOrStoreFont(size, TOSU_FONT_FILE)

    protected fun text(value: String, size: Float, color: Color4) = UIText().apply {
        font = font(size)
        text = value
        this.color = color
    }

    protected fun box(width: Float, height: Float, radius: Float, color: Color4) = UIBox().apply {
        this.color = color
        this.width = width
        this.height = height
        cornerRadius = radius
    }

    /** Rolling number with the tosu CountUp behaviour. */
    protected fun rollingCounter() = RollingDoubleCounter(0.0).apply {
        rollingDuration = 0.5f
        rollingEasing = Easing.OutQuad
    }

    /** A white pp number followed by the purple "pp" label. */
    protected inner class PpText(size: Float) : UILinearContainer() {

        val number = text("0", size, TOSU_WHITE)

        init {
            orientation = Orientation.Horizontal
            spacing = 0f
            attachChild(number)
            attachChild(text("pp", size, TOSU_PP_LABEL))
        }

        fun setValue(value: Double) {
            val rendered = String.format(Locale.US, "%.0f", value)
            if (number.text != rendered) {
                number.text = rendered
                invalidate(InvalidationFlag.Content)
            }
        }
    }

    /** One hit counter with the small coloured underline from the overlays. */
    protected inner class HitCell(width: Float, size: Float, color: Color4) : UIContainer() {

        val number = text("0", size, TOSU_WHITE)

        private val underline = box(8f, 4f, 2f, color)

        init {
            setSize(width, size)
            number.anchor = Anchor.TopCenter
            number.origin = Anchor.TopCenter
            attachChild(number)

            underline.anchor = Anchor.TopCenter
            underline.origin = Anchor.TopCenter
            underline.y = size
            attachChild(underline)

            setSize(width, size + 8f)
        }

        fun setValue(value: Int) {
            val rendered = value.toString()
            if (number.text != rendered) {
                number.text = rendered
            }
        }
    }

    /** Floating "if FC" panel. It auto-sizes to its content, like the CSS box. */
    protected inner class FcPanel(size: Float) : UIContainer() {

        private val backgroundBox = box(0f, 0f, 10f, TOSU_PANEL)

        private val row = UILinearContainer().apply {
            orientation = Orientation.Horizontal
            spacing = 0f
        }

        private val number = text("0", size, TOSU_WHITE)

        init {
            row.attachChild(number)
            row.attachChild(text("pp", size, TOSU_PP_LABEL))

            attachChild(backgroundBox)
            attachChild(row)

            origin = Anchor.TopCenter
        }

        fun setValue(value: Double) {
            val rendered = String.format(Locale.US, "%.0f", value)
            if (number.text != rendered) {
                number.text = rendered
                row.invalidate(InvalidationFlag.Content)
                invalidate(InvalidationFlag.Content)
            }
        }

        private var cachedWidth = -1f
        private var cachedHeight = -1f

        override fun onManagedUpdate(deltaTimeSec: Float) {
            val width = row.width + 10f
            val height = row.height + 10f

            if (width != cachedWidth || height != cachedHeight) {
                cachedWidth = width
                cachedHeight = height
                backgroundBox.width = width
                backgroundBox.height = height
                row.x = 5f
                row.y = 5f

                if (this.width != width || this.height != height) {
                    setSize(width, height)
                }
            }

            super.onManagedUpdate(deltaTimeSec)
        }
    }

    protected fun safePp(value: Double) = if (value.isNaN() || value.isInfinite()) 0.0 else value
}


/**
 * Port of "InGame1 by Dartandr" (275x136): pp, 100/50/miss counters and an
 * always visible "if FC" panel. The whole block slides in while playing.
 */
class HUDTosuInGame1 : TosuCounterElement(275f, 136f) {

    override val name = "tosu InGame1"

    private val ppCounter = rollingCounter()
    private val hit100Counter = rollingCounter()
    private val hit50Counter = rollingCounter()
    private val missCounter = rollingCounter()

    private val wrapper = UIContainer().apply { setSize(275f, 136f) }

    private val base = box(226f, 108f, 12f, TOSU_PANEL).apply {
        x = 0f
        y = 25f
    }

    private val pp = PpText(30f).apply {
        origin = Anchor.TopCenter
        x = 113f
        y = 27f
    }

    private val hit100 = HitCell(226f / 3f, 30f, TOSU_GREEN).apply { x = 0f; y = 63f }
    private val hit50 = HitCell(226f / 3f, 30f, TOSU_BLUE).apply { x = 226f / 3f; y = 63f }
    private val miss = HitCell(226f / 3f, 30f, TOSU_RED).apply { x = 226f / 3f * 2f; y = 63f }

    private val fc = FcPanel(18f).apply {
        x = 226f
        y = 10f
    }

    private var hasSlidIn = false
    private var fcValue = 0.0

    init {
        wrapper.attachChild(base)
        wrapper.attachChild(pp)
        wrapper.attachChild(hit100)
        wrapper.attachChild(hit50)
        wrapper.attachChild(miss)
        wrapper.attachChild(fc)
        attachChild(wrapper)

        fc.alpha = 1f
        onContentChanged()
    }

    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        if (!visibleOnScreen) {
            return
        }

        ppCounter.targetValue = safePp(game.stat.pp)
        hit100Counter.targetValue = game.stat.hit100.toDouble()
        hit50Counter.targetValue = game.stat.hit50.toDouble()
        missCounter.targetValue = game.stat.misses.toDouble()
        fcValue = safePp(game.stat.ppIfFC).takeIf { it > 0 } ?: safePp(game.stat.pp)

        if (!hasSlidIn) {
            hasSlidIn = true
            wrapper.x = -275f * 1.1f
            wrapper.moveTo(0f, wrapper.y, 0.3f, Easing.InOutQuad)
        }
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        if (visibleOnScreen) {
            ppCounter.onUpdate(deltaTimeSec)
            hit100Counter.onUpdate(deltaTimeSec)
            hit50Counter.onUpdate(deltaTimeSec)
            missCounter.onUpdate(deltaTimeSec)

            pp.setValue(ppCounter.currentValue)
            hit100.setValue(hit100Counter.currentValue.toInt())
            hit50.setValue(hit50Counter.currentValue.toInt())
            miss.setValue(missCounter.currentValue.toInt())
            fc.setValue(fcValue)
        }

        super.onManagedUpdate(deltaTimeSec)
    }
}


/**
 * Port of "InGame2 by Dartandr" (380x100): pp on the right, a thin progress bar
 * and four hit counters (100, 50, miss, slider breaks) with coloured underlines.
 */
class HUDTosuInGame2 : TosuCounterElement(380f, 100f) {

    override val name = "tosu InGame2"

    private val ppCounter = rollingCounter()
    private val hit100Counter = rollingCounter()
    private val hit50Counter = rollingCounter()
    private val missCounter = rollingCounter()
    private val breakCounter = rollingCounter()

    private val progressFill = box(0f, 4f, 2f, TOSU_PP_LABEL).apply {
        x = 10f
        y = 40f
    }

    private val pp = PpText(30f).apply {
        origin = Anchor.CenterRight
        x = 325f
        y = 61f
    }

    private val hit100 = HitCell(47f, 20f, TOSU_GREEN).apply { x = 10f; y = 59f }
    private val hit50 = HitCell(47f, 20f, TOSU_BLUE).apply { x = 57f; y = 59f }
    private val miss = HitCell(47f, 20f, TOSU_RED).apply { x = 104f; y = 59f }
    private val breaks = HitCell(47f, 20f, TOSU_GREY).apply { x = 151f; y = 59f }

    private val fc = FcPanel(18f).apply {
        x = 325f
        y = 10f
    }

    private var lastGame: GameScene? = null
    private var progress = 0f
    private var fcVisible = false
    private var fcValue = 0.0

    init {
        attachChild(box(335f, 72f, 10f, TOSU_PANEL).apply { x = 0f; y = 25f })
        attachChild(box(188f, 4f, 2f, TOSU_PROGRESS_BACKGROUND).apply { x = 10f; y = 40f })
        attachChild(progressFill)

        attachChild(pp)
        attachChild(hit100)
        attachChild(hit50)
        attachChild(miss)
        attachChild(breaks)
        attachChild(fc)

        fc.alpha = 0f
        onContentChanged()
    }

    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        if (!visibleOnScreen) {
            return
        }

        lastGame = game

        ppCounter.targetValue = safePp(game.stat.pp)
        hit100Counter.targetValue = game.stat.hit100.toDouble()
        hit50Counter.targetValue = game.stat.hit50.toDouble()
        missCounter.targetValue = game.stat.misses.toDouble()
        breakCounter.targetValue = game.stat.sliderBreaks.toDouble()
        fcValue = safePp(game.stat.ppIfFC).takeIf { it > 0 } ?: safePp(game.stat.pp)

        val showFc = game.stat.misses > 0
        if (showFc != fcVisible) {
            fcVisible = showFc
            fc.fadeTo(if (showFc) 1f else 0f, 0.3f)
        }
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        if (visibleOnScreen) {
            ppCounter.onUpdate(deltaTimeSec)
            hit100Counter.onUpdate(deltaTimeSec)
            hit50Counter.onUpdate(deltaTimeSec)
            missCounter.onUpdate(deltaTimeSec)
            breakCounter.onUpdate(deltaTimeSec)

            pp.setValue(ppCounter.currentValue)
            hit100.setValue(hit100Counter.currentValue.toInt())
            hit50.setValue(hit50Counter.currentValue.toInt())
            miss.setValue(missCounter.currentValue.toInt())
            breaks.setValue(breakCounter.currentValue.toInt())
            fc.setValue(fcValue)

            val game = lastGame
            val total = game?.playableBeatmap?.duration ?: 0
            val target = if (total > 0) {
                (game!!.elapsedTime * 1000.0 / total).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
            progress += (target - progress) * (deltaTimeSec / 0.3f).coerceIn(0f, 1f)
            progressFill.width = 188f * progress
        }

        super.onManagedUpdate(deltaTimeSec)
    }
}


/**
 * Port of "InGame3 by Dartandr" (190x100): only the pp number with the "if FC"
 * panel underneath.
 */
class HUDTosuInGame3 : TosuCounterElement(190f, 100f) {

    override val name = "tosu InGame3"

    private val ppCounter = rollingCounter()

    private val base = box(0f, 0f, 10f, TOSU_PANEL).apply {
        x = 0f
        y = 0f
    }

    private val pp = PpText(30f).apply {
        x = 10f
        y = 5f
    }

    private val fc = FcPanel(18f).apply {
        x = 110f
        y = 35f
    }

    private var fcVisible = false
    private var fcValue = 0.0

    init {
        attachChild(base)
        attachChild(pp)
        attachChild(fc)

        fc.alpha = 0f
        onContentChanged()
    }

    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        if (!visibleOnScreen) {
            return
        }

        ppCounter.targetValue = safePp(game.stat.pp)
        fcValue = safePp(game.stat.ppIfFC).takeIf { it > 0 } ?: safePp(game.stat.pp)

        val showFc = game.stat.misses > 0
        if (showFc != fcVisible) {
            fcVisible = showFc
            fc.fadeTo(if (showFc) 1f else 0f, 0.3f)
        }
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        if (visibleOnScreen) {
            ppCounter.onUpdate(deltaTimeSec)
            pp.setValue(ppCounter.currentValue)
            fc.setValue(fcValue)

            val width = pp.width + 20f
            val height = pp.height + 10f
            if (base.width != width || base.height != height) {
                base.width = width
                base.height = height
            }
        }

        super.onManagedUpdate(deltaTimeSec)
    }
}

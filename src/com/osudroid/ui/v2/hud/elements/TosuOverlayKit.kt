package com.osudroid.ui.v2.hud.elements

import com.edlplan.framework.easing.Easing
import com.osudroid.ui.v2.hud.HUDElement
import com.reco1l.andengine.Anchor
import com.reco1l.andengine.UIEngine
import com.reco1l.andengine.component.InvalidationFlag
import com.reco1l.andengine.container.UIContainer
import com.reco1l.andengine.shape.UIBox
import com.reco1l.andengine.sprite.ScaleType
import com.reco1l.andengine.sprite.UIShapedSprite
import com.reco1l.andengine.sprite.UISprite
import com.reco1l.andengine.text.UIText
import com.reco1l.framework.Color4
import com.reco1l.framework.math.Vec2
import com.rian.framework.RollingDoubleCounter
import ru.nsu.ccfit.zuev.osu.game.GameHelper
import ru.nsu.ccfit.zuev.osu.game.GameScene
import ru.nsu.ccfit.zuev.osu.scoring.StatisticV2
import java.util.Locale

/*
 * Shared native renderer for the tosu counter overlays.
 *
 * Every overlay is described by a [TosuSpec]: a canvas size (the Resolution
 * field of the counter's metadata.txt) and a list of boxes, texts and bars.
 * The numbers use the same CountUp behaviour as the web counters
 * (0.5s OutQuad roll) and the whole block fades in with the 300ms
 * cubic-bezier(0.19, 1, 0.22, 1) / translateY(15px) transition that the
 * tosu templates use when playback starts.
 */

internal const val TOSU_FONT_MPLUS = "tosu-mplus-rounded-extrabold.ttf"
internal const val TOSU_FONT_MONTSERRAT = "tosu-montserrat-bold.ttf"
internal const val TOSU_FONT_MONTSERRAT_REGULAR = "tosu-montserrat.ttf"
internal const val TOSU_FONT_MONO = "tosu-roboto-mono.ttf"
internal const val TOSU_FONT_ROBOTO = "tosu-roboto.ttf"
internal const val TOSU_FONT_COMFORTAA = "tosu-comfortaa.ttf"
internal const val TOSU_FONT_CABIN = "tosu-cabin-bold.ttf"
internal const val TOSU_FONT_BALOO = "tosu-baloo-bold.ttf"
internal const val TOSU_FONT_POPPINS = "tosu-poppins-bold.ttf"
internal const val TOSU_FONT_CHEWY = "tosu-chewy.ttf"
internal const val TOSU_FONT_DIE_GROTESK = "tosu-die-grotesk.ttf"
internal const val TOSU_FONT_OVERPAAS = "tosu-overpass-mono.ttf"
internal const val TOSU_FONT_GOLDMAN = "tosu-goldman-bold.ttf"
internal const val TOSU_FONT_RUBIK = "tosu-rubik-semibold.ttf"
internal const val TOSU_FONT_JUNEGULL = "tosu-junegull.ttf"
internal const val TOSU_FONT_GOTHIC = "tosu-gothic-rd.ttf"
internal const val TOSU_FONT_LETTERS = "tosu-letters-learners.ttf"
internal const val TOSU_FONT_NUNITO = "nunito-medium.ttf"
internal const val TOSU_FONT_ICON = "fa-solid.otf"

/** Size at which every overlay font is rasterised; text nodes scale from it. */
internal const val TOSU_FONT_BASE = 32f

internal fun tosuColor(argb: Int) = Color4(argb)

internal val TOSU_T_BLACK = 0xCC000000.toInt()
internal val TOSU_T_PANEL = 0xE60D0D0D.toInt()
internal val TOSU_T_WHITE = 0xFFFFFFFF.toInt()
internal val TOSU_T_GREY = 0xFF999999.toInt()
internal val TOSU_T_SOFT = 0xFFB0B0B0.toInt()
internal val TOSU_T_GREEN = 0xFF7DFF7D.toInt()
internal val TOSU_T_BLUE = 0xFF7D7DFF.toInt()
internal val TOSU_T_RED = 0xFFFF7D7D.toInt()
internal val TOSU_T_MAPBG = 0xFF47536D.toInt()

/** Which live value a text/bar node shows. */
enum class TosuStat {
    PP, ACC, COMBO, MAX_COMBO, SCORE, RANK, H300, H100, H50, MISS, SB,
    UR, BPM, STARS, AR, CS, OD, HP, PROGRESS, TIME, TITLE, ARTIST, DIFF,
    CREATOR, MODS, PLAYER, OBJECTS, HIT300K, HIT100K, PP_FC, PLAYER_INITIAL,
    KEY1, KEY2
}

enum class TosuKind { BOX, TEXT, BAR, IMAGE, KEY }

/** Image sources for [TosuKind.IMAGE] nodes. */
enum class TosuImage { BEATMAP_BG, AVATAR }

class TosuNode(
    val kind: TosuKind,
    val x: Float,
    val y: Float,
    val width: Float = 0f,
    val height: Float = 0f,
    val radius: Float = 0f,
    val color: Color4 = tosuColor(0xFFFFFFFF.toInt()),
    val fillColor: Color4 = tosuColor(0xFFFFFFFF.toInt()),
    val size: Float = 20f,
    val font: String = TOSU_FONT_MPLUS,
    val anchor: Vec2 = Anchor.TopLeft,
    val origin: Vec2 = Anchor.TopLeft,
    val literal: String? = null,
    val stat: TosuStat? = null,
    val prefix: String = "",
    val suffix: String = "",
    val decimals: Int = 0,
    val animate: Boolean = false,
    val image: TosuImage? = null,
    val key: String? = null,
)

/** Builder for one overlay layout. Coordinates are CSS pixels of the overlay. */
class TosuSpec(val width: Float, val height: Float) {

    val nodes = mutableListOf<TosuNode>()

    fun box(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int) {
        nodes += TosuNode(TosuKind.BOX, x, y, w, h, radius, tosuColor(color))
    }

    fun text(
        x: Float, y: Float, size: Float, color: Int, value: String,
        font: String = TOSU_FONT_MPLUS, origin: Vec2 = Anchor.TopLeft,
    ) {
        nodes += TosuNode(TosuKind.TEXT, x, y, size = size, color = tosuColor(color),
            font = font, origin = origin, literal = value)
    }

    fun num(
        x: Float, y: Float, size: Float, color: Int, stat: TosuStat,
        prefix: String = "", suffix: String = "", decimals: Int = 0,
        font: String = TOSU_FONT_MPLUS, origin: Vec2 = Anchor.TopLeft,
        animate: Boolean = true,
    ) {
        nodes += TosuNode(TosuKind.TEXT, x, y, size = size, color = tosuColor(color),
            font = font, origin = origin, stat = stat, prefix = prefix,
            suffix = suffix, decimals = decimals, animate = animate)
    }

    fun bar(
        x: Float, y: Float, w: Float, h: Float, radius: Float,
        background: Int, fill: Int, stat: TosuStat = TosuStat.PROGRESS,
    ) {
        nodes += TosuNode(TosuKind.BAR, x, y, w, h, radius, tosuColor(background),
            fillColor = tosuColor(fill), stat = stat)
    }

    /**
     * The beatmap background as an image. It is fetched when gameplay starts,
     * so the element can be built by the HUD editor without a running map.
     */
    fun image(x: Float, y: Float, w: Float, h: Float, radius: Float = 0f) {
        nodes += TosuNode(TosuKind.IMAGE, x, y, w, h, radius, image = TosuImage.BEATMAP_BG)
    }

    /**
     * A vertical or horizontal linear gradient, drawn as thin solid slices.
     * [from] is the start colour, [to] the end colour.
     */
    fun gradient(
        x: Float, y: Float, w: Float, h: Float, radius: Float,
        from: Int, to: Int, vertical: Boolean = true, steps: Int = 10,
    ) {
        val count = steps.coerceAtLeast(2)
        for (i in 0 until count) {
            val t = i / (count - 1f)
            val sliceWidth = if (vertical) w else w / count
            val sliceHeight = if (vertical) h / count else h
            box(
                if (vertical) x else x + w / count * i,
                if (vertical) y + h / count * i else y,
                sliceWidth,
                sliceHeight,
                if (i == 0 || i == count - 1) radius else 0f,
                mixColor(from, to, t),
            )
        }
    }

    /** A soft drop shadow, drawn as a stack of translucent rounded boxes. */
    fun shadow(
        x: Float, y: Float, w: Float, h: Float, radius: Float,
        color: Int = 0x000000, spread: Float = 8f, steps: Int = 3,
    ) {
        val count = steps.coerceAtLeast(1)
        for (i in count downTo 1) {
            val grow = spread * i / count
            val alpha = ((i.toFloat() / count) * 0.10f * 255f).toInt()
            box(
                x - grow, y - grow + spread * 0.4f, w + grow * 2f, h + grow * 2f,
                radius + grow, (alpha shl 24) or (color and 0xFFFFFF),
            )
        }
    }

    /**
     * The profile avatar of the player. The first letter of the name is drawn
     * underneath as a fallback for offline play or before the image loads.
     */
    fun avatar(x: Float, y: Float, size: Float, radius: Float = size / 2f) {
        box(x, y, size, size, radius, 0x33FFFFFF.toInt())
        num(x + size / 2f, y + size * 0.22f, size * 0.5f, 0xFFFFFFFF.toInt(), TosuStat.PLAYER_INITIAL,
            font = TOSU_FONT_NUNITO, origin = Anchor.TopCenter, animate = false)
        nodes += TosuNode(TosuKind.IMAGE, x, y, size, size, radius, image = TosuImage.AVATAR)
    }

    /** A Font Awesome glyph, drawn with the bundled fa-solid font. */
    fun icon(
        x: Float, y: Float, size: Float, color: Int, code: Int,
        origin: Vec2 = Anchor.TopLeft,
    ) {
        nodes += TosuNode(TosuKind.TEXT, x, y, size = size, color = tosuColor(color),
            font = TOSU_FONT_ICON, origin = origin, literal = code.toChar().toString())
    }

    /** A key bar that fills while the touch pointer is held. [key] is "m1" or "m2". */
    fun key(
        x: Float, y: Float, w: Float, h: Float, radius: Float,
        key: String, active: Int, idle: Int,
    ) {
        nodes += TosuNode(TosuKind.KEY, x, y, w, h, radius, tosuColor(idle),
            fillColor = tosuColor(active), key = key)
    }

    /**
     * Visual bounds of the whole overlay. The HUD editor uses the element size
     * as the selection box, so it must cover the drawing and nothing more.
     */
    fun contentBounds(): FloatArray {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        for (node in nodes) {
            val width = if (node.kind == TosuKind.TEXT) estimateTextWidth(node) else node.width
            val height = if (node.kind == TosuKind.TEXT) node.size * 1.25f else node.height

            val left = node.x - node.origin.x * width
            val top = node.y - node.origin.y * height

            minX = minOf(minX, left)
            minY = minOf(minY, top)
            maxX = maxOf(maxX, left + width)
            maxY = maxOf(maxY, top + height)
        }

        if (minX > maxX) {
            return floatArrayOf(0f, 0f, 1f, 1f)
        }

        return floatArrayOf(minX, minY, maxX, maxY)
    }

    private fun estimateTextWidth(node: TosuNode): Float {
        val length = node.literal?.length
            ?: (node.prefix.length + node.suffix.length + 4)
        return length * node.size * 0.62f
    }

    private fun mixColor(from: Int, to: Int, t: Float): Int {
        val a = (from ushr 24 and 0xFF) + (((to ushr 24 and 0xFF) - (from ushr 24 and 0xFF)) * t).toInt()
        val r = (from ushr 16 and 0xFF) + (((to ushr 16 and 0xFF) - (from ushr 16 and 0xFF)) * t).toInt()
        val g = (from ushr 8 and 0xFF) + (((to ushr 8 and 0xFF) - (from ushr 8 and 0xFF)) * t).toInt()
        val b = (from and 0xFF) + (((to and 0xFF) - (from and 0xFF)) * t).toInt()
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}

/**
 * Press/count source for the tosu key nodes and key overlays.
 *
 * Real touches are used in normal play and under Autopilot (the player still
 * taps). Autoplay and Relax never produce real key presses, so presses are
 * synthesized from judgements and slider/spinner holds, exactly like
 * [HUDKeyCounter] does for the main key overlay.
 */
internal class TosuKeySimulator {
    private val pressed = BooleanArray(2)
    private val presses = IntArray(2)
    private val releaseAt = FloatArray(2) { Float.NaN }
    private var heldKey = -1
    private var holdReleaseAt = Float.NaN
    private var toggle = false
    private var lastPressAt = Float.NEGATIVE_INFINITY
    private var gameplayTime = 0f

    private val simulated
        get() = GameHelper.isAutoplay() || GameHelper.isRelax()

    fun update(game: GameScene) {
        gameplayTime = game.elapsedTime

        if (!simulated) {
            return
        }

        if (heldKey >= 0 && !holdReleaseAt.isNaN() && gameplayTime >= holdReleaseAt) {
            pressed[heldKey] = false
            heldKey = -1
            holdReleaseAt = Float.NaN
        }

        for (i in 0 until 2) {
            if (!releaseAt[i].isNaN() && gameplayTime >= releaseAt[i]) {
                pressed[i] = false
                releaseAt[i] = Float.NaN
            }
        }
    }

    fun onNoteHit() {
        if (!simulated || heldKey >= 0) {
            return
        }
        if (gameplayTime - lastPressAt < MIN_PRESS_INTERVAL) {
            return
        }
        lastPressAt = gameplayTime

        val key = nextKey()
        presses[key]++
        pressed[key] = true
        releaseAt[key] = gameplayTime + PRESS_DURATION
    }

    fun onKeyHoldStart() {
        if (!simulated) {
            return
        }
        if (heldKey >= 0) {
            holdReleaseAt = Float.NaN
            return
        }

        val key = nextKey()
        presses[key]++
        pressed[key] = true
        releaseAt[key] = Float.NaN
        heldKey = key
        holdReleaseAt = Float.NaN
    }

    fun onKeyHoldEnd() {
        if (!simulated) {
            return
        }
        if (heldKey >= 0 && holdReleaseAt.isNaN()) {
            holdReleaseAt = gameplayTime
        }
    }

    fun reset() {
        pressed.fill(false)
        presses.fill(0)
        releaseAt.fill(Float.NaN)
        heldKey = -1
        holdReleaseAt = Float.NaN
        toggle = false
        lastPressAt = Float.NEGATIVE_INFINITY
    }

    /** Real press event (touch or replay). Ignored in simulated modes. */
    fun onKeyPress(cursorId: Int) {
        if (simulated || cursorId !in 0..1) {
            return
        }
        if (!pressed[cursorId]) {
            presses[cursorId]++
        }
        pressed[cursorId] = true
    }

    /** Real release event (touch or replay). Ignored in simulated modes. */
    fun onKeyRelease(cursorId: Int) {
        if (simulated || cursorId !in 0..1) {
            return
        }
        pressed[cursorId] = false
    }

    fun isDown(key: String): Boolean {
        val index = keyIndex(key)
        return index >= 0 && pressed[index]
    }

    fun count(key: String): Int {
        val index = keyIndex(key)
        return if (index >= 0) presses[index] else 0
    }

    private fun nextKey(): Int {
        val key = if (toggle) 1 else 0
        toggle = !toggle
        return key
    }

    private fun keyIndex(key: String) = when (key) {
        "m1" -> 0
        "m2" -> 1
        else -> -1
    }

    private companion object {
        const val PRESS_DURATION = 0.06f
        const val MIN_PRESS_INTERVAL = 0.05f
    }
}

abstract class TosuOverlayElement(
    canvasWidth: Float,
    canvasHeight: Float,
    specBuilder: TosuSpec.() -> Unit,
) : HUDElement() {

    private val spec = TosuSpec(canvasWidth, canvasHeight).apply(specBuilder)

    /** Tight drawing bounds; the element is sized to it so the editor hitbox fits. */
    private val bounds = spec.contentBounds()

    private val content = UIContainer()

    private val texts = HashMap<Int, UIText>()
    private val counters = HashMap<Int, RollingDoubleCounter>()
    private val bars = HashMap<Int, Pair<UIBox, TosuNode>>()
    private val sprites = HashMap<Int, UISprite>()
    private val keys = HashMap<Int, Triple<UIBox, UIBox, TosuNode>>()
    private val keyFill = HashMap<Int, Float>()
    private val keyFlash = HashMap<Int, Float>()
    private val keyPressed = HashMap<Int, Boolean>()
    private val textScales = HashMap<Int, Float>()
    private val textIndices = ArrayList<Int>()
    private val counterIndices = ArrayList<Int>()
    private val barIndices = ArrayList<Int>()
    private val keyIndices = ArrayList<Int>()
    private val imageIndices = ArrayList<Int>()
    private val lastRendered = HashMap<Int, String>()
    private val lastCounterValue = HashMap<Int, Double>()
    private val keySim = TosuKeySimulator()
    private var avatarRequested = false

    private var entered = false
    private var fontsLoaded = false
    private var lastGame: GameScene? = null
    private var visibleOnScreen = true

    init {
        setSize(bounds[2] - bounds[0], bounds[3] - bounds[1])
        content.setSize(canvasWidth, canvasHeight)
        content.x = -bounds[0]
        content.y = -bounds[1]
        attachChild(content)

        for ((index, node) in spec.nodes.withIndex()) {
            when (node.kind) {
                TosuKind.BOX -> content.attachChild(UIBox().apply {
                    color = node.color
                    width = node.width
                    height = node.height
                    cornerRadius = node.radius
                    origin = node.origin
                    x = node.x
                    y = node.y
                })

                TosuKind.TEXT -> {
                    // Fonts are loaded on the first gameplay frame. The HUD editor
                    // instantiates every element, and one texture atlas per font
                    // size would be far too much for all overlays at once.
                    val view = UIText().apply {
                        text = node.literal ?: ""
                        color = node.color
                        origin = node.origin
                        x = node.x
                        y = node.y
                    }
                    content.attachChild(view)
                    texts[index] = view
                    textIndices += index

                    if (node.stat != null && node.animate) {
                        counters[index] = RollingDoubleCounter(0.0).apply {
                            rollingDuration = 0.5f
                            rollingEasing = Easing.OutQuad
                        }
                        counterIndices += index
                    }
                }

                TosuKind.IMAGE -> {
                    val view = if (node.radius > 0f) {
                        UIShapedSprite().apply {
                            inheritAncestorsColor = false
                            scaleType = ScaleType.Crop
                            width = node.width
                            height = node.height
                            origin = node.origin
                            x = node.x
                            y = node.y
                            shape = object : UIBox() {
                                init {
                                    cornerRadius = node.radius
                                    color = Color4.Transparent
                                }

                                override fun beginDraw(gl: javax.microedition.khronos.opengles.GL10) {
                                    gl.glDepthMask(true)
                                    super.beginDraw(gl)
                                }
                            }
                        }
                    } else {
                        UISprite().apply {
                            scaleType = ScaleType.Stretch
                            width = node.width
                            height = node.height
                            origin = node.origin
                            x = node.x
                            y = node.y
                        }
                    }
                    content.attachChild(view)
                    sprites[index] = view
                    imageIndices += index
                }

                TosuKind.KEY -> {
                    val idle = UIBox().apply {
                        color = node.color
                        width = node.width
                        height = node.height
                        cornerRadius = node.radius
                        x = node.x
                        y = node.y
                        setScaleCenter(node.width / 2f, node.height / 2f)
                    }
                    val active = UIBox().apply {
                        color = node.fillColor
                        width = node.width
                        height = node.height
                        cornerRadius = node.radius
                        x = node.x
                        y = node.y
                        alpha = 0f
                    }
                    content.attachChild(idle)
                    content.attachChild(active)
                    keys[index] = Triple(idle, active, node)
                    keyFill[index] = 0f
                    keyFlash[index] = 0f
                    keyPressed[index] = false
                    keyIndices += index
                }

                TosuKind.BAR -> {
                    val background = UIBox().apply {
                        color = node.color
                        width = node.width
                        height = node.height
                        cornerRadius = node.radius
                        x = node.x
                        y = node.y
                    }
                    val fill = UIBox().apply {
                        color = node.fillColor
                        width = 0f
                        height = node.height
                        cornerRadius = node.radius
                        x = node.x
                        y = node.y
                    }
                    content.attachChild(background)
                    content.attachChild(fill)
                    bars[index] = fill to node
                    barIndices += index
                }
            }
        }

        content.alpha = 0f
        onContentChanged()
    }

    /**
     * One font texture per family, always rasterised at [TOSU_FONT_BASE] and
     * scaled per text node. This keeps the memory flat: 61 overlays use 18
     * families instead of 125 (family, size) font atlases.
     */
    private fun sharedFont(family: String) =
        UIEngine.current.resources.getOrStoreFont(TOSU_FONT_BASE, family)

    /**
     * Text is rasterised at [TOSU_FONT_BASE] and scaled down, but the engine
     * applies the origin offset before the scale. Without this correction a
     * centred or right-aligned text drifts by (1 - scale) * size.
     */
    private fun layoutText(index: Int, node: TosuNode, view: UIText) {
        val scale = textScales[index] ?: 1f
        view.x = node.x - node.origin.x * view.width * (1f - scale)
        view.y = node.y - node.origin.y * view.height * (1f - scale)
    }

    /**
     * Records whether the element is drawn this frame. Off-screen elements skip
     * their animation work, so the HUD editor only animates what is visible.
     */
    override fun onDraw(gl: javax.microedition.khronos.opengles.GL10, camera: org.anddev.andengine.engine.camera.Camera) {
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

    override fun onKeyPress(cursorId: Int) {
        keySim.onKeyPress(cursorId)

        if (GameHelper.isAutoplay() || GameHelper.isRelax()) {
            return
        }
        val key = if (cursorId == 0) "m1" else if (cursorId == 1) "m2" else return
        for (index in keyIndices) {
            val node = spec.nodes[index]
            if (node.key == key) {
                keyFlash[index] = 1f
            }
        }
    }

    override fun onKeyRelease(cursorId: Int) {
        keySim.onKeyRelease(cursorId)
    }

    override fun onSeek() {
        keySim.reset()
    }

    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        lastGame = game
        keySim.update(game)

        if (!visibleOnScreen) {
            return
        }

        if (!fontsLoaded) {
            fontsLoaded = true
            for ((index, node) in spec.nodes.withIndex()) {
                if (node.kind != TosuKind.TEXT) {
                    continue
                }
                val view = texts[index] ?: continue
                view.font = sharedFont(node.font)
                val scale = node.size / TOSU_FONT_BASE
                view.setScale(scale)
                textScales[index] = scale
                layoutText(index, node, view)
            }
        }

        if (!entered) {
            entered = true
            content.y = -bounds[1] + 15f
            content.fadeTo(1f, 0.3f, Easing.OutQuad)
            content.moveTo(-bounds[0], -bounds[1], 0.3f, Easing.OutQuad)
        }

        for (index in imageIndices) {
            val sprite = sprites[index] ?: continue
            if (sprite.textureRegion != null) {
                continue
            }
            sprite.textureRegion = when (spec.nodes[index].image) {
                TosuImage.AVATAR -> loadAvatarTexture()
                else -> ru.nsu.ccfit.zuev.osu.ResourceManager.getInstance()
                    .getTextureIfLoaded("::background")
            }
        }

        for (index in textIndices) {
            val node = spec.nodes[index]
            val stat = node.stat ?: continue
            val counter = counters[index]

            if (counter != null) {
                counter.targetValue = numeric(game, stat)
                continue
            }

            val rendered = textValue(game, stat, node.decimals) ?: continue
            val full = node.prefix + rendered + node.suffix

            if (lastRendered[index] != full) {
                lastRendered[index] = full
                val view = texts[index] ?: continue
                view.text = full
                layoutText(index, node, view)
            }
        }
    }

    /**
     * The profile avatar of the signed-in player. It is downloaded once in the
     * background; until then the offline avatar is used. The beatmap
     * background is never used here.
     */
    private fun loadAvatarTexture(): org.anddev.andengine.opengl.texture.region.TextureRegion? {
        val manager = ru.nsu.ccfit.zuev.osu.ResourceManager.getInstance()
        val online = ru.nsu.ccfit.zuev.osu.online.OnlineManager.getInstance()
        val url = online.avatarUrl

        if (!url.isNullOrEmpty()) {
            val loaded = manager.getAvatarTextureIfLoaded(url)
            if (loaded != null) {
                return loaded
            }

            if (!avatarRequested) {
                avatarRequested = true
                Thread {
                    try {
                        online.loadAvatarToTextureManager()
                    } catch (ignored: Throwable) {
                        // Offline or no avatar on the server: keep the fallback.
                    }
                }.start()
            }
        }

        return manager.getTextureIfLoaded("offline-avatar")
            ?: manager.getTextureIfLoaded("emptyavatar")
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        val game = lastGame

        if (game != null && visibleOnScreen) {
            // Counters animate only while the element is drawn, like the rest of
            // the overlays, so off-screen elements cost no update time.
            for (counter in counters.values) {
                counter.onUpdate(deltaTimeSec)
            }

            for (index in counterIndices) {
                val node = spec.nodes[index]
                val counter = counters[index] ?: continue
                val view = texts[index] ?: continue

                val value = counter.currentValue
                if (lastRendered[index] != null && lastCounterValue[index] == value) {
                    continue
                }
                lastCounterValue[index] = value

                val full = node.prefix +
                    String.format(Locale.US, "%.${node.decimals}f", value) +
                    node.suffix

                if (lastRendered[index] != full) {
                    lastRendered[index] = full
                    view.text = full
                    layoutText(index, node, view)
                }
            }

            val smooth = (deltaTimeSec / 0.3f).coerceIn(0f, 1f)

            for (index in barIndices) {
                val (fill, node) = bars[index] ?: continue
                val target = (progressOf(game, node.stat) * node.width).coerceIn(0f, node.width)

                if (kotlin.math.abs(target - fill.width) < 0.5f) {
                    continue
                }

                fill.width = fill.width + (target - fill.width) * smooth
            }

            // Key bars behave like the main key overlay: the key shrinks to 80%
            // and flashes for 160 ms on a press, stays lit while held, and the
            // fill grows from the bottom.
            val keySmooth = (deltaTimeSec / 0.08f).coerceIn(0f, 1f)

            for (index in keyIndices) {
                val (idle, fill, node) = keys[index] ?: continue
                val pressed = keySim.isDown(node.key ?: "m1")
                val wasPressed = keyPressed[index] ?: false
                val flash = keyFlash[index] ?: 0f
                val current = keyFill[index] ?: 0f

                // Nothing to animate while the key is idle and settled.
                if (!pressed && !wasPressed && flash <= 0f && current <= 0f) {
                    continue
                }

                if (pressed && !wasPressed) {
                    keyFlash[index] = 1f
                }
                keyPressed[index] = pressed

                val nextFlash = ((if (pressed && !wasPressed) 1f else flash) - deltaTimeSec / 0.16f)
                    .coerceAtLeast(0f)
                keyFlash[index] = nextFlash

                val intensity = if (pressed) 1f else nextFlash
                val value = current + (intensity - current) * keySmooth
                keyFill[index] = value

                fill.alpha = value
                idle.setScale(1f - 0.2f * intensity)
            }
        }

        super.onManagedUpdate(deltaTimeSec)
    }
}


internal fun numeric(game: GameScene, stat: TosuStat): Double {
    val stats = game.stat
    return when (stat) {
        TosuStat.PP -> stats.pp.takeIf { it.isFinite() }?.toDouble() ?: 0.0
        TosuStat.ACC -> stats.accuracy.toDouble() * 100.0
        TosuStat.COMBO -> stats.combo.toDouble()
        TosuStat.MAX_COMBO -> stats.scoreMaxCombo.toDouble()
        TosuStat.SCORE -> stats.totalScoreWithMultiplier.toDouble()
        TosuStat.RANK -> 0.0
        TosuStat.H300 -> stats.hit300.toDouble()
        TosuStat.H100 -> stats.hit100.toDouble()
        TosuStat.H50 -> stats.hit50.toDouble()
        TosuStat.MISS -> stats.misses.toDouble()
        TosuStat.SB -> stats.sliderBreaks.toDouble()
        TosuStat.PP_FC -> stats.ppIfFC.takeIf { it.isFinite() && it > 0 }?.toDouble()
            ?: (stats.pp.takeIf { it.isFinite() }?.toDouble() ?: 0.0)
        TosuStat.PLAYER_INITIAL -> 0.0
        TosuStat.KEY1 -> com.osudroid.plugin.GameState.getKeyPressCount("m1").toDouble()
        TosuStat.KEY2 -> com.osudroid.plugin.GameState.getKeyPressCount("m2").toDouble()
        TosuStat.UR -> stats.unstableRate.takeIf { it.isFinite() }?.toDouble() ?: 0.0
        TosuStat.BPM -> com.osudroid.plugin.GameState.getBPM().toDouble()
        TosuStat.STARS -> com.osudroid.plugin.GameState.getStarRating().toDouble()
        TosuStat.AR -> com.osudroid.plugin.GameState.getAR().toDouble()
        TosuStat.CS -> com.osudroid.plugin.GameState.getCS().toDouble()
        TosuStat.OD -> com.osudroid.plugin.GameState.getOD().toDouble()
        TosuStat.HP -> com.osudroid.plugin.GameState.getHP().toDouble()
        TosuStat.PROGRESS -> progressOf(game, stat).toDouble()
        TosuStat.TIME -> game.elapsedTime.toDouble()
        TosuStat.OBJECTS -> 0.0
        TosuStat.HIT300K -> stats.hit300k.toDouble()
        TosuStat.HIT100K -> stats.hit100k.toDouble()
        else -> 0.0
    }
}

internal fun progressOf(game: GameScene, stat: TosuStat?): Float {
    if (stat != null && stat != TosuStat.PROGRESS) {
        return numeric(game, stat).toFloat()
    }
    val duration = game.playableBeatmap?.duration ?: 0
    if (duration <= 0) {
        return 0f
    }
    return (game.elapsedTime * 1000.0 / duration).toFloat().coerceIn(0f, 1f)
}

internal fun textValue(game: GameScene, stat: TosuStat, decimals: Int): String? {
    return when (stat) {
        TosuStat.RANK -> game.stat.mark ?: ""
        TosuStat.TITLE -> com.osudroid.plugin.GameState.getBeatmapName()
        TosuStat.ARTIST -> com.osudroid.plugin.GameState.getBeatmapArtist()
        TosuStat.DIFF -> com.osudroid.plugin.GameState.getBeatmapDifficulty()
        TosuStat.CREATOR -> com.osudroid.plugin.GameState.getBeatmapCreator()
        TosuStat.MODS -> com.osudroid.plugin.GameState.getActiveMods()
        TosuStat.PLAYER -> game.stat.playerName ?: com.osudroid.plugin.GameState.getPlayerName()
        TosuStat.PLAYER_INITIAL -> {
            val name = game.stat.playerName?.takeIf { it.isNotBlank() }
                ?: com.osudroid.plugin.GameState.getPlayerName()
            name.trim().firstOrNull()?.uppercase() ?: "?"
        }
        TosuStat.TIME -> {
            val seconds = game.elapsedTime.toInt().coerceAtLeast(0)
            String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)
        }
        else -> null
    }
}

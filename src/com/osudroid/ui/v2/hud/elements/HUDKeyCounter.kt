package com.osudroid.ui.v2.hud.elements

import com.edlplan.framework.easing.Easing
import com.osudroid.ui.v2.SpriteFont
import com.osudroid.ui.v2.hud.HUDElement
import com.reco1l.andengine.Anchor
import com.reco1l.andengine.container.Orientation
import com.reco1l.andengine.container.UIContainer
import com.reco1l.andengine.component.transformedHeight
import com.reco1l.andengine.component.transformedWidth
import com.reco1l.andengine.container.UILinearContainer
import com.reco1l.andengine.sprite.UISprite
import com.reco1l.framework.Color4
import com.reco1l.framework.HexComposition
import org.json.JSONObject
import ru.nsu.ccfit.zuev.osu.ResourceManager
import ru.nsu.ccfit.zuev.osu.game.GameHelper
import ru.nsu.ccfit.zuev.osu.game.GameScene
import ru.nsu.ccfit.zuev.osu.scoring.StatisticV2
import ru.nsu.ccfit.zuev.skins.OsuSkin

/**
 * Key counter modelled after the osu!stable key overlay: a vertical strip with the
 * `inputoverlay-background` plate, one `inputoverlay-key` per finger and the press
 * count. All visual parameters are persisted per-element in `skin.json`.
 *
 * The press animation follows stable too: the key scales down to 80% and flashes
 * yellow/pink for 160 ms (and stays highlighted while held). Autoplay and Relax
 * still synthesize presses from judgements because they never touch the screen.
 */
class HUDKeyCounter : HUDElement() {

    /** Boxes by cursor index, in creation order. */
    private val boxes = mutableMapOf<Int, KeyBox>()

    /** Previous pressed state per cursor, to detect press transitions. */
    private val lastPressed = mutableMapOf<Int, Boolean>()

    private val isSimulated
        get() = GameHelper.isAutoplay() || GameHelper.isRelax()

    private var gameplayTime = 0f

    private val simulatedReleases = mutableMapOf<KeyBox, Float>()

    private var heldBox: KeyBox? = null
    private var holdReleaseAt = Float.NaN

    private var simulatedToggle = false
    private var lastSimulatedPressAt = Float.NEGATIVE_INFINITY


    //region Settings

    // Defaults come from the skin (skin.ini [KeyOverlay] / skin.json "KeyOverlay") and can be
    // overridden per element by the HUD editor settings.
    private var showBackground = OsuSkin.get().isKeyOverlayShowBackground()
    private var backgroundAlpha = OsuSkin.get().keyOverlayBackgroundAlpha
    private var showCount = OsuSkin.get().isKeyOverlayShowCount()
    private var keySpacing = OsuSkin.get().keyOverlayKeySpacing
    private var pressedScale = OsuSkin.get().keyOverlayPressedScale
    private var pressedColor = OsuSkin.get().keyOverlayPressedColor ?: Color4(0xFFFFDE00)

    //endregion


    private val keyBackground = UISprite(ResourceManager.getInstance().getTexture(BACKGROUND_TEXTURE)).apply {
        anchor = Anchor.Center
        origin = Anchor.Center
        rotation = 90f
        alpha = backgroundAlpha
    }

    private val container = UILinearContainer().apply {
        orientation = Orientation.Vertical
        spacing = keySpacing
        anchor = Anchor.Center
        origin = Anchor.Center
    }


    init {
        attachChild(keyBackground)
        attachChild(container)

        // Keep at least the first key visible before any finger touched the screen.
        getOrCreateBox(0)
    }


    //region Settings persistence

    override fun getSettings() = JSONObject().apply {
        put("showBackground", showBackground)
        put("backgroundAlpha", backgroundAlpha.toDouble())
        put("showCount", showCount)
        put("keySpacing", keySpacing.toDouble())
        put("pressedScale", pressedScale.toDouble())
        put("pressedColor", String.format("#%08X", pressedColor.toInt()))
    }

    override fun setSettings(settings: JSONObject?) {
        if (settings == null) {
            return
        }

        showBackground = settings.optBoolean("showBackground", showBackground)
        backgroundAlpha = settings.optDouble("backgroundAlpha", backgroundAlpha.toDouble()).toFloat()
        showCount = settings.optBoolean("showCount", showCount)
        keySpacing = settings.optDouble("keySpacing", keySpacing.toDouble()).toFloat()
        pressedScale = settings.optDouble("pressedScale", pressedScale.toDouble()).toFloat()

        settings.optString("pressedColor", "")
            .takeIf { it.isNotEmpty() }
            ?.let { value ->
                runCatching { Color4(value, HexComposition.AARRGGBB) }.onSuccess { pressedColor = it }
            }

        container.spacing = keySpacing
        keyBackground.alpha = backgroundAlpha
        boxes.values.forEach(KeyBox::refresh)
        refreshBackground()
    }

    //endregion


    override fun setEditMode(value: Boolean) {
        super.setEditMode(value)

        // The editor must show the whole overlay, even the parts disabled in the settings.
        boxes.values.forEach(KeyBox::refresh)
        refreshBackground()
    }


    override fun onManagedUpdate(deltaTimeSec: Float) {
        super.onManagedUpdate(deltaTimeSec)
        refreshBackground()
    }


    override fun onGameplayUpdate(gameScene: GameScene, secondsElapsed: Float) {
        gameplayTime = gameScene.elapsedTime

        if (isSimulated) {
            // A hold end requested by onKeyHoldEnd() is applied on the next tick, so
            // the object's final judgement — which GameScene fires in the same frame
            // — still sees the key as held and its flash press stays suppressed.
            val held = heldBox
            if (held != null && !holdReleaseAt.isNaN() && gameplayTime >= holdReleaseAt) {
                held.setPressed(false)
                heldBox = null
                holdReleaseAt = Float.NaN
            }

            if (simulatedReleases.isNotEmpty()) {
                val iterator = simulatedReleases.entries.iterator()

                while (iterator.hasNext()) {
                    val entry = iterator.next()

                    if (gameplayTime >= entry.value) {
                        entry.key.setPressed(false)
                        iterator.remove()
                    }
                }
            }
            return
        }

        for (i in 0 until gameScene.cursorsCount) {
            val pressed = gameScene.getCursor(i).mouseDown
            val wasPressed = lastPressed[i] ?: false

            if (pressed && !wasPressed) {
                getOrCreateBox(i)?.increment()
            }

            lastPressed[i] = pressed
            boxes[i]?.setPressed(pressed)
        }
    }

    override fun onNoteHit(statistics: StatisticV2) {
        if (!isSimulated) {
            return
        }

        if (heldBox != null) {
            return
        }

        if (gameplayTime - lastSimulatedPressAt < MIN_SIMULATED_PRESS_INTERVAL) {
            return
        }
        lastSimulatedPressAt = gameplayTime

        val box = getOrCreateBox(if (simulatedToggle) 1 else 0) ?: return
        simulatedToggle = !simulatedToggle

        box.increment()
        box.setPressed(true)
        simulatedReleases[box] = gameplayTime + SIMULATED_PRESS_DURATION
    }

    override fun onKeyHoldStart() {
        if (!isSimulated) {
            return
        }

        if (heldBox != null) {
            holdReleaseAt = Float.NaN
            return
        }

        val box = getOrCreateBox(if (simulatedToggle) 1 else 0) ?: return
        simulatedToggle = !simulatedToggle

        box.increment()
        box.setPressed(true)
        simulatedReleases.remove(box)

        heldBox = box
        holdReleaseAt = Float.NaN
    }

    override fun onKeyHoldEnd() {
        if (!isSimulated) {
            return
        }

        if (heldBox != null && holdReleaseAt.isNaN()) {
            holdReleaseAt = gameplayTime
        }
    }

    override fun onSeek() {
        boxes.values.forEach(KeyBox::resetCount)
        lastPressed.clear()

        simulatedReleases.clear()
        heldBox = null
        holdReleaseAt = Float.NaN
        simulatedToggle = false
        lastSimulatedPressAt = Float.NEGATIVE_INFINITY
    }


    /**
     * The background is rotated 90 degrees, so before rotation its width covers the
     * column height and its height covers the column width. Both the container and the
     * plate are centred on the element, so no extra offset is applied.
     */
    private fun refreshBackground() {
        val width = container.transformedWidth
        val height = container.transformedHeight

        if (width <= 0f || height <= 0f) {
            keyBackground.isVisible = false
            return
        }

        // danser scales the plate length by 1.05, its width is 53 px for 46 px keys.
        keyBackground.setSize(height * 1.05f, width * (PLATE_WIDTH / KEY_SIZE))
        keyBackground.x = 0f
        keyBackground.y = 0f
        keyBackground.isVisible = showBackground || isInEditMode
    }


    private fun getOrCreateBox(index: Int): KeyBox? {
        if (index >= MAX_KEYS) {
            return null
        }

        return boxes.getOrPut(index) {
            KeyBox(index).also(container::attachChild)
        }
    }


    private inner class KeyBox(private val index: Int) : UIContainer() {

        private val keySprite = UISprite(ResourceManager.getInstance().getTexture(KEY_TEXTURE))

        private val countText = SpriteFont(OsuSkin.get().scorePrefix).apply {
            text = "0"
            color = Color4.Black
            setTextureScale(COUNT_TEXT_SCALE)

            anchor = Anchor.Center
            origin = Anchor.Center
        }

        private var presses = 0
        private var isPressed = false


        init {
            attachChild(keySprite)
            attachChild(countText)

            // The press animation scales the whole box, so the count moves together with the key.
            setScaleCenter(0.5f, 0.5f)
            setSize(keySprite.width, keySprite.height)
            refresh()
        }

        fun increment() {
            countText.text = (++presses).toString()
        }

        fun setPressed(value: Boolean) {
            if (isPressed == value) {
                return
            }

            isPressed = value
            refresh()

            clearEntityModifiers()
            scaleTo(if (value) pressedScale else 1f, PRESS_ANIMATION_DURATION, Easing.OutQuad)

            keySprite.clearEntityModifiers()
            keySprite.colorTo(if (value) pressedColor else Color4.White, PRESS_ANIMATION_DURATION)
        }

        fun resetCount() {
            presses = 0
            countText.text = "0"
            setPressed(false)
        }

        fun refresh() {
            keySprite.color = if (isPressed) pressedColor else Color4.White

            // The editor shows the count even when it is disabled in the settings.
            countText.isVisible = showCount || isInEditMode
            setSize(keySprite.width, keySprite.height)
        }
    }


    companion object {
        private const val BACKGROUND_TEXTURE = "inputoverlay-background"
        private const val KEY_TEXTURE = "inputoverlay-key"

        private const val COUNT_TEXT_SCALE = 0.5f

        private const val KEY_SIZE = 46f
        private const val PLATE_WIDTH = 53f

        private const val MAX_KEYS = 4

        private const val PRESS_ANIMATION_DURATION = 0.16f

        private const val SIMULATED_PRESS_DURATION = 0.06f
        private const val MIN_SIMULATED_PRESS_INTERVAL = 0.05f
    }
}

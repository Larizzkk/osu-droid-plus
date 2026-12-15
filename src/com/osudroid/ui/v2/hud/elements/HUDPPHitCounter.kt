package com.osudroid.ui.v2.hud.elements

import com.osudroid.ui.v2.SpriteFont
import com.osudroid.ui.v2.hud.HUDElement
import com.reco1l.andengine.Anchor
import com.reco1l.andengine.component.InvalidationFlag
import com.reco1l.andengine.container.Orientation
import com.reco1l.andengine.container.UILinearContainer
import com.reco1l.andengine.text.UIText
import com.reco1l.framework.Color4
import com.rian.framework.RollingDoubleCounter
import org.json.JSONObject
import ru.nsu.ccfit.zuev.osu.ResourceManager
import ru.nsu.ccfit.zuev.osu.game.GameScene
import ru.nsu.ccfit.zuev.skins.OsuSkin
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compact counter that shows the live PP and the 300/100/50 hits in one element.
 *
 * The layout and the animations follow danser-go `app/states/components/overlays/play/ppdisplay.go`
 * (glided PP value, monospaced skin numbers) and `hitcount.go` (one labelled value per
 * judgement, laid out in a row). Danser draws a black outline via its HUD font; the client's
 * [SpriteFont] has no outline pass, so the values use the skin score font directly and the
 * labels use the small game font. Colours match the existing single hit counters.
 *
 * The counters can be hidden per row and the PP decimals/spacing are stored in the HUD skin
 * JSON under `settings`, like the key counter does.
 */
class HUDPPHitCounter : HUDElement() {

    override val name = "PP + hits"

    private var showPP = true
    private var show300 = true
    private var show100 = true
    private var show50 = true
    private var ppDecimals = 0
    private var spacing = 22f

    private val ppCounter = RollingDoubleCounter(0.0).apply { rollingDuration = 1f }

    private val ppGroup = CounterGroup("pp", Color4(0xFFFFFFFF))
    private val hit300Group = CounterGroup("300", Color4(0xFF46b4dc))
    private val hit100Group = CounterGroup("100", Color4(0xFF64DC28))
    private val hit50Group = CounterGroup("50", Color4(0xFFc8b46e))

    private val row = UILinearContainer().apply {
        orientation = Orientation.Horizontal
        spacing = this@HUDPPHitCounter.spacing
        anchor = Anchor.TopLeft
        origin = Anchor.TopLeft
    }

    private var displayed300 = Int.MIN_VALUE
    private var displayed100 = Int.MIN_VALUE
    private var displayed50 = Int.MIN_VALUE
    private var displayedPPText = ""

    init {
        registerUpdateHandler(ppCounter)

        for (group in listOf(ppGroup, hit300Group, hit100Group, hit50Group)) {
            row.attachChild(group)
        }

        attachChild(row)
        applyVisibility()
        updatePPText()
        hit300Group.valueText.text = "0"
        hit100Group.valueText.text = "0"
        hit50Group.valueText.text = "0"
        onContentChanged()
    }

    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        ppCounter.targetValue = game.stat.pp.takeIf { !it.isNaN() } ?: 0.0

        val statistics = game.stat

        if (displayed300 != statistics.hit300) {
            displayed300 = statistics.hit300
            hit300Group.valueText.text = displayed300.toString()
        }
        if (displayed100 != statistics.hit100) {
            displayed100 = statistics.hit100
            hit100Group.valueText.text = displayed100.toString()
        }
        if (displayed50 != statistics.hit50) {
            displayed50 = statistics.hit50
            hit50Group.valueText.text = displayed50.toString()
        }
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        updatePPText()
        super.onManagedUpdate(deltaTimeSec)
    }

    private fun updatePPText() {
        val value = ppCounter.currentValue.roundToInt()
        val text = if (ppDecimals == 0) {
            "${value}pp"
        } else {
            String.format(Locale.US, "%.${ppDecimals}fpp", ppCounter.currentValue)
        }
        if (text != displayedPPText) {
            displayedPPText = text
            ppGroup.valueText.text = text
        }
    }

    private fun applyVisibility() {
        ppGroup.isVisible = showPP
        hit300Group.isVisible = show300
        hit100Group.isVisible = show100
        hit50Group.isVisible = show50
        row.spacing = spacing
        row.invalidate(InvalidationFlag.Content)
    }

    //region Settings persistence

    override fun getSettings() = JSONObject().apply {
        put("showPP", showPP)
        put("show300", show300)
        put("show100", show100)
        put("show50", show50)
        put("ppDecimals", ppDecimals)
        put("spacing", spacing.toDouble())
    }

    override fun setSettings(settings: JSONObject?) {
        if (settings == null) {
            return
        }

        showPP = settings.optBoolean("showPP", showPP)
        show300 = settings.optBoolean("show300", show300)
        show100 = settings.optBoolean("show100", show100)
        show50 = settings.optBoolean("show50", show50)
        ppDecimals = settings.optInt("ppDecimals", ppDecimals).coerceIn(0, 5)
        spacing = settings.optDouble("spacing", spacing.toDouble()).toFloat().coerceIn(0f, 400f)

        applyVisibility()
        onContentChanged()
    }

    //endregion

    /**
     * One label/value pair. The label uses the small game font, the value uses the
     * skin score font (same as [HUDPPCounter]) and both share the row colour.
     */
    private class CounterGroup(label: String, color: Color4) : UILinearContainer() {

        val labelText = UIText().apply {
            font = ResourceManager.getInstance().getFont("smallFont")
            text = label
            this.color = color
        }

        val valueText = SpriteFont(OsuSkin.get().scorePrefix).apply {
            this.color = color
        }

        init {
            orientation = Orientation.Vertical
            anchor = Anchor.TopLeft
            origin = Anchor.TopLeft
            attachChild(labelText)
            attachChild(valueText)
        }
    }
}

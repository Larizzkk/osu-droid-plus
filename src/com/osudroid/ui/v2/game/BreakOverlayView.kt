package com.osudroid.ui.v2.game

import com.osudroid.ui.v2.hud.GameplayHUD
import com.reco1l.andengine.Anchor
import com.reco1l.andengine.UIEngine
import com.reco1l.andengine.component.UIComponent
import com.reco1l.andengine.container.UIContainer
import com.reco1l.andengine.shape.UIBox
import com.reco1l.andengine.text.FontAwesomeIcon
import com.reco1l.andengine.text.UIText
import com.reco1l.andengine.theme.Icon
import com.reco1l.andengine.theme.IconVariant
import com.reco1l.framework.Color4
import ru.nsu.ccfit.zuev.osu.Config
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Port of osu!lazer's BreakOverlay (osu.Game/Screens/Play/BreakOverlay.cs,
 * Break/BreakInfo.cs, Break/BreakInfoLine.cs, Break/BreakArrows.cs and
 * Break/RemainingTimeCounter.cs).
 *
 * The overlay is attached to the HUD and animated manually from the gameplay
 * clock so seeking and replays stay in sync with the rest of the client.
 */
class BreakOverlayView(hud: GameplayHUD) : UIContainer() {

    companion object {
        private const val BREAK_FADE_DURATION = 0.325f // 650ms MIN_BREAK_DURATION / 2
        private const val REMAINING_TIME_CONTAINER_MAX_SIZE = 0.3f
        private const val VERTICAL_MARGIN = 15f

        private const val GLOW_ICON_SIZE = 60f
        private const val GLOW_ICON_FINAL_OFFSET = 0.22f
        private const val GLOW_ICON_OFFSCREEN_OFFSET = 0.6f
        private const val BLURRED_ICON_SIZE = 130f
        private const val BLURRED_ICON_FINAL_OFFSET = 0.38f
        private const val BLURRED_ICON_OFFSCREEN_OFFSET = 0.7f

        private val WHITE = Color4(0xFFFFFFFF)
        private val YELLOW = Color4(0xFFFFCC22)
        private val YELLOW_LIGHT = Color4(0xFFFFDD55)
        private val BLUE_LIGHTER = Color4(0xFFDDFFFF)
        private val SHADOW_COLOR = Color4(0xFF333333)

        private fun easeOutQuint(t: Float): Float = 1f - (1f - t.coerceIn(0f, 1f)).pow(5)
    }

    private val screenWidth = Config.getRES_WIDTH().toFloat()
    private val screenHeight = Config.getRES_HEIGHT().toFloat()

    private val counterFont = UIEngine.current.resources.getOrStoreFont(33f, "tosu-montserrat-bold.ttf")
    private val titleFont = UIEngine.current.resources.getOrStoreFont(15f, "tosu-montserrat-bold.ttf")
    private val labelFont = UIEngine.current.resources.getOrStoreFont(17f, "nunito-medium.ttf")
    private val valueFont = UIEngine.current.resources.getOrStoreFont(17f, "tosu-montserrat-bold.ttf")

    private val counterText: UIText
    private val titleText: UIText
    private val accuracyLabel: UIText
    private val accuracyValue: UIText
    private val gradeLabel: UIText
    private val gradeValue: UIText
    private val remainingBar: UIBox

    private val leftGlow: UIContainer
    private val rightGlow: UIContainer
    private val leftBlurred: UIContainer
    private val rightBlurred: UIContainer

    private val infoItems = mutableListOf<UIComponent>()

    private var active = false
    private var length = 0f
    private var elapsed = 0f
    private var remainingProgress = 0f
    private var accuracyPercent = 100.0
    private var grade = "-"

    init {
        width = screenWidth
        height = screenHeight
        alpha = 0f

        // The base bar is an invisible 80x4 rounded box with a large dark
        // shadow (radius 260, Gray(0.2), opacity 0.8). Layered rounded boxes
        // approximate the blurred edge effect.
        val shadowLayers = listOf(
            Triple(520f, 120f, 0.06f),
            Triple(420f, 80f, 0.07f),
            Triple(320f, 50f, 0.08f),
            Triple(230f, 30f, 0.09f),
            Triple(160f, 16f, 0.10f),
            Triple(110f, 8f, 0.11f),
            Triple(80f, 4f, 0.12f),
        )
        for ((w, h, a) in shadowLayers) {
            attachChild(UIBox().apply {
                anchor = Anchor.Center
                origin = Anchor.Center
                width = w
                height = h
                cornerRadius = h / 2f
                color = SHADOW_COLOR.copy(alpha = a)
            })
        }

        remainingBar = UIBox().apply {
            anchor = Anchor.Center
            origin = Anchor.Center
            width = 0f
            height = 0f
            cornerRadius = 0f
            color = WHITE
        }
        attachChild(remainingBar)

        counterText = UIText().apply {
            font = counterFont
            text = "0"
            alignment = Anchor.Center
            anchor = Anchor.Center
            origin = Anchor.BottomCenter
            y = -VERTICAL_MARGIN
            color = WHITE
        }
        attachChild(counterText)

        // Current progress block (title, accuracy, grade), placed 15px below
        // the bar. Every item is anchored to the screen centre and shifted by
        // the shared slide-in offset.
        val titleHeight = titleFont.lineHeight.toFloat()
        val lineHeight = valueFont.lineHeight.toFloat()

        titleText = UIText().apply {
            font = titleFont
            text = "CURRENT PROGRESS"
            alignment = Anchor.TopCenter
            anchor = Anchor.Center
            origin = Anchor.TopCenter
            y = VERTICAL_MARGIN
            color = WHITE
        }
        attachChild(titleText)
        infoItems += titleText

        val accuracyTop = VERTICAL_MARGIN + titleHeight + 5f
        val accuracyY = accuracyTop + lineHeight / 2f

        accuracyLabel = UIText().apply {
            font = labelFont
            text = "Accuracy"
            alignment = Anchor.CenterRight
            anchor = Anchor.Center
            origin = Anchor.CenterRight
            x = -2f
            y = accuracyY
            color = YELLOW
        }
        accuracyValue = UIText().apply {
            font = valueFont
            text = "100.00%"
            alignment = Anchor.CenterLeft
            anchor = Anchor.Center
            origin = Anchor.CenterLeft
            x = 2f
            y = accuracyY
            color = YELLOW_LIGHT
        }
        attachChild(accuracyLabel)
        attachChild(accuracyValue)
        infoItems += accuracyLabel
        infoItems += accuracyValue

        val gradeY = accuracyTop + lineHeight + lineHeight / 2f
        gradeLabel = UIText().apply {
            font = labelFont
            text = "Grade"
            alignment = Anchor.CenterRight
            anchor = Anchor.Center
            origin = Anchor.CenterRight
            x = -2f
            y = gradeY
            color = YELLOW
        }
        gradeValue = UIText().apply {
            font = valueFont
            text = "-"
            alignment = Anchor.CenterLeft
            anchor = Anchor.Center
            origin = Anchor.CenterLeft
            x = 2f
            y = gradeY
            color = YELLOW_LIGHT
        }
        attachChild(gradeLabel)
        attachChild(gradeValue)
        infoItems += gradeLabel
        infoItems += gradeValue

        // Break arrows: two glowing chevrons and two larger blurred chevrons.
        leftBlurred = createIconCluster(Icon.ChevronRight, BLURRED_ICON_SIZE, alpha = 0.7f, blurred = true)
        rightBlurred = createIconCluster(Icon.ChevronLeft, BLURRED_ICON_SIZE, alpha = 0.7f, blurred = true)
        leftGlow = createIconCluster(Icon.ChevronRight, GLOW_ICON_SIZE, alpha = 1f, blurred = false)
        rightGlow = createIconCluster(Icon.ChevronLeft, GLOW_ICON_SIZE, alpha = 1f, blurred = false)

        attachChild(leftBlurred)
        attachChild(rightBlurred)
        attachChild(leftGlow)
        attachChild(rightGlow)

        hud.attachChild(this)
    }

    private fun createIconCluster(icon: Int, size: Float, alpha: Float, blurred: Boolean): UIContainer {
        val cluster = UIContainer().apply {
            width = 0f
            height = 0f
            anchor = Anchor.Center
            origin = Anchor.Center
            this.alpha = alpha
        }

        // The osu! GlowingDrawable draws the original icon plus a buffered glow
        // of the same icon. FontAwesomeIcon cannot blur, so larger translucent
        // copies approximate that glow.
        val scale = if (blurred) 1.75f else 1.0f
        cluster.attachChild(FontAwesomeIcon(icon).apply {
            iconVariant = IconVariant.Solid
            iconSize = size * scale * 1.55f
            anchor = Anchor.Center
            origin = Anchor.Center
            color = BLUE_LIGHTER
            this.alpha = if (blurred) 0.30f else 0.28f
        })
        cluster.attachChild(FontAwesomeIcon(icon).apply {
            iconVariant = IconVariant.Solid
            iconSize = size * scale * 1.25f
            anchor = Anchor.Center
            origin = Anchor.Center
            color = BLUE_LIGHTER
            this.alpha = if (blurred) 0.45f else 0.55f
        })
        if (!blurred) {
            cluster.attachChild(FontAwesomeIcon(icon).apply {
                iconVariant = IconVariant.Solid
                iconSize = size * 1.05f
                anchor = Anchor.Center
                origin = Anchor.Center
                color = BLUE_LIGHTER
            })
        }
        return cluster
    }

    /** Starts or resumes the overlay at [initialTime] seconds into a break. */
    fun start(length: Float, initialTime: Float, accuracyPercent: Double, grade: String) {
        this.length = length
        this.elapsed = initialTime
        this.accuracyPercent = accuracyPercent
        this.grade = formatGrade(grade)
        active = true
        remainingProgress = if (initialTime > 0f) remainingTarget() else 0f
        applyVisuals(0f)
    }

    /** Advances the overlay; [dt] is in seconds. */
    fun update(dt: Float, accuracyPercent: Double, grade: String) {
        if (!active) return
        this.elapsed += dt
        this.accuracyPercent = accuracyPercent
        this.grade = formatGrade(grade)
        applyVisuals(dt)
    }

    fun hide() {
        active = false
        alpha = 0f
    }

    fun resetState() {
        active = false
        alpha = 0f
        elapsed = 0f
        length = 0f
        remainingProgress = 0f
    }

    private fun formatGrade(mark: String?): String = when (mark) {
        "X" -> "SS"
        "XH" -> "Silver SS"
        "SH" -> "Silver S"
        null, "" -> "-"
        else -> mark
    }

    private fun remainingTarget(): Float {
        val fade = BREAK_FADE_DURATION
        val periodDuration = length - fade
        if (periodDuration <= 0f) return 0f
        val periodEnd = length - fade
        return max(0f, (periodEnd - elapsed - fade) / periodDuration).coerceAtMost(1f)
    }

    private fun applyVisuals(dt: Float) {
        val fade = BREAK_FADE_DURATION
        val periodDuration = max(0f, length - fade)

        // fadeContainer.FadeIn(fade) and FadeOut starting at periodDuration.
        var containerAlpha = 1f
        if (elapsed < fade && fade > 0f) {
            containerAlpha = elapsed / fade
        }
        if (elapsed > periodDuration && fade > 0f) {
            containerAlpha = 1f - (elapsed - periodDuration) / fade
        }
        alpha = containerAlpha.coerceIn(0f, 1f)

        // Shared slide-in: counter from -50, info from +50, OutQuint.
        val slide = if (fade > 0f) easeOutQuint(elapsed / fade) else 1f
        counterText.x = -50f * (1f - slide)
        for (item in infoItems) {
            item.x = itemXBase(item) + 50f * (1f - slide)
        }

        // Remaining time adjustment box expands to 30% of the screen, then
        // collapses when the fade-out starts.
        val adjust = if (elapsed >= periodDuration) 0f else easeOutQuint(elapsed / fade)

        val target = remainingTarget()
        if (dt <= 0f) {
            remainingProgress = target
        } else {
            val factor = 1f - exp(-40f * dt).toFloat()
            remainingProgress += (target - remainingProgress) * factor
        }
        remainingProgress = remainingProgress.coerceIn(0f, 1f)

        val barWidth = screenWidth * REMAINING_TIME_CONTAINER_MAX_SIZE * adjust * remainingProgress
        remainingBar.x = 0f
        remainingBar.width = barWidth
        remainingBar.height = min(8f, barWidth)
        remainingBar.cornerRadius = remainingBar.height / 2f

        // RemainingTimeCounter: ceil(remaining seconds).
        val remainingSeconds = max(0f, length - elapsed)
        val display = ceil(remainingSeconds).toInt().toString()
        if (counterText.text != display) counterText.text = display

        // Accuracy: 4-digit floor then 0.00% (matches osu! FormatAccuracy).
        val flooredPercent = floor(accuracyPercent * 100.0) / 100.0
        val accText = String.format(java.util.Locale.US, "%.2f%%", flooredPercent)
        if (accuracyValue.text != accText) accuracyValue.text = accText
        if (gradeValue.text != grade) gradeValue.text = grade

        // Break arrows: Show(fade) on start, Hide(fade) at periodDuration.
        val showT = easeOutQuint(if (fade > 0f) elapsed / fade else 1f)
        val hideT = if (elapsed >= periodDuration && fade > 0f) {
            easeOutQuint((elapsed - periodDuration) / fade)
        } else 0f

        fun move(cluster: UIContainer, side: Int, finalFraction: Float, offscreenFraction: Float) {
            val final = side * finalFraction * screenWidth
            val offscreen = side * offscreenFraction * screenWidth
            cluster.x = final + (offscreen - final) * hideT + (offscreen - final) * (1f - showT)
        }

        move(leftGlow, -1, GLOW_ICON_FINAL_OFFSET, GLOW_ICON_OFFSCREEN_OFFSET)
        move(rightGlow, 1, GLOW_ICON_FINAL_OFFSET, GLOW_ICON_OFFSCREEN_OFFSET)
        move(leftBlurred, -1, BLURRED_ICON_FINAL_OFFSET, BLURRED_ICON_OFFSCREEN_OFFSET)
        move(rightBlurred, 1, BLURRED_ICON_FINAL_OFFSET, BLURRED_ICON_OFFSCREEN_OFFSET)
    }

    private fun itemXBase(item: UIComponent): Float = when (item) {
        accuracyLabel, gradeLabel -> -2f
        accuracyValue, gradeValue -> 2f
        else -> 0f
    }
}

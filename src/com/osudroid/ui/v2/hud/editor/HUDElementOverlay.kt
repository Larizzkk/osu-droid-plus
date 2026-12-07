package com.osudroid.ui.v2.hud.editor

import com.reco1l.andengine.*
import com.reco1l.andengine.container.UIConstraintContainer
import com.reco1l.andengine.container.UIContainer
import com.reco1l.andengine.container.UILinearContainer
import com.reco1l.andengine.container.Orientation
import com.reco1l.andengine.shape.*
import com.reco1l.andengine.sprite.UISprite
import com.reco1l.andengine.text.*
import com.reco1l.framework.Color4
import com.osudroid.ui.v2.hud.HUDElement
import com.osudroid.utils.updateThread
import com.reco1l.andengine.component.*
import org.anddev.andengine.input.touch.TouchEvent
import ru.nsu.ccfit.zuev.osu.ResourceManager
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

class HUDElementOverlay(private val element: HUDElement) : UIConstraintContainer() {


    /**
     * The position of the outline box that represents the element.
     */
    val outlinePosition
        get() = outline.absolutePosition


    private val outline = UIBox().apply {
        paintStyle = PaintStyle.Outline
        color = Color4(0xFFF27272)
        lineWidth = 8f
    }

    private val toolbar = UILinearContainer().apply {
        anchor = Anchor.TopCenter
        origin = Anchor.BottomCenter
        orientation = Orientation.Horizontal
        spacing = 4f
        y = -10f

        // Toolbar buttons:

        attachChild(Button("delete", Color4(0xFF260000)) {
            updateThread {
                element.remove()
            }
        })

        attachChild(Button("restore") {
            element.restore()
        })

        attachChild(Button(label = "-15°", width = 62f) {
            element.rotateBy(-15f)
        })

        attachChild(Button(label = "+15°", width = 62f) {
            element.rotateBy(15f)
        })

        attachChild(Button(label = "H") {
            element.flipHorizontally()
        })

        attachChild(Button(label = "V") {
            element.flipVertically()
        })

    }

    private val nameText = UIText().apply {
        anchor = Anchor.BottomCenter
        origin = Anchor.TopCenter
        font = ResourceManager.getInstance().getFont("smallFont")
        color = Color4(0xFFF27272)
        text = element.name
    }

    private var shownRotation = Float.NaN


    init {
        alpha = 0f
        setSize(FillParent, FillParent)

        attachChild(outline)
        attachChild(toolbar)
        attachChild(nameText)

        addConstraint(toolbar, outline)
        addConstraint(nameText, outline)

        val topLeftTip = Tip().apply { anchor = Anchor.BottomLeft }
        val topRightTip = Tip().apply { anchor = Anchor.BottomRight }
        val bottomLeftTip = Tip().apply { anchor = Anchor.TopLeft }
        val bottomRightTip = Tip().apply { anchor = Anchor.TopRight }

        attachChild(topLeftTip)
        attachChild(topRightTip)
        attachChild(bottomLeftTip)
        attachChild(bottomRightTip)

        addConstraint(topLeftTip, outline)
        addConstraint(topRightTip, outline)
        addConstraint(bottomLeftTip, outline)
        addConstraint(bottomRightTip, outline)
    }


    /**
     * Updates the outline box to match the element's position and size.
     */
    fun updateOutline() {
        // We need to cancel scale center
        // Mirrored elements report a negative transformed size, the outline is always positive.
        val width = abs(element.transformedWidth)
        val height = abs(element.transformedHeight)

        outline.x = element.anchorPositionX + element.x - (width * element.origin.x)
        outline.y = element.anchorPositionY + element.y - (height * element.origin.y)

        outline.width = width
        outline.height = height
    }


    override fun onAreaTouched(event: TouchEvent, localX: Float, localY: Float): Boolean {
        if (alpha == 1f) {
            return super.onAreaTouched(event, localX, localY)
        }
        return false
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        updateOutline()

        // The name doubles as a readout for the rotation applied from the toolbar.
        if (shownRotation != element.rotation) {
            shownRotation = element.rotation
            nameText.text = if (element.rotation == 0f) {
                element.name
            } else {
                "${element.name} • ${element.rotation.roundToInt()}°"
            }
        }

        // Ensure that the toolbar does not go out of the screen.
        if (outline.y - toolbar.height < 0f) {
            toolbar.anchor = Anchor.BottomCenter
            toolbar.origin = Anchor.TopCenter
        } else {
            toolbar.anchor = Anchor.TopCenter
            toolbar.origin = Anchor.BottomCenter
        }

        // Show only the tips that are not at the origin.
        mChildren?.forEach {
            if (it is Tip) {
                it.isVisible = it.anchor.x != element.origin.x && it.anchor.y != element.origin.y
            }
        }

        super.onManagedUpdate(deltaTimeSec)
    }


    /**
     * Represents a tip in the overlay toolbar.
     */
    private inner class Tip : UIContainer() {

        init {
            origin = Anchor.Center
            setSize(TIP_SIZE, TIP_SIZE)

            // The tip container is bigger than the actual tip in order to make it easier to touch.
            attachChild(UIBox().apply {
                anchor = Anchor.Center
                origin = Anchor.Center
                color = Color4(0xFFF27272)
                cornerRadius = TIP_SIZE
                relativeSizeAxes = Axes.Both
                setSize(0.5f, 0.5f)
            })
        }


        private var initialX = 0f
        private var initialY = 0f

        override fun onAreaTouched(event: TouchEvent, localX: Float, localY: Float): Boolean {

            if (event.isActionDown) {
                initialX = localX
                initialY = localY
                return true
            }

            if (event.isActionMove) {
                var deltaX = localX - initialX
                var deltaY = localY - initialY

                if (anchor.x == 0f) {
                    deltaX = -deltaX
                }

                if (anchor.y == 0f) {
                    deltaY = -deltaY
                }

                val deltaScaleX = deltaX / abs(element.transformedWidth)
                val deltaScaleY = deltaY / abs(element.transformedHeight)

                val scaleX = (abs(element.scaleX) + deltaScaleX).coerceIn(0.5f, 5f)
                val scaleY = (abs(element.scaleY) + deltaScaleY).coerceIn(0.5f, 5f)

                element.setScale(scaleX * element.scaleX.sign, scaleY * element.scaleY.sign)
                return true
            }

            return false
        }
    }


    /**
     * Represents a button in the overlay toolbar.
     */
    private inner class Button(
        texture: String? = null,
        back: Color4 = Color4(0xFF002626),
        label: String? = null,
        width: Float = BUTTON_SIZE,
        val action: () -> Unit
    ) : UIContainer() {

        init {
            setSize(width, BUTTON_SIZE)
            scaleCenter = Anchor.Center

            attachChild(UIBox().apply {
                cornerRadius = 12f
                color = back
                relativeSizeAxes = Axes.Both
                setSize(1f, 1f)
            })

            if (texture != null) {
                attachChild(UISprite().apply {
                    textureRegion = ResourceManager.getInstance().getTexture(texture)
                    anchor = Anchor.Center
                    origin = Anchor.Center
                    relativeSizeAxes = Axes.Both
                    setSize(0.8f, 0.8f)
                })
            } else {
                attachChild(UIText().apply {
                    font = ResourceManager.getInstance().getFont("smallFont")
                    text = label.orEmpty()
                    anchor = Anchor.Center
                    origin = Anchor.Center
                })
            }
        }

        override fun onAreaTouched(event: TouchEvent, localX: Float, localY: Float): Boolean {
            if (event.isActionUp) {
                action()
                clearEntityModifiers()
                beginModifierSequence {
                    scaleTo(0.9f, 0.1f)
                    then()
                    scaleTo(1f, 0.1f)
                }
                return true
            }

            if (event.isActionDown) {
                return true
            }

            return false
        }
    }


    companion object {
        private const val TIP_SIZE = 36f
        private const val BUTTON_SIZE = 46f
    }

}
package com.osudroid.ui.v2.hud.elements

import com.edlplan.framework.utils.FloatArraySlice
import com.osudroid.difficulty.StrainSection
import com.osudroid.ui.v2.hud.HUDElement
import com.reco1l.andengine.Anchor
import com.reco1l.andengine.shape.UITriangleMesh
import com.reco1l.framework.Color4
import com.reco1l.framework.HexComposition
import org.anddev.andengine.engine.camera.Camera
import org.anddev.andengine.opengl.util.GLHelper
import org.json.JSONObject
import ru.nsu.ccfit.zuev.osu.game.GameScene
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max
import kotlin.math.min

/**
 * Port of danser-go's strain graph (`app/states/components/overlays/play/straingraph.go`).
 *
 * The data source is osu!droid's own difficulty skills (400 ms strain sections); the
 * curve construction (section merging, baseline removal, squaring, progress clipping),
 * colours, outline and dimensions follow danser's implementation.
 */
class HUDStrainGraph : HUDElement() {

    private var graphWidth = 130f
    private var graphHeight = 70f
    private var graphOpacity = 1f

    private var backgroundColor = Color4(0xFF333333)
    private var foregroundColor = Color4(0xFFE45EEB)

    private var outlineShow = false
    private var outlineWidth = 2f

    private val backgroundMesh = UITriangleMesh().apply {
        color = backgroundColor
        alpha = graphOpacity
    }

    private val foregroundMesh = UITriangleMesh().apply {
        color = foregroundColor
        alpha = graphOpacity
    }

    private val outlineMesh = UITriangleMesh().apply {
        color = Color4.White
        alpha = graphOpacity
    }

    private var sections: Array<StrainSection>? = null
    private var lastSections: Array<StrainSection>? = null
    private var lastWidth = 0f
    private var lastHeight = 0f
    private var lastProgress = -1f

    private var pointsX = FloatArray(0)
    private var pointsY = FloatArray(0)


    init {
        setSize(graphWidth, graphHeight)
        backgroundMesh.setContentSize(graphWidth, graphHeight)
        foregroundMesh.setContentSize(graphWidth, graphHeight)
        outlineMesh.setContentSize(graphWidth, graphHeight)

        attachChild(backgroundMesh)
        attachChild(foregroundMesh)
        attachChild(outlineMesh)
    }


    override fun getSettings() = JSONObject().apply {
        put("width", graphWidth.toDouble())
        put("height", graphHeight.toDouble())
        put("opacity", graphOpacity.toDouble())
        put("showOutline", outlineShow)
        put("outlineWidth", outlineWidth.toDouble())
        put("backgroundColor", hex(backgroundColor))
        put("foregroundColor", hex(foregroundColor))
    }

    override fun setSettings(settings: JSONObject?) {
        if (settings == null) {
            return
        }

        graphWidth = settings.optDouble("width", graphWidth.toDouble()).toFloat().coerceAtLeast(10f)
        graphHeight = settings.optDouble("height", graphHeight.toDouble()).toFloat().coerceAtLeast(10f)
        graphOpacity = settings.optDouble("opacity", graphOpacity.toDouble()).toFloat().coerceIn(0f, 1f)
        outlineShow = settings.optBoolean("showOutline", outlineShow)
        outlineWidth = settings.optDouble("outlineWidth", outlineWidth.toDouble()).toFloat().coerceAtLeast(0.5f)

        settings.optString("backgroundColor", "").takeIf { it.isNotEmpty() }?.let {
            runCatching { Color4(it, HexComposition.AARRGGBB) }.onSuccess { color -> backgroundColor = color }
        }
        settings.optString("foregroundColor", "").takeIf { it.isNotEmpty() }?.let {
            runCatching { Color4(it, HexComposition.AARRGGBB) }.onSuccess { color -> foregroundColor = color }
        }

        setSize(graphWidth, graphHeight)
        backgroundMesh.setContentSize(graphWidth, graphHeight)
        foregroundMesh.setContentSize(graphWidth, graphHeight)
        outlineMesh.setContentSize(graphWidth, graphHeight)

        backgroundMesh.color = backgroundColor
        foregroundMesh.color = foregroundColor
        backgroundMesh.alpha = graphOpacity
        foregroundMesh.alpha = graphOpacity
        outlineMesh.alpha = graphOpacity

        lastWidth = 0f
        lastHeight = 0f
    }


    override fun onGameplayUpdate(gameScene: GameScene, secondsElapsed: Float) {
        sections = gameScene.strainSections

        val time = gameScene.elapsedTime * 1000f
        val current = sections

        if (current == null || current.size < 2) {
            backgroundMesh.isVisible = false
            foregroundMesh.isVisible = false
            outlineMesh.isVisible = false
            return
        }

        backgroundMesh.isVisible = true
        foregroundMesh.isVisible = true
        outlineMesh.isVisible = outlineShow

        val startTime = current[0].startTime
        val endTime = current[current.size - 1].startTime + SECTION_LENGTH
        val progress = ((time - startTime) / max(endTime - startTime, 1.0)).toFloat().coerceIn(0f, 1f)

        if (current !== lastSections || graphWidth != lastWidth || graphHeight != lastHeight || progress != lastProgress) {
            lastSections = current
            lastWidth = graphWidth
            lastHeight = graphHeight
            lastProgress = progress

            buildCurve(current)
            buildFill(backgroundMesh, 0f, graphWidth)
            buildFill(foregroundMesh, 0f, graphWidth * progress)
            buildOutline(current, startTime, endTime)
        }
    }


    /**
     * Mirrors danser's generateCurve(): merge sections so wider graphs show more
     * detail, remove the star rating baseline and square the normalized value.
     */
    private fun buildCurve(data: Array<StrainSection>) {
        val start = data[0].startTime
        val end = data[data.size - 1].startTime + SECTION_LENGTH
        val duration = max(end - start, 1.0)

        val sectionSize = max((duration / 30000.0 * (200.0 / graphWidth)).toInt(), 1)
        val sections = (data.size - 1) / sectionSize

        val xs = ArrayList<Float>(sections + 3)
        val values = ArrayList<Float>(sections + 3)

        xs += 0f
        values += 0f

        var maxStrain = 0f

        for (i in 0..sections) {
            val begin = i * sectionSize
            val limit = min(data.size, begin + sectionSize)
            var localMax = 0f

            for (j in begin until limit) {
                localMax = max(localMax, (data[j].value - BASE_LINE).toFloat())
            }

            maxStrain = max(maxStrain, localMax)
            xs += ((data[0].startTime + (i.toDouble() / max(1, sections)) * duration - start) / duration * graphWidth).toFloat()
            values += localMax
        }

        if (xs.last() < graphWidth) {
            xs += graphWidth
            values += values.last()
        }

        if (maxStrain <= 0f) {
            maxStrain = 1f
        }

        pointsX = xs.toFloatArray()
        pointsY = FloatArray(values.size) { i ->
            val normalized = max(values[i], 0f) / maxStrain
            graphHeight - normalized * normalized * graphHeight
        }
    }

    private fun sampleY(x: Float): Float {
        if (pointsX.isEmpty() || x <= pointsX[0]) {
            return graphHeight
        }

        val last = pointsX.lastIndex
        if (x >= pointsX[last]) {
            return pointsY[last]
        }

        var low = 0
        var high = last

        while (high - low > 1) {
            val mid = (low + high) / 2
            if (pointsX[mid] <= x) low = mid else high = mid
        }

        val span = pointsX[high] - pointsX[low]
        if (span <= 0f) {
            return pointsY[low]
        }

        val t = (x - pointsX[low]) / span
        return pointsY[low] + (pointsY[high] - pointsY[low]) * t
    }

    private fun buildFill(mesh: UITriangleMesh, fromX: Float, toX: Float) {
        if (toX <= fromX + 0.1f) {
            mesh.vertices.length = 0
            return
        }

        val step = 1f
        val vertices = ArrayList<Float>(((toX - fromX) / step * 12).toInt() + 12)
        var x = fromX

        while (x < toX) {
            val next = min(x + step, toX)
            val y1 = sampleY(x)
            val y2 = sampleY(next)

            vertices += x; vertices += graphHeight
            vertices += x; vertices += y1
            vertices += next; vertices += y2

            vertices += x; vertices += graphHeight
            vertices += next; vertices += y2
            vertices += next; vertices += graphHeight

            x = next
        }

        setVertices(mesh, vertices.toFloatArray())
    }

    private fun buildOutline(data: Array<StrainSection>, start: Double, end: Double) {
        if (!outlineShow) {
            outlineMesh.vertices.length = 0
            return
        }

        val half = outlineWidth / 2f
        val vertices = ArrayList<Float>()

        var previousX = 0f
        var previousY = sampleY(0f)

        var x = 1f
        while (x <= graphWidth) {
            val y = sampleY(x)
            addLine(vertices, previousX, previousY, x, y, half)
            previousX = x
            previousY = y
            x += 1f
        }

        setVertices(outlineMesh, vertices.toFloatArray())
    }

    private fun addLine(out: ArrayList<Float>, x1: Float, y1: Float, x2: Float, y2: Float, half: Float) {
        out += x1; out += y1 - half
        out += x1; out += y1 + half
        out += x2; out += y2 + half

        out += x1; out += y1 - half
        out += x2; out += y2 + half
        out += x2; out += y2 - half
    }

    private fun setVertices(mesh: UITriangleMesh, values: FloatArray) {
        mesh.vertices.ary = values
        mesh.vertices.offset = 0
        mesh.vertices.length = values.size
    }

    override fun onManagedDraw(gl: GL10, camera: Camera) {
        GLHelper.enableBlend(gl)
        GLHelper.blendFunction(gl, GL10.GL_SRC_ALPHA, GL10.GL_ONE_MINUS_SRC_ALPHA)
        super.onManagedDraw(gl, camera)
    }

    private fun hex(color: Color4) = String.format("#%08X", color.toInt())

    companion object {
        private const val SECTION_LENGTH = 400.0

        /** Derived from the star rating formula with all difficulty values at 0. */
        private const val BASE_LINE = 0.1401973407499798
    }
}

package com.edlplan.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

/**
 * Small chart used by the beatmap page.
 *
 * Two modes:
 * - [setSeries]: a normalised 0..1 line/area chart (the strain flow).
 * - [setBars]: plain bars (the PP distribution of the top scores).
 */
class ChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val density = resources.displayMetrics.density

    private val accent = 0xFFF37373.toInt()

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        color = accent
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x33F37373
    }

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = accent
    }

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = 0xFF2C2C3C.toInt()
    }

    private var series: FloatArray = FloatArray(0)
    private var bars: FloatArray = FloatArray(0)
    private var barMode = false

    private val path = Path()

    /** Shows a normalised line chart; values are clamped to 0..1. */
    fun setSeries(values: FloatArray) {
        series = values
        barMode = false
        invalidate()
    }

    /** Shows bars scaled to the largest value. */
    fun setBars(values: FloatArray) {
        bars = values
        barMode = true
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val padX = 2f * density
        val padTop = 6f * density
        val padBottom = 6f * density
        val innerW = w - padX * 2
        val innerH = h - padTop - padBottom
        if (innerW <= 0f || innerH <= 0f) return

        canvas.drawLine(padX, h - padBottom, w - padX, h - padBottom, basePaint)

        if (barMode) {
            drawBars(canvas, padX, padTop, innerW, innerH, h - padBottom)
        } else {
            drawSeries(canvas, padX, padTop, innerW, innerH, h - padBottom)
        }
    }

    private fun drawSeries(
        canvas: Canvas,
        padX: Float,
        padTop: Float,
        innerW: Float,
        innerH: Float,
        baseY: Float,
    ) {
        if (series.size < 2) return

        path.reset()
        series.forEachIndexed { index, raw ->
            val value = raw.coerceIn(0f, 1f)
            val x = padX + innerW * index / (series.size - 1).toFloat()
            val y = padTop + innerH * (1f - value)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        // Area under the line, drawn by closing the same path downwards.
        val area = Path(path)
        area.lineTo(padX + innerW, baseY)
        area.lineTo(padX, baseY)
        area.close()
        canvas.drawPath(area, fillPaint)
        canvas.drawPath(path, linePaint)
    }

    private fun drawBars(
        canvas: Canvas,
        padX: Float,
        padTop: Float,
        innerW: Float,
        innerH: Float,
        baseY: Float,
    ) {
        if (bars.isEmpty()) return

        val max = bars.maxOrNull() ?: 0f
        if (max <= 0f) return

        val slot = innerW / bars.size
        val barWidth = (slot - 2f * density).coerceAtLeast(1f)

        bars.forEachIndexed { index, value ->
            val ratio = (value / max).coerceIn(0f, 1f)
            val barHeight = (innerH * ratio).coerceAtLeast(1f * density)
            val left = padX + index * slot + density
            barPaint.alpha = (90 + ratio * 165).toInt()
            canvas.drawRect(
                left,
                baseY - barHeight,
                left + barWidth,
                baseY,
                barPaint,
            )
        }
        barPaint.alpha = 255
    }
}

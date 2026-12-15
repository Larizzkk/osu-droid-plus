@file:JvmName("Bitmaps")

package com.reco1l.framework

import android.graphics.*
import java.util.stream.IntStream
import kotlin.math.max
import kotlin.math.min
import kotlin.random.*

/**
 * Converts the bitmap to a safe for work version where the content is black and the bounds are red.
 */
@JvmOverloads
fun Bitmap?.paintBitmap(boundSize: Int = 1, boundColor: Int = Random.nextColor(), fillColor: Int = 0x33000000): Bitmap? {

    if (this == null) {
        return null
    }

    val width = getWidth()
    val height = getHeight()

    for (x in 0 until width) {
        for (y in 0 until height) {
            if (x < boundSize || x > width - boundSize || y < boundSize || y > height - boundSize) {
                setPixel(x, y, boundColor)
            } else {
                setPixel(x, y, fillColor)
            }
        }
    }

    return this
}

private const val FRACTION_BITS = 16
private const val ROUNDING = 1 shl (FRACTION_BITS - 1)

/**
 * Blurs the bitmap in place without changing its size.
 *
 * A box blur runs over the rows and then over the columns; repeating it twice
 * gives a smooth result close to a gaussian blur. The default radius scales with
 * the image, so the blur is visible on big beatmap backgrounds and small ones.
 *
 * The bitmap must be software backed, which is the case for decoded files. This
 * runs on the loading thread, never on the render thread. Mutable bitmaps are
 * updated in place (no second bitmap allocation); rows and columns are split
 * across cores for large images.
 */
@JvmOverloads
fun Bitmap.blurBitmap(radius: Int = 0, passes: Int = 2): Bitmap {
    val width = width
    val height = height

    if (width < 2 || height < 2) {
        return this
    }

    val blurRadius = if (radius > 0) radius else max(2, min(width, height) / 100)
    val size = blurRadius * 2 + 1
    // Fixed point reciprocal replaces four integer divisions per pixel.
    val inv = (1 shl FRACTION_BITS) / size

    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)

    val scratch = IntArray(pixels.size)

    repeat(passes) {
        parallelFor(height) { y -> blurRow(y, pixels, scratch, width, blurRadius, inv) }
        parallelFor(width) { x -> blurColumn(x, scratch, pixels, width, height, blurRadius, inv) }
    }

    if (isMutable) {
        setPixels(pixels, 0, width, 0, 0, width, height)
        return this
    }

    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private fun parallelFor(count: Int, action: (Int) -> Unit) {
    if (count >= 64 && Runtime.getRuntime().availableProcessors() > 1) {
        IntStream.range(0, count).parallel().forEach { action(it) }
    } else {
        for (i in 0 until count) {
            action(i)
        }
    }
}

private fun writePixel(a: Int, r: Int, g: Int, b: Int, inv: Int): Int {
    val alpha = (a * inv + ROUNDING) ushr FRACTION_BITS
    val red = (r * inv + ROUNDING) ushr FRACTION_BITS
    val green = (g * inv + ROUNDING) ushr FRACTION_BITS
    val blue = (b * inv + ROUNDING) ushr FRACTION_BITS
    return (alpha shl 24) or (red shl 16) or (green shl 8) or blue
}

private fun blurRow(
    y: Int, src: IntArray, dst: IntArray,
    width: Int, radius: Int, inv: Int,
) {
    val row = y * width
    val last = width - 1
    var a = 0
    var r = 0
    var g = 0
    var b = 0

    for (i in -radius..radius) {
        val color = src[row + i.coerceIn(0, last)]
        a += color ushr 24 and 0xFF
        r += color ushr 16 and 0xFF
        g += color ushr 8 and 0xFF
        b += color and 0xFF
    }

    if (width > radius * 2 + 1) {
        var x = 0

        // Left edge: the removed pixel stays clamped at column 0.
        val firstPixel = src[row]
        while (x < radius) {
            dst[row + x] = writePixel(a, r, g, b, inv)
            val inn = src[row + x + radius + 1]
            a += (inn ushr 24 and 0xFF) - (firstPixel ushr 24 and 0xFF)
            r += (inn ushr 16 and 0xFF) - (firstPixel ushr 16 and 0xFF)
            g += (inn ushr 8 and 0xFF) - (firstPixel ushr 8 and 0xFF)
            b += (inn and 0xFF) - (firstPixel and 0xFF)
            x++
        }

        // Interior: no index clamping at all.
        val interiorEnd = width - radius - 1
        while (x < interiorEnd) {
            dst[row + x] = writePixel(a, r, g, b, inv)
            val out = src[row + x - radius]
            val inn = src[row + x + radius + 1]
            a += (inn ushr 24 and 0xFF) - (out ushr 24 and 0xFF)
            r += (inn ushr 16 and 0xFF) - (out ushr 16 and 0xFF)
            g += (inn ushr 8 and 0xFF) - (out ushr 8 and 0xFF)
            b += (inn and 0xFF) - (out and 0xFF)
            x++
        }

        // Right edge: the added pixel stays clamped at the last column.
        val lastPixel = src[row + last]
        while (x < width) {
            dst[row + x] = writePixel(a, r, g, b, inv)
            val out = src[row + x - radius]
            a += (lastPixel ushr 24 and 0xFF) - (out ushr 24 and 0xFF)
            r += (lastPixel ushr 16 and 0xFF) - (out ushr 16 and 0xFF)
            g += (lastPixel ushr 8 and 0xFF) - (out ushr 8 and 0xFF)
            b += (lastPixel and 0xFF) - (out and 0xFF)
            x++
        }
    } else {
        // Very narrow image: keep the general clamped loop.
        for (x in 0 until width) {
            dst[row + x] = writePixel(a, r, g, b, inv)
            val out = src[row + (x - radius).coerceIn(0, last)]
            val inn = src[row + (x + radius + 1).coerceIn(0, last)]
            a += (inn ushr 24 and 0xFF) - (out ushr 24 and 0xFF)
            r += (inn ushr 16 and 0xFF) - (out ushr 16 and 0xFF)
            g += (inn ushr 8 and 0xFF) - (out ushr 8 and 0xFF)
            b += (inn and 0xFF) - (out and 0xFF)
        }
    }
}

private fun blurColumn(
    x: Int, src: IntArray, dst: IntArray,
    width: Int, height: Int, radius: Int, inv: Int,
) {
    val last = height - 1
    var a = 0
    var r = 0
    var g = 0
    var b = 0

    for (i in -radius..radius) {
        val color = src[i.coerceIn(0, last) * width + x]
        a += color ushr 24 and 0xFF
        r += color ushr 16 and 0xFF
        g += color ushr 8 and 0xFF
        b += color and 0xFF
    }

    if (height > radius * 2 + 1) {
        var y = 0

        // Top edge: the removed pixel stays clamped at row 0.
        val firstPixel = src[x]
        while (y < radius) {
            dst[y * width + x] = writePixel(a, r, g, b, inv)
            val inn = src[(y + radius + 1) * width + x]
            a += (inn ushr 24 and 0xFF) - (firstPixel ushr 24 and 0xFF)
            r += (inn ushr 16 and 0xFF) - (firstPixel ushr 16 and 0xFF)
            g += (inn ushr 8 and 0xFF) - (firstPixel ushr 8 and 0xFF)
            b += (inn and 0xFF) - (firstPixel and 0xFF)
            y++
        }

        val interiorEnd = height - radius - 1
        while (y < interiorEnd) {
            dst[y * width + x] = writePixel(a, r, g, b, inv)
            val out = src[(y - radius) * width + x]
            val inn = src[(y + radius + 1) * width + x]
            a += (inn ushr 24 and 0xFF) - (out ushr 24 and 0xFF)
            r += (inn ushr 16 and 0xFF) - (out ushr 16 and 0xFF)
            g += (inn ushr 8 and 0xFF) - (out ushr 8 and 0xFF)
            b += (inn and 0xFF) - (out and 0xFF)
            y++
        }

        // Bottom edge: the added pixel stays clamped at the last row.
        val lastPixel = src[last * width + x]
        while (y < height) {
            dst[y * width + x] = writePixel(a, r, g, b, inv)
            val out = src[(y - radius) * width + x]
            a += (lastPixel ushr 24 and 0xFF) - (out ushr 24 and 0xFF)
            r += (lastPixel ushr 16 and 0xFF) - (out ushr 16 and 0xFF)
            g += (lastPixel ushr 8 and 0xFF) - (out ushr 8 and 0xFF)
            b += (lastPixel and 0xFF) - (out and 0xFF)
            y++
        }
    } else {
        for (y in 0 until height) {
            dst[y * width + x] = writePixel(a, r, g, b, inv)
            val out = src[(y - radius).coerceIn(0, last) * width + x]
            val inn = src[(y + radius + 1).coerceIn(0, last) * width + x]
            a += (inn ushr 24 and 0xFF) - (out ushr 24 and 0xFF)
            r += (inn ushr 16 and 0xFF) - (out ushr 16 and 0xFF)
            g += (inn ushr 8 and 0xFF) - (out ushr 8 and 0xFF)
            b += (inn and 0xFF) - (out and 0xFF)
        }
    }
}

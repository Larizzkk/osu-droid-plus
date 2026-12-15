package com.edlplan.ui

/**
 * Approximate difficulty flow of a `.osu` file.
 *
 * Same logic as the server's `/beatmap` page: keep hit object times and
 * positions, measure spacing per unit of time, bucket the result into a small
 * fixed number of sections and normalise it to 0..1. This is not the official
 * osu! strain algorithm; it only shows where a map gets intense.
 */
object StrainCalculator {

    data class Series(
        /** Normalised 0..1 peaks. */
        val points: FloatArray,
        /** Time of the last hit object in milliseconds. */
        val durationMs: Long,
        val objects: Int,
    )

    private const val MAX_POINTS = 160
    private const val MAX_HITS = 20_000
    private const val MAX_FILE_BYTES = 700_000

    fun compute(content: String?): Series? {
        if (content.isNullOrBlank() || content.length > MAX_FILE_BYTES) return null

        val hits = parseHitObjects(content)
        if (hits.size < 5) return null

        val rawTimes = ArrayList<Long>(hits.size)
        val rawValues = ArrayList<Float>(hits.size)

        for (index in 1 until hits.size) {
            val previous = hits[index - 1]
            val hit = hits[index]
            val gap = (hit.time - previous.time).coerceAtLeast(40L)
            val distance = Math.hypot((hit.x - previous.x).toDouble(), (hit.y - previous.y).toDouble())
            val strain = (distance / gap).toFloat().coerceAtMost(8f)
            rawTimes.add(hit.time)
            rawValues.add(strain)
        }

        if (rawTimes.isEmpty()) return null

        val durationMs = hits.last().time
        val target = (durationMs / 8000L).toInt().coerceIn(24, MAX_POINTS)
        val section = durationMs.toFloat() / target

        val peaks = FloatArray(target)
        for (index in rawValues.indices) {
            val bucket = ((rawTimes[index] / section).toInt()).coerceIn(0, target - 1)
            if (rawValues[index] > peaks[bucket]) peaks[bucket] = rawValues[index]
        }

        // Fill empty sections from the nearest non-empty neighbour so the curve
        // has no holes, without spreading values across the whole map.
        for (index in peaks.indices) {
            if (peaks[index] > 0f) continue
            var left = index - 1
            var right = index + 1
            while (left >= 0 && peaks[left] == 0f) left -= 1
            while (right < peaks.size && peaks[right] == 0f) right += 1
            val l = if (left >= 0) peaks[left] else 0f
            val r = if (right < peaks.size) peaks[right] else 0f
            peaks[index] = if (l > 0f && r > 0f) (l + r) / 2f else if (l > 0f) l else r
        }

        // Normalise against a high percentile so one spike does not flatten the rest.
        val sorted = peaks.filter { it > 0f }.sorted()
        val reference = if (sorted.isNotEmpty()) {
            sorted[(sorted.size * 0.95f).toInt().coerceAtMost(sorted.size - 1)]
        } else {
            0f
        }
        val norm = if (reference > 0f) reference else peaks.maxOrNull() ?: 1f

        return Series(
            points = FloatArray(peaks.size) { index -> (peaks[index] / norm).coerceIn(0f, 1f) },
            durationMs = durationMs,
            objects = hits.size,
        )
    }

    private data class Hit(val time: Long, val x: Float, val y: Float)

    private fun parseHitObjects(content: String): List<Hit> {
        val start = content.indexOf("[HitObjects]")
        if (start == -1) return emptyList()

        val hits = ArrayList<Hit>()
        val lines = content.substring(start + 12).lineSequence()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("[")) break

            val parts = trimmed.split(',')
            if (parts.size < 4) continue

            val time = parts[2].trim().toLongOrNull() ?: continue
            val type = parts[3].trim().toIntOrNull() ?: 0
            // Spinners and their hold durations would flatten the curve.
            if (type and 8 != 0) continue

            val x = parts[0].trim().toFloatOrNull() ?: 256f
            val y = parts[1].trim().toFloatOrNull() ?: 192f
            hits.add(Hit(time, x, y))

            if (hits.size >= MAX_HITS) break
        }

        hits.sortBy { it.time }
        return hits
    }
}

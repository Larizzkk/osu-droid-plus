package com.osudroid.mods

import com.osudroid.beatmaps.Beatmap
import com.osudroid.beatmaps.BeatmapProcessor
import com.osudroid.mods.settings.FloatModSetting
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ensureActive

/**
 * Represents the Practice mod.
 *
 * The mod trims the beatmap to the selected time range, so gameplay starts at [startTime] and ends after [endTime].
 * Both settings are expressed in seconds. An [endTime] of `0` means the end of the beatmap.
 */
class ModPractice : Mod(), IModApplicableToBeatmap {

    /**
     * The time at which the practiced section starts, in seconds.
     */
    var startTime by FloatModSetting(
        name = "Start time",
        key = "startTime",
        valueFormatter = { formatTime(it) },
        defaultValue = 0f,
        minValue = 0f,
        maxValue = 0f,
        step = 0.1f,
        precision = 1,
        orderPosition = 0
    )

    /**
     * The time at which the practiced section ends, in seconds.
     *
     * A value of `0` means the end of the beatmap.
     */
    var endTime by FloatModSetting(
        name = "End time",
        key = "endTime",
        valueFormatter = { if (it <= 0f) "Map end" else formatTime(it) },
        defaultValue = 0f,
        minValue = 0f,
        maxValue = 0f,
        step = 0.1f,
        precision = 1,
        orderPosition = 1
    )

    override val name = "Practice"
    override val acronym = "PR"
    override val description = "Practice any section of a beatmap."
    override val type = ModType.Conversion
    override val isRanked = false
    override val requiresConfiguration = true
    override val isValidForMultiplayer = false
    override val isValidForMultiplayerAsFreeMod = false
    override val hasIconTexture = false

    /**
     * Updates the selectable time range to the bounds of [beatmap].
     *
     * The start time can point at any object, while the end time can extend to the end of the last object.
     */
    fun setBeatmapBounds(beatmap: Beatmap) {
        val objects = beatmap.hitObjects.objects

        val startMax = objects.lastOrNull()?.startTime?.div(1000.0)?.toFloat() ?: 0f
        val endMax = objects.lastOrNull()?.endTime?.div(1000.0)?.toFloat() ?: 0f

        getModSettingDelegate<FloatModSetting>(::startTime).maxValue = max(0f, startMax)
        getModSettingDelegate<FloatModSetting>(::endTime).maxValue = max(0f, endMax)
    }

    override fun applyToBeatmap(beatmap: Beatmap, scope: CoroutineScope?) {
        val objects = beatmap.hitObjects.objects

        if (objects.isEmpty() || (startTime <= 0f && endTime <= 0f)) {
            return
        }

        val startMs = startTime * 1000.0
        val selectedEndMs = if (endTime > 0f) endTime * 1000.0 else objects.last().endTime

        // Do not trim the beatmap if the selected range is empty or does not contain a playable object.
        if (selectedEndMs < startMs) {
            return
        }

        val remaining = objects.filter {
            scope?.ensureActive()
            it.startTime >= startMs && it.startTime <= selectedEndMs
        }

        if (remaining.isEmpty()) {
            return
        }

        // Re-add the objects through the container so its object and slider counts match the trimmed beatmap.
        beatmap.hitObjects.clear()
        beatmap.hitObjects.sliderRepeatCount = 0
        beatmap.hitObjects.sliderTickCount = 0
        beatmap.hitObjects.add(remaining)

        // Combo information and stacking were calculated for the full beatmap before this mod was applied.
        // Rebuild both for the trimmed object list so the first object of the section starts a fresh combo.
        remaining.forEach { it.isLastInCombo = false }

        val processor = BeatmapProcessor(beatmap, scope)
        processor.preProcess()
        processor.postProcess()
    }

    private fun formatTime(seconds: Float): String {
        val totalSeconds = seconds.roundToInt().coerceAtLeast(0)

        return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
    }
}

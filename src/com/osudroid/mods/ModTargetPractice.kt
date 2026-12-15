package com.osudroid.mods

import com.osudroid.GameMode
import com.osudroid.beatmaps.Beatmap
import com.osudroid.beatmaps.BeatmapProcessor
import com.osudroid.beatmaps.hitobjects.BankHitSampleInfo
import com.osudroid.beatmaps.hitobjects.HitCircle
import com.osudroid.beatmaps.hitobjects.HitObject
import com.osudroid.beatmaps.hitobjects.HitSampleInfo
import com.osudroid.beatmaps.hitobjects.Slider
import com.osudroid.beatmaps.sections.BeatmapDifficulty
import com.osudroid.beatmaps.timings.BreakPeriod
import com.osudroid.beatmaps.timings.TimingControlPoint
import com.osudroid.math.Precision
import com.osudroid.math.Random
import com.osudroid.math.Vector2
import com.osudroid.mods.settings.BooleanModSetting
import com.osudroid.mods.settings.NullableIntegerModSetting
import com.osudroid.utils.HitObjectGenerationUtils
import com.osudroid.utils.isInstanceOfAny
import kotlin.jvm.JvmName
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ensureActive

/**
 * A port of osu!'s Target Practice mod.
 *
 * Replaces the beatmap's hit objects with circles placed on every beat of the song. The circles are positioned
 * procedurally, approach circles are hidden, and the approach rate is halved to make the generated pattern easier to
 * read.
 */
class ModTargetPractice : Mod(), IModApplicableToBeatmap, IModApplicableToDifficulty {

    /**
     * A fixed seed for the generated pattern. `null` chooses a random seed.
     */
    var seed by NullableIntegerModSetting(
        name = "Seed",
        key = "seed",
        valueFormatter = { it?.toString() ?: "Random" },
        defaultValue = null,
        useManualInput = true,
        orderPosition = 0
    )

    /**
     * Whether metronome ticks should play in the background.
     */
    @get:JvmName("isMetronome")
    var metronome by BooleanModSetting(
        name = "Metronome ticks",
        key = "metronome",
        defaultValue = true,
        orderPosition = 1
    )

    override val name = "Target Practice"
    override val acronym = "TP"
    override val isLazerMod = true
    override val description = "Practice keeping up with the beat of the song."
    override val type = ModType.Conversion
    override val isRanked = false
    override val isValidForMultiplayer = false
    override val isValidForMultiplayerAsFreeMod = false

    override fun isCompatibleWith(other: Mod) =
        !other.isInstanceOfAny(
            ModApproachDifferent::class,
            ModDifficultyAdjust::class,
            ModHidden::class,
            ModNoFail::class,
            ModPractice::class,
            ModRandom::class,
            ModRandomPlus::class,
            ModSuddenDeath::class,
            ModTraceable::class
        ) && super.isCompatibleWith(other)

    override fun applyToDifficulty(
        mode: GameMode,
        difficulty: BeatmapDifficulty,
        adjustmentMods: Iterable<IModFacilitatesAdjustment>
    ) {
        // Halve AR to increase preempt time, matching osu!'s Target Practice mod.
        difficulty.ar *= 0.5f
    }

    override fun applyToBeatmap(beatmap: Beatmap, scope: CoroutineScope?) {
        val originalObjects = beatmap.hitObjects.objects.sortedBy { it.startTime }

        if (originalObjects.isEmpty()) {
            return
        }

        val actualSeed = seed ?: Random.nextInt().also { seed = it }
        val rng = Random(actualSeed)
        val beats = generateBeats(beatmap, originalObjects)

        if (beats.isEmpty()) {
            return
        }

        val comboGroups = beats.map { beat ->
            val original = originalObjects.lastOrNull { almostBigger(beat, it.startTime) }
            original?.comboIndex ?: 0
        }

        // Make combo indices continuous before using them for the jump distance calculation.
        val groupIds = mutableMapOf<Int, Int>()

        for (group in comboGroups) {
            if (!groupIds.containsKey(group)) {
                groupIds[group] = groupIds.size
            }
        }

        val comboIndices = comboGroups.map { groupIds.getValue(it) }
        val firstInCombo = comboIndices.indices.map { i ->
            i == 0 || comboIndices[i] != comboIndices[i - 1]
        }
        val lastInCombo = comboIndices.indices.map { i ->
            i == comboIndices.lastIndex || comboIndices[i] != comboIndices[i + 1]
        }

        val circles = beats.mapIndexed { i, beat ->
            scope?.ensureActive()

            HitCircle(
                startTime = beat,
                position = HitObjectGenerationUtils.playfieldCenter,
                isNewCombo = firstInCombo[i],
                comboOffset = 0
            ).also {
                it.isLastInCombo = lastInCombo[i]
                it.applyDefaults(beatmap.controlPoints, beatmap.difficulty, beatmap.mode, scope)
            }
        }

        addHitSamples(circles, originalObjects)

        // The generated objects never overlap with each other, so stacking is intentionally not applied here.
        randomizeCirclePositions(circles, comboIndices, firstInCombo, lastInCombo, rng, scope)

        beatmap.hitObjects.clear()
        beatmap.hitObjects.sliderRepeatCount = 0
        beatmap.hitObjects.sliderTickCount = 0
        beatmap.hitObjects.add(circles)

        BeatmapProcessor(beatmap, scope).preProcess()
    }

    /**
     * Generates a circle start time for every beat between the first and last original objects, skipping breaks.
     */
    private fun generateBeats(beatmap: Beatmap, originalObjects: List<HitObject>): MutableList<Double> {
        val startTime = originalObjects.first().startTime
        val endTime = originalObjects.maxOf { it.endTime }
        val beats = mutableListOf<Double>()

        for (timingPoint in beatmap.controlPoints.timing.controlPoints) {
            if (timingPoint.msPerBeat <= 0 || definitelyBigger(timingPoint.time, endTime)) {
                continue
            }

            var i = 0
            var currentTime = timingPoint.time

            while (!definitelyBigger(currentTime, endTime) &&
                beatmap.controlPoints.timing.controlPointAt(currentTime) === timingPoint
            ) {
                beats.add(floor(currentTime))
                i++
                currentTime = timingPoint.time + i * timingPoint.msPerBeat
            }
        }

        beats.removeAll { beat ->
            !almostBigger(beat, startTime) || isInsideBreakPeriod(originalObjects, beatmap.events.breaks, beat)
        }

        // Remove beats that are too close to the next one, e.g. at timing point changes.
        for (i in beats.size - 2 downTo 0) {
            val beatLength = beatmap.controlPoints.timing.controlPointAt(beats[i]).msPerBeat

            if (!definitelyBigger(beats[i + 1] - beats[i], beatLength / 2)) {
                beats.removeAt(i)
            }
        }

        return beats
    }

    private fun isInsideBreakPeriod(
        originalObjects: List<HitObject>,
        breaks: List<BreakPeriod>,
        time: Double
    ) = breaks.any { breakPeriod ->
        val firstObjectAfterBreak = originalObjects.firstOrNull {
            almostBigger(it.startTime, breakPeriod.endTime.toDouble())
        }

        almostBigger(time, breakPeriod.startTime.toDouble()) &&
            (firstObjectAfterBreak == null || definitelyBigger(firstObjectAfterBreak.startTime, time))
    }

    private fun addHitSamples(circles: List<HitCircle>, originalObjects: List<HitObject>) {
        for (circle in circles) {
            val samples = getSamplesAtTime(originalObjects, circle.startTime)
                ?: getClosestHitObject(originalObjects, circle.startTime).samples
                    .filterNot { it is BankHitSampleInfo && it.name in HIT_SAMPLE_ADDITIONS }

            circle.samples = samples.toMutableList()
        }
    }

    private fun getSamplesAtTime(
        originalObjects: List<HitObject>,
        time: Double
    ): List<HitSampleInfo>? {
        val sampleObject = originalObjects.firstOrNull { hitObject ->
            if (almostEquals(time, hitObject.startTime)) {
                return@firstOrNull true
            }

            if (hitObject !is Slider) {
                return@firstOrNull false
            }

            if (!almostBigger(time, hitObject.startTime) || !almostBigger(hitObject.endTime, time)) {
                return@firstOrNull false
            }

            nodeIndexFromTime(hitObject, time - hitObject.startTime) != -1
        } ?: return null

        if (sampleObject is Slider) {
            val nodeIndex = nodeIndexFromTime(sampleObject, time - sampleObject.startTime)

            return sampleObject.nodeSamples.getOrNull(nodeIndex)
        }

        return sampleObject.samples
    }

    private fun getClosestHitObject(originalObjects: List<HitObject>, time: Double): HitObject {
        val precedingIndex = originalObjects.indexOfLast { it.startTime < time }

        if (precedingIndex <= 0) {
            return originalObjects.first()
        }

        if (precedingIndex == originalObjects.lastIndex) {
            return originalObjects.last()
        }

        val preceding = originalObjects[precedingIndex]
        val succeeding = originalObjects[precedingIndex + 1]

        return if (succeeding.startTime - time < time - preceding.startTime) succeeding else preceding
    }

    private fun nodeIndexFromTime(slider: Slider, timeSinceStart: Double): Int {
        val spanDuration = slider.duration / slider.spanCount

        if (spanDuration <= 0) {
            return -1
        }

        val nodeIndex = timeSinceStart / spanDuration

        return if (almostEquals(nodeIndex, round(nodeIndex))) nodeIndex.roundToInt() else -1
    }

    private fun randomizeCirclePositions(
        circles: List<HitCircle>,
        comboIndices: List<Int>,
        firstInCombo: List<Boolean>,
        lastInCombo: List<Boolean>,
        rng: Random,
        scope: CoroutineScope?
    ) {
        if (circles.isEmpty()) {
            return
        }

        fun nextSingle(max: Float = 1f) = (rng.nextDouble() * max).toFloat()

        val twoPi = (2 * PI).toFloat()
        val maxComboIndex = comboIndices.maxOrNull() ?: 0
        var direction = twoPi * nextSingle()

        for (i in circles.indices) {
            scope?.ensureActive()

            val circle = circles[i]
            val lastPosition = if (i == 0) {
                HitObjectGenerationUtils.playfieldCenter
            } else {
                circles[i - 1].position
            }

            val radius = circle.gameplayRadius.toFloat()
            var distance = if (maxComboIndex == 0) {
                radius
            } else {
                mapRange(comboIndices[i].toFloat(), 0f, maxComboIndex.toFloat(), radius, MAX_BASE_DISTANCE)
            }

            if (firstInCombo[i]) {
                distance *= 1.5f
            }

            if (circle.kiai) {
                distance *= 1.2f
            }

            distance = min(DISTANCE_CAP, distance)

            val precedingObjects = if (i == 0) {
                emptyList()
            } else {
                circles.subList(max(0, i - OVERLAP_CHECK_COUNT), i)
            }

            var tryCount = 0

            do {
                if (tryCount > 0) {
                    direction = twoPi * nextSingle()
                }

                var relativePosition = Vector2(
                    distance * cos(direction),
                    distance * sin(direction)
                )

                relativePosition = HitObjectGenerationUtils.rotateAwayFromEdge(
                    lastPosition,
                    relativePosition,
                    EDGE_ROTATION_MULTIPLIER
                )
                direction = atan2(relativePosition.y, relativePosition.x)

                circle.position = lastPosition + relativePosition
                clampToPlayfield(circle)

                tryCount++

                if (tryCount % 10 == 0) {
                    distance *= 0.9f
                }
            } while (
                distance >= radius * 2 &&
                precedingObjects.any { it.position.getDistance(circle.position) < radius * 2 }
            )

            if (lastInCombo[i]) {
                direction = twoPi * nextSingle()
            } else {
                direction += distance / DISTANCE_CAP * (nextSingle() * twoPi - PI.toFloat())
            }
        }
    }

    private fun clampToPlayfield(hitCircle: HitCircle) {
        val radius = hitCircle.gameplayRadius.toFloat()
        val position = hitCircle.position

        hitCircle.position = Vector2(
            position.x.coerceIn(radius, HitObjectGenerationUtils.playfieldSize.x - radius),
            position.y.coerceIn(radius, HitObjectGenerationUtils.playfieldSize.y - radius)
        )
    }

    private fun mapRange(value: Float, fromLow: Float, fromHigh: Float, toLow: Float, toHigh: Float) =
        (value - fromLow) * (toHigh - toLow) / (fromHigh - fromLow) + toLow

    private fun almostBigger(value1: Double, value2: Double) =
        Precision.almostEquals(value1, value2, TIMING_PRECISION) || value1 > value2

    private fun definitelyBigger(value1: Double, value2: Double) =
        value1 - TIMING_PRECISION > value2

    private fun almostEquals(value1: Double, value2: Double) =
        Precision.almostEquals(value1, value2, TIMING_PRECISION)

    companion object {
        private const val MAX_BASE_DISTANCE = 333f
        private const val DISTANCE_CAP = 380f
        private const val EDGE_ROTATION_MULTIPLIER = 0.75f
        private const val OVERLAP_CHECK_COUNT = 5
        private const val TIMING_PRECISION = 1.0

        private val HIT_SAMPLE_ADDITIONS = setOf(
            BankHitSampleInfo.HIT_WHISTLE,
            BankHitSampleInfo.HIT_FINISH,
            BankHitSampleInfo.HIT_CLAP
        )
    }
}

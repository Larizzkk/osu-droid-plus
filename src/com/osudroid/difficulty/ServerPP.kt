package com.osudroid.difficulty

import com.osudroid.mods.Mod
import com.osudroid.mods.Mod2B
import com.osudroid.mods.ModAutopilot
import com.osudroid.mods.ModRandom
import com.osudroid.mods.ModRandomPlus
import com.osudroid.mods.ModRelax
import ru.nsu.ccfit.zuev.osu.Config
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Client-side mirror of the server PP formulas (server `src/pp-core.mjs`).
 *
 * The server wraps every pool in the same logarithmic skillset/score caps,
 * then applies the score multiplier (notelock, play bonuses, 2B, Random),
 * and finally caps the score again. RX has no extra multiplier and uses the
 * AR bonus formula.
 */
object ServerPP {
    const val MAX_PLAUSIBLE_STARS = 50.0
    const val SKILLSET_CAP_START = 500.0
    const val SKILLSET_CAP_RANGE = 250.0
    const val PP_ENVELOPE_START = 1500.0
    const val PP_ENVELOPE_RANGE = 400.0

    fun softCapSkillset(value: Double): Double {
        if (!value.isFinite() || value <= 0.0) return 0.0
        if (value <= SKILLSET_CAP_START) return value
        return SKILLSET_CAP_START + SKILLSET_CAP_RANGE *
            ln(1.0 + (value - SKILLSET_CAP_START) / SKILLSET_CAP_RANGE)
    }

    fun capScorePP(pp: Double): Double {
        if (!pp.isFinite() || pp <= 0.0) return 0.0
        if (pp <= PP_ENVELOPE_START) return pp
        return PP_ENVELOPE_START + PP_ENVELOPE_RANGE *
            ln(1.0 + (pp - PP_ENVELOPE_START) / PP_ENVELOPE_RANGE)
    }

    private fun norm(p: Double, vararg values: Double): Double =
        values.sumOf { it.coerceAtLeast(0.0).pow(p) }.pow(1.0 / p)

    fun calculateDPP(aim: Double, tap: Double, accuracy: Double, flashlight: Double, misses: Int): Double {
        var multiplier = 1.24
        if (misses > 0) {
            multiplier *= max(0.9, 1.0 - 0.02 * misses)
        }
        val result = norm(
            1.1,
            softCapSkillset(aim),
            softCapSkillset(tap),
            softCapSkillset(accuracy),
            softCapSkillset(flashlight)
        ) * multiplier
        return max(0.0, if (result.isFinite()) result else 0.0)
    }

    fun calculateAPPP(speed: Double, accuracy: Double, flashlight: Double, misses: Int): Double {
        var multiplier = 1.12
        if (misses > 0) {
            multiplier *= max(0.9, 1.0 - 0.02 * misses)
        }
        val result = norm(
            1.1,
            0.0,
            softCapSkillset(speed),
            softCapSkillset(accuracy),
            softCapSkillset(flashlight)
        ) * multiplier
        return max(0.0, if (result.isFinite()) result else 0.0)
    }

    fun calculateRXPP(
        rosuPP: Double,
        ar: Double,
        objects: Int,
        aim: Double = 0.0,
        speed: Double = 0.0,
        accuracy: Double = 0.0,
        flashlight: Double = 0.0
    ): Double {
        var arBonus = 0.0
        if (ar > 10.33) {
            arBonus += 0.4 * (ar - 10.33)
        } else if (ar < 8.0) {
            arBonus += 0.01 * (8.0 - ar)
        }
        val objectScale = min(1.0, objects / 1000.0)

        var base = rosuPP
        val rawNorm = norm(1.1, aim, speed, accuracy, flashlight)
        if (rawNorm > 0.0) {
            val cappedNorm = norm(
                1.1,
                softCapSkillset(aim),
                softCapSkillset(speed),
                softCapSkillset(accuracy),
                softCapSkillset(flashlight)
            )
            base = rosuPP * (cappedNorm / rawNorm)
        }

        val finalPP = base * (1.0 + min(arBonus, arBonus * objectScale))
        return capScorePP(finalPP)
    }

    fun calculateRandomPpMultiplier(mods: Collection<Mod>): Double {
        val randomPlus = mods.filterIsInstance<ModRandomPlus>().firstOrNull()
        if (randomPlus != null) {
            val minimumJump = max(0.0, min(400.0, randomPlus.minimumJump.toDouble()))
            val edgeBias = max(0.0, min(1.0, randomPlus.edgeBias.toDouble()))
            val bonus = 1.3 + 0.0015 * max(0.0, minimumJump - 100.0) + 0.12 * edgeBias
            return bonus.coerceIn(1.3, 1.7)
        }
        val random = mods.filterIsInstance<ModRandom>().firstOrNull() ?: return 1.0
        val aggressive = max(1.0, min(3.0, random.aggressive.toDouble()))
        val sharpness = max(1.0, min(10.0, random.angleSharpness.toDouble()))
        val bonus = 1.15 + 0.10 * (aggressive - 1.0) + 0.015 * max(0.0, sharpness - 7.0)
        return bonus.coerceIn(1.15, 1.45)
    }

    fun calculatePlayBonus(
        acronyms: Set<String>,
        accuracyPercent: Double,
        misses: Int,
        mapDurationSeconds: Double,
        isDailyMap: Boolean = false
    ): Double {
        var bonus = 1.0
        if ("FL" in acronyms) bonus *= 1.12
        if ("HT" in acronyms) bonus *= 1.06
        if ("EZ" in acronyms) bonus *= 1.06

        if (accuracyPercent >= 100.0 && misses == 0) bonus *= 1.06
        else if (accuracyPercent >= 99.5) bonus *= 1.04
        else if (accuracyPercent >= 99.0) bonus *= 1.02

        if (mapDurationSeconds >= 240.0) bonus *= 1.05
        else if (mapDurationSeconds >= 120.0) bonus *= 1.03

        if (isDailyMap) bonus *= 1.10
        return bonus
    }

    /**
     * Server score multiplier for clean plays. RX gets no multiplier.
     * Daily map bonus is not known on the client.
     */
    fun calculateScoreMultiplier(
        mods: Collection<Mod>,
        accuracyPercent: Double,
        misses: Int,
        mapDurationSeconds: Double,
        isDailyMap: Boolean = false
    ): Double {
        if (mods.any { it is ModRelax }) return 1.0

        val acronyms = mods.map { it.acronym.uppercase() }.toSet()
        val notelockDisabled = "NL" in acronyms || Config.isRemoveSliderLock()
        val notelock = if (notelockDisabled) 0.8 else 1.0
        val playBonus = calculatePlayBonus(acronyms, accuracyPercent, misses, mapDurationSeconds, isDailyMap)
        val twoB = if ("2B" in acronyms || mods.any { it is Mod2B }) 0.9 else 1.0
        val random = calculateRandomPpMultiplier(mods)
        return notelock * playBonus * twoB * random
    }

    fun applyScoreEnvelope(basePP: Double, multiplier: Double): Double =
        capScorePP(capScorePP(basePP) * multiplier)

    fun finalizeDPP(
        aim: Double,
        tap: Double,
        accuracy: Double,
        flashlight: Double,
        misses: Int,
        mods: Collection<Mod>,
        accuracyPercent: Double,
        mapDurationSeconds: Double,
        starRating: Double
    ): Double {
        if (!starRating.isFinite() || starRating > MAX_PLAUSIBLE_STARS) return 0.0
        val base = capScorePP(calculateDPP(aim, tap, accuracy, flashlight, misses))
        val multiplier = calculateScoreMultiplier(mods, accuracyPercent, misses, mapDurationSeconds)
        return applyScoreEnvelope(base, multiplier)
    }

    fun finalizeAPPP(
        speed: Double,
        accuracy: Double,
        flashlight: Double,
        misses: Int,
        mods: Collection<Mod>,
        accuracyPercent: Double,
        mapDurationSeconds: Double,
        starRating: Double
    ): Double {
        if (!starRating.isFinite() || starRating > MAX_PLAUSIBLE_STARS) return 0.0
        val base = capScorePP(calculateAPPP(speed, accuracy, flashlight, misses))
        val multiplier = calculateScoreMultiplier(mods, accuracyPercent, misses, mapDurationSeconds)
        return applyScoreEnvelope(base, multiplier)
    }

    fun isAutopilot(mods: Collection<Mod>) = mods.any { it is ModAutopilot }

    fun containsAcronym(mods: Collection<Mod>, acronym: String) =
        mods.any { it.acronym.equals(acronym, ignoreCase = true) }

}

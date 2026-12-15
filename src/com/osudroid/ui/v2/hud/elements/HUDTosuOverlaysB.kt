package com.osudroid.ui.v2.hud.elements

import com.reco1l.andengine.Anchor
import com.reco1l.andengine.shape.UIBox
import ru.nsu.ccfit.zuev.osu.game.GameScene
import kotlin.random.Random

/*
 * Native HUD ports of the tosu counter overlays, part 2.
 */

/** tosu "PP Blossom by rosekki" (1920x1080). */
class HUDTosuPpBlossom : TosuOverlayElement(1920f, 1080f, {
    shadow(560f, 786f, 800f, 240f, 120f, spread = 16f)
    gradient(560f, 780f, 800f, 240f, 120f, 0xCC151520.toInt(), 0xB308080C.toInt())
    num(600f, 800f, 40f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_NUNITO, animate = false)
    num(600f, 850f, 22f, TOSU_T_SOFT, TosuStat.ARTIST, font = TOSU_FONT_NUNITO, animate = false)
    num(600f, 900f, 64f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_NUNITO)
    num(900f, 916f, 30f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_NUNITO)
    num(1150f, 916f, 30f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_NUNITO)
    num(600f, 976f, 20f, TOSU_T_SOFT, TosuStat.MODS, font = TOSU_FONT_NUNITO, animate = false)
}) {
    override val name = "tosu PP Blossom"
}

/** tosu "PP by Belikhun" (380x270). */
class HUDTosuPpBelikhun : TosuOverlayElement(380f, 270f, {
    shadow(0f, 4f, 380f, 90f, 12f, spread = 10f)
    gradient(0f, 0f, 380f, 90f, 12f, 0xE6282828.toInt(), 0xE6000000.toInt())
    text(12f, 8f, 16f, TOSU_T_SOFT, "performance", TOSU_FONT_COMFORTAA)
    num(12f, 32f, 32f, TOSU_T_WHITE, TosuStat.PP, suffix = "pp", decimals = 2, font = TOSU_FONT_COMFORTAA)
    box(0f, 96f, 185f, 80f, 12f, 0xE6000000.toInt())
    text(10f, 102f, 14f, TOSU_T_SOFT, "accuracy", TOSU_FONT_COMFORTAA)
    num(10f, 124f, 30f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_COMFORTAA)
    box(195f, 96f, 185f, 80f, 12f, 0xE6000000.toInt())
    text(205f, 102f, 14f, TOSU_T_SOFT, "combo", TOSU_FONT_COMFORTAA)
    num(205f, 124f, 30f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_COMFORTAA)
    box(0f, 182f, 380f, 80f, 12f, 0xE6000000.toInt())
    text(12f, 190f, 14f, TOSU_T_SOFT, "hits", TOSU_FONT_COMFORTAA)
    num(12f, 214f, 26f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_COMFORTAA)
    num(80f, 214f, 26f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_COMFORTAA)
    num(150f, 214f, 26f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_COMFORTAA)
    num(220f, 214f, 26f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_COMFORTAA)
}) {
    override val name = "tosu PP (Belikhun)"
}

/** tosu "PP counter by unknown" (500x85). */
class HUDTosuPpCounter : TosuOverlayElement(500f, 85f, {
    box(0f, 0f, 200f, 85f, 40f, 0xCC000000.toInt())
    num(18f, 16f, 40f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_MONO)
    box(210f, 20f, 290f, 46f, 23f, 0xCC000000.toInt())
    num(230f, 30f, 18f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_MONO)
    num(300f, 30f, 18f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_MONO)
    num(360f, 30f, 18f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_MONO)
    num(420f, 30f, 18f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_MONO)
}) {
    override val name = "tosu PP counter"
}

/** tosu "Rank and Accuracy by Belikhun" (380x152). */
class HUDTosuRankAndAccuracy : TosuOverlayElement(380f, 152f, {
    shadow(0f, 4f, 380f, 152f, 12f, spread = 10f)
    gradient(0f, 0f, 380f, 152f, 12f, 0xE6282828.toInt(), 0xE6000000.toInt())
    text(14f, 8f, 16f, TOSU_T_SOFT, "rank", TOSU_FONT_COMFORTAA)
    num(14f, 32f, 48f, TOSU_T_WHITE, TosuStat.RANK, font = TOSU_FONT_COMFORTAA, animate = false)
    text(220f, 8f, 16f, TOSU_T_SOFT, "accuracy", TOSU_FONT_COMFORTAA)
    num(220f, 44f, 34f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_COMFORTAA)
    num(14f, 108f, 20f, TOSU_T_SOFT, TosuStat.SCORE, font = TOSU_FONT_COMFORTAA)
}) {
    override val name = "tosu Rank and Accuracy"
}

/** tosu "SimpleOverlay by HosizoraN" (1920x1080). */
class HUDTosuSimpleOverlay : TosuOverlayElement(1920f, 1080f, {
    num(60f, 620f, 55f, TOSU_T_WHITE, TosuStat.SCORE, font = TOSU_FONT_NUNITO)
    num(60f, 690f, 35f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_NUNITO)
    num(60f, 740f, 20f, TOSU_T_SOFT, TosuStat.UR, prefix = "UR ", decimals = 2, font = TOSU_FONT_NUNITO)
    num(60f, 780f, 50f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_NUNITO)
    num(60f, 850f, 50f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_NUNITO)
    key(60f, 920f, 50f, 50f, 4f, "m1", 0xCCFFFFFF.toInt(), 0x66FFFFFF.toInt())
    key(120f, 920f, 50f, 50f, 4f, "m2", 0xCCFFFFFF.toInt(), 0x66FFFFFF.toInt())
    box(60f, 990f, 260f, 15f, 7f, 0x33FFFFFF.toInt())
    bar(60f, 990f, 260f, 15f, 7f, 0x00000000.toInt(), 0xFF69C74A.toInt())
}) {
    override val name = "tosu SimpleOverlay"
}

/** tosu "Simplistic by jassper0" (750x250). */
class HUDTosuSimplistic : TosuOverlayElement(750f, 250f, {
    box(10f, 10f, 100f, 100f, 10f, 0xE6000000.toInt())
    num(24f, 22f, 75f, TOSU_T_WHITE, TosuStat.RANK, font = TOSU_FONT_MPLUS, animate = false)
    box(130f, 10f, 200f, 100f, 10f, 0xE6000000.toInt())
    num(150f, 26f, 44f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_MPLUS)
    num(10f, 130f, 36f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_MPLUS)
    num(110f, 130f, 36f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_MPLUS)
    num(210f, 130f, 36f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_MPLUS)
    num(10f, 186f, 36f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_MPLUS)
    num(110f, 186f, 36f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_MPLUS)
    num(400f, 130f, 40f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_MPLUS)
    icon(400f, 187f, 18f, TOSU_T_SOFT, 0xF005)
    num(420f, 186f, 20f, TOSU_T_SOFT, TosuStat.STARS, decimals = 2, font = TOSU_FONT_MPLUS)
    bar(10f, 236f, 730f, 6f, 3f, 0x55000000.toInt(), 0xFF69C74A.toInt())
}) {
    override val name = "tosu Simplistic"
}

/** tosu "Souei-Overlay by -Souei" (1920x1080). */
class HUDTosuSoueiOverlay : TosuOverlayElement(1920f, 1080f, {
    box(60f, 780f, 170f, 50f, 10f, 0xCC000000.toInt())
    num(72f, 790f, 30f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_GOTHIC)
    box(60f, 840f, 240f, 50f, 10f, 0xCC000000.toInt())
    num(72f, 852f, 27f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_GOTHIC)
    num(132f, 852f, 27f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_GOTHIC)
    num(192f, 852f, 27f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_GOTHIC)
    num(252f, 852f, 27f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_GOTHIC)
    box(60f, 900f, 150f, 29f, 10f, 0xCC000000.toInt())
    num(72f, 902f, 22f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_GOTHIC)
}) {
    override val name = "tosu Souei Overlay"
}

/** tosu "Timing Feedback by Albert" (500x250). */
class HUDTosuTimingFeedback : TosuOverlayElement(500f, 250f, {
    num(160f, 80f, 60f, TOSU_T_WHITE, TosuStat.UR, prefix = "UR ", decimals = 2, font = TOSU_FONT_GOLDMAN)
    num(160f, 150f, 30f, TOSU_T_SOFT, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_GOLDMAN)
}) {
    override val name = "tosu Timing Feedback"
}

/** tosu "TrafficLight by cyperdark" (458x380). */
class HUDTosuTrafficLight : TosuOverlayElement(458f, 380f, {
    shadow(0f, 6f, 458f, 380f, 20f, spread = 14f)
    gradient(0f, 0f, 458f, 380f, 20f, 0xFFF2F2F2.toInt(), 0xD9E6E6E6.toInt())
    box(20f, 20f, 50f, 50f, 25f, 0xFF69C74A.toInt())
    num(30f, 30f, 32f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_ROBOTO)
    num(20f, 90f, 40f, 0xFF222222.toInt(), TosuStat.PP, font = TOSU_FONT_ROBOTO)
    num(20f, 140f, 24f, 0xFF444444.toInt(), TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_ROBOTO)
    num(20f, 180f, 24f, 0xFF444444.toInt(), TosuStat.COMBO, suffix = "x", font = TOSU_FONT_ROBOTO)
    box(20f, 240f, 30f, 30f, 15f, 0xFF69C74A.toInt())
    box(70f, 240f, 30f, 30f, 15f, 0xFFE0C341.toInt())
    box(120f, 240f, 30f, 30f, 15f, 0xFFE05341.toInt())
    num(20f, 290f, 20f, 0xFF444444.toInt(), TosuStat.H300, font = TOSU_FONT_ROBOTO)
    num(90f, 290f, 20f, 0xFF444444.toInt(), TosuStat.H100, font = TOSU_FONT_ROBOTO)
    num(160f, 290f, 20f, 0xFF444444.toInt(), TosuStat.MISS, font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu TrafficLight"
}

/** tosu "Triangles Lazer PP by uwuclxdy" (200x35). */
class HUDTosuTrianglesLazerPp : TosuOverlayElement(200f, 35f, {
    num(40f, 4f, 24f, 0xFFE0FFFF.toInt(), TosuStat.PP, font = TOSU_FONT_NUNITO)
    text(120f, 10f, 14f, TOSU_T_GREY, "pp", TOSU_FONT_NUNITO)
}) {
    override val name = "tosu Triangles Lazer PP"
}

/** tosu "Unstable Rate with Hit Errors by Belikhun" (380x226). */
class HUDTosuUnstableRateHitErrors : TosuOverlayElement(380f, 226f, {
    box(0f, 0f, 380f, 110f, 12f, 0xE6000000.toInt())
    text(14f, 8f, 16f, TOSU_T_SOFT, "unstable rate", TOSU_FONT_COMFORTAA)
    num(14f, 32f, 40f, TOSU_T_WHITE, TosuStat.UR, decimals = 2, font = TOSU_FONT_COMFORTAA)
    box(0f, 118f, 380f, 108f, 12f, 0xE6000000.toInt())
    text(14f, 124f, 14f, TOSU_T_SOFT, "hit errors", TOSU_FONT_COMFORTAA)
    box(14f, 168f, 352f, 2f, 1f, 0x66FFFFFF.toInt())
    box(188f, 146f, 4f, 46f, 2f, TOSU_T_WHITE)
    box(80f, 152f, 3f, 34f, 1f, 0xCCFFFFFF.toInt())
    box(140f, 152f, 3f, 34f, 1f, 0xCCFFFFFF.toInt())
    box(240f, 152f, 3f, 34f, 1f, 0xCCFFFFFF.toInt())
    box(300f, 152f, 3f, 34f, 1f, 0xCCFFFFFF.toInt())
}) {
    override val name = "tosu Unstable Rate with Hit Errors"
}

/** tosu "User Card by Belikhun" (420x108). */
class HUDTosuUserCard : TosuOverlayElement(420f, 108f, {
    shadow(0f, 4f, 420f, 108f, 12f, spread = 10f)
    gradient(0f, 0f, 420f, 108f, 12f, 0xE6282828.toInt(), 0xE6000000.toInt())
    avatar(10f, 10f, 45f)
    num(70f, 14f, 16f, TOSU_T_WHITE, TosuStat.PLAYER, font = TOSU_FONT_COMFORTAA, animate = false)
    num(70f, 42f, 12f, TOSU_T_SOFT, TosuStat.SCORE, font = TOSU_FONT_COMFORTAA)
    num(10f, 68f, 20f, TOSU_T_WHITE, TosuStat.RANK, font = TOSU_FONT_COMFORTAA, animate = false)
    num(70f, 72f, 14f, TOSU_T_SOFT, TosuStat.ACC, prefix = "accuracy ", suffix = "%", decimals = 2, font = TOSU_FONT_COMFORTAA)
}) {
    override val name = "tosu User Card"
}

/** tosu "VictimCrasherCompact by VictimCrasher" (600x150). */
class HUDTosuVictimCrasherCompact : TosuOverlayElement(600f, 150f, {
    shadow(0f, 4f, 600f, 132f, 13f, spread = 12f)
    image(0f, 0f, 600f, 132f, 13f)
    box(0f, 0f, 600f, 132f, 13f, 0xA6000000.toInt())
    num(18f, 10f, 24f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_RUBIK, animate = false)
    num(18f, 40f, 24f, TOSU_T_SOFT, TosuStat.DIFF, font = TOSU_FONT_RUBIK, animate = false)
    num(18f, 72f, 50f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_RUBIK)
    num(360f, 12f, 24f, TOSU_T_WHITE, TosuStat.H300, font = TOSU_FONT_RUBIK)
    num(440f, 12f, 24f, TOSU_T_WHITE, TosuStat.H100, font = TOSU_FONT_RUBIK)
    num(520f, 12f, 24f, TOSU_T_WHITE, TosuStat.MISS, font = TOSU_FONT_RUBIK)
    box(360f, 42f, 50f, 10f, 5f, 0xFF51A347.toInt())
    box(440f, 42f, 50f, 10f, 5f, 0xFF8B61FF.toInt())
    box(520f, 42f, 50f, 10f, 5f, 0xFFA35151.toInt())
    num(360f, 66f, 24f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_RUBIK)
    num(360f, 100f, 24f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_RUBIK)
}) {
    override val name = "tosu VictimCrasher Compact"
}

/** tosu "VictimCrasherOverlay by VictimCrasher" (1920x1080). */
class HUDTosuVictimCrasherOverlay : TosuOverlayElement(1920f, 1080f, {
    num(60f, 700f, 50f, TOSU_T_SOFT, TosuStat.PLAYER, font = TOSU_FONT_RUBIK, animate = false)
    num(60f, 760f, 80f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_RUBIK)
    num(60f, 860f, 30f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_RUBIK)
    num(400f, 760f, 80f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_RUBIK)
    num(60f, 910f, 30f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_RUBIK)
    num(160f, 910f, 30f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_RUBIK)
    num(260f, 910f, 30f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_RUBIK)
    num(360f, 910f, 30f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_RUBIK)
    icon(60f, 962f, 26f, TOSU_T_SOFT, 0xF005)
    num(84f, 960f, 30f, TOSU_T_SOFT, TosuStat.STARS, decimals = 2, font = TOSU_FONT_RUBIK)
}) {
    override val name = "tosu VictimCrasher Overlay"
}

/** tosu "WaveTournament by VictimCrasher" (1920x1080). */
class HUDTosuWaveTournament : TosuOverlayElement(1920f, 1080f, {
    box(200f, 60f, 500f, 50f, 25f, 0xFF007E93.toInt())
    num(240f, 66f, 30f, TOSU_T_WHITE, TosuStat.PLAYER, font = TOSU_FONT_RUBIK, animate = false)
    box(1220f, 60f, 500f, 50f, 25f, 0xFF8E0029.toInt())
    text(1260f, 66f, 30f, TOSU_T_WHITE, "RED", TOSU_FONT_RUBIK)
    num(200f, 140f, 80f, 0xFF007E93.toInt(), TosuStat.SCORE, font = TOSU_FONT_RUBIK)
    num(1220f, 140f, 80f, 0xFF8E0029.toInt(), TosuStat.COMBO, suffix = "x", font = TOSU_FONT_RUBIK)
    box(600f, 90f, 720f, 40f, 25f, 0xFFFFFFFF.toInt())
    num(620f, 96f, 26f, 0xFF007E93.toInt(), TosuStat.TITLE, font = TOSU_FONT_RUBIK, animate = false)
    num(200f, 240f, 30f, 0xFF007E93.toInt(), TosuStat.PP, font = TOSU_FONT_RUBIK)
    num(1220f, 240f, 30f, 0xFF8E0029.toInt(), TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_RUBIK)
}) {
    override val name = "tosu WaveTournament"
}

/** tosu "basic-unstable-rate by cyperdark" (300x50). */
class HUDTosuBasicUnstableRate : TosuOverlayElement(300f, 50f, {
    num(0f, 0f, 40f, TOSU_T_WHITE, TosuStat.UR, decimals = 2, font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu Basic Unstable Rate"
}

/** tosu "bpm_overlay by ned_flanders" (980x430). */
class HUDTosuBpmOverlay : TosuOverlayElement(980f, 430f, {
    shadow(0f, 4f, 980f, 430f, 8f, spread = 14f)
    gradient(0f, 0f, 980f, 430f, 8f, 0xE6202020.toInt(), 0xE6000000.toInt())
    text(20f, 16f, 18f, TOSU_T_WHITE, "BPM", TOSU_FONT_NUNITO)
    num(20f, 44f, 22f, TOSU_T_WHITE, TosuStat.BPM, decimals = 0, font = TOSU_FONT_NUNITO)
    text(20f, 80f, 14f, TOSU_T_SOFT, "map", TOSU_FONT_NUNITO)
    text(90f, 80f, 14f, TOSU_T_SOFT, "player", TOSU_FONT_NUNITO)
    box(20f, 110f, 940f, 2f, 1f, 0x33FFFFFF.toInt())
    num(20f, 380f, 20f, TOSU_T_WHITE, TosuStat.TIME, font = TOSU_FONT_NUNITO, animate = false)
    num(900f, 380f, 20f, TOSU_T_SOFT, TosuStat.PROGRESS, suffix = "%", decimals = 0, font = TOSU_FONT_NUNITO)
}) {
    override val name = "tosu BPM Overlay"
}

/** tosu "classic by Dartandr" (540x310). */
class HUDTosuClassic : TosuOverlayElement(540f, 310f, {
    image(0f, 0f, 500f, 210f)
    box(0f, 0f, 500f, 210f, 0f, 0xA6000000.toInt())
    gradient(140f, 210f, 375f, 45f, 14f, 0xFF232323.toInt(), 0xFF171717.toInt())
    num(14f, 8f, 30f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_MPLUS, animate = false)
    num(14f, 44f, 40f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_MPLUS)
    num(14f, 94f, 30f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_MPLUS)
    num(14f, 134f, 30f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_MPLUS)
    num(200f, 40f, 50f, TOSU_T_WHITE, TosuStat.RANK, font = TOSU_FONT_MPLUS, animate = false)
    num(14f, 176f, 22f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_MPLUS)
    num(90f, 176f, 22f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_MPLUS)
    num(166f, 176f, 22f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_MPLUS)
    num(242f, 176f, 22f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_MPLUS)
    icon(380f, 177f, 20f, TOSU_T_SOFT, 0xF005)
    num(400f, 176f, 22f, TOSU_T_SOFT, TosuStat.STARS, decimals = 2, font = TOSU_FONT_MPLUS)
    num(160f, 220f, 22f, TOSU_T_WHITE, TosuStat.MODS, font = TOSU_FONT_MPLUS, animate = false)
}) {
    override val name = "tosu classic"
}

/** tosu "customhiterrorbar by breadles5" (920x90). */
class HUDTosuCustomHitErrorBar : TosuOverlayElement(920f, 90f, {
    box(100f, 26f, 560f, 10f, 5f, 0xFF444444.toInt())
    box(376f, 10f, 4f, 50f, 2f, TOSU_T_WHITE)
    box(260f, 22f, 2f, 20f, 1f, 0xFF69C74A.toInt())
    box(320f, 22f, 2f, 20f, 1f, 0xFF69C74A.toInt())
    box(440f, 22f, 2f, 20f, 1f, 0xFF69C74A.toInt())
    box(500f, 22f, 2f, 20f, 1f, 0xFF69C74A.toInt())
    num(100f, 60f, 18f, TOSU_T_SOFT, TosuStat.UR, prefix = "UR ", decimals = 2, font = TOSU_FONT_ROBOTO)
    num(700f, 60f, 18f, TOSU_T_SOFT, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu Custom Hit Error Bar"
}

/** tosu "grind-timer by kiwec" (500x100). */
class HUDTosuGrindTimer : TosuOverlayElement(500f, 100f, {
    num(0f, 0f, 36f, TOSU_T_WHITE, TosuStat.TIME, font = TOSU_FONT_NUNITO, animate = false)
    num(0f, 50f, 18f, TOSU_T_SOFT, TosuStat.TITLE, font = TOSU_FONT_NUNITO, animate = false)
    box(0f, 80f, 500f, 6f, 3f, 0x33000000.toInt())
    bar(0f, 80f, 500f, 6f, 3f, 0x00000000.toInt(), 0xFFFFFFFF.toInt())
}) {
    override val name = "tosu grind-timer"
}

/** tosu "mitour by antoshika" (1920x1080). */
class HUDTosuMitour : TosuOverlayElement(1920f, 1080f, {
    shadow(60f, 64f, 640f, 142f, 16f, spread = 12f)
    gradient(60f, 60f, 640f, 142f, 16f, 0xE6282828.toInt(), 0xE6000000.toInt())
    box(76f, 76f, 80f, 80f, 12f, 0xFF333333.toInt())
    image(76f, 76f, 80f, 80f, 12f)
    num(170f, 76f, 18f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_NUNITO, animate = false)
    num(170f, 100f, 12f, TOSU_T_SOFT, TosuStat.ARTIST, font = TOSU_FONT_NUNITO, animate = false)
    num(170f, 118f, 12f, TOSU_T_SOFT, TosuStat.DIFF, font = TOSU_FONT_NUNITO, animate = false)
    text(170f, 142f, 9f, TOSU_T_SOFT, "SR", TOSU_FONT_NUNITO)
    num(170f, 154f, 12f, TOSU_T_WHITE, TosuStat.STARS, decimals = 2, font = TOSU_FONT_NUNITO)
    text(240f, 142f, 9f, TOSU_T_SOFT, "BPM", TOSU_FONT_NUNITO)
    num(240f, 154f, 12f, TOSU_T_WHITE, TosuStat.BPM, decimals = 2, font = TOSU_FONT_NUNITO)
    text(330f, 142f, 9f, TOSU_T_SOFT, "PP", TOSU_FONT_NUNITO)
    num(330f, 154f, 12f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_NUNITO)
    text(420f, 142f, 9f, TOSU_T_SOFT, "ACC", TOSU_FONT_NUNITO)
    num(420f, 154f, 12f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_NUNITO)
    box(60f, 202f, 640f, 38f, 0f, 0xFF3F51B5.toInt())
    num(76f, 210f, 18f, TOSU_T_WHITE, TosuStat.PLAYER, font = TOSU_FONT_NUNITO, animate = false)
}) {
    override val name = "tosu mitour"
}

/** tosu "osuLike Overlay by Dartandr" (800x400). */
class HUDTosuOsuLike : TosuOverlayElement(800f, 400f, {
    num(20f, 20f, 80f, TOSU_T_WHITE, TosuStat.SCORE, font = TOSU_FONT_MPLUS)
    num(20f, 120f, 50f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_MPLUS)
    num(20f, 190f, 80f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_MPLUS)
    num(20f, 300f, 40f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_MPLUS)
    num(300f, 300f, 40f, TOSU_T_WHITE, TosuStat.H100, font = TOSU_FONT_MPLUS)
    num(420f, 300f, 40f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_MPLUS)
}) {
    override val name = "tosu osuLike"
}

/** tosu "osuUserStats by HosizoraN" (1300x315). */
class HUDTosuOsuUserStats : TosuOverlayElement(1300f, 315f, {
    shadow(10f, 12f, 1280f, 300f, 20f, spread = 16f)
    gradient(10f, 8f, 1280f, 300f, 20f, 0xFF323232.toInt(), 0xFF272727.toInt())
    avatar(20f, 18f, 270f, 20f)
    num(310f, 30f, 90f, TOSU_T_WHITE, TosuStat.PLAYER, font = TOSU_FONT_NUNITO, animate = false)
    num(310f, 140f, 160f, TOSU_T_WHITE, TosuStat.RANK, font = TOSU_FONT_NUNITO, animate = false)
    num(700f, 150f, 50f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_NUNITO)
    num(700f, 220f, 50f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_NUNITO)
}) {
    override val name = "tosu osuUserStats"
}

/** tosu "paradox by mofuries" (1920x1080). */
class HUDTosuParadox : TosuOverlayElement(1920f, 1080f, {
    num(60f, 800f, 42f, 0xFFFF9D5C.toInt(), TosuStat.PLAYER, font = TOSU_FONT_DIE_GROTESK, animate = false)
    num(60f, 856f, 64f, 0xFFFF9D5C.toInt(), TosuStat.PP, font = TOSU_FONT_DIE_GROTESK)
    num(60f, 936f, 30f, 0xFFFF9D5C.toInt(), TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_DIE_GROTESK)
    num(400f, 936f, 30f, 0xFFFF9D5C.toInt(), TosuStat.COMBO, suffix = "x", font = TOSU_FONT_DIE_GROTESK)
}) {
    override val name = "tosu paradox"
}

/** tosu "reComfortaa by Dartandr" (1152x244). */
class HUDTosuReComfortaa : TosuOverlayElement(1152f, 244f, {
    gradient(0f, 0f, 1152f, 244f, 0f, 0xA6000000.toInt(), 0x66000000.toInt())
    num(30f, 30f, 80f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_COMFORTAA)
    num(30f, 130f, 40f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_COMFORTAA)
    num(420f, 30f, 50f, TOSU_T_WHITE, TosuStat.H300, font = TOSU_FONT_COMFORTAA)
    num(620f, 30f, 50f, TOSU_T_WHITE, TosuStat.H100, font = TOSU_FONT_COMFORTAA)
    num(820f, 30f, 50f, TOSU_T_WHITE, TosuStat.H50, font = TOSU_FONT_COMFORTAA)
    num(1020f, 30f, 50f, TOSU_T_WHITE, TosuStat.MISS, font = TOSU_FONT_COMFORTAA)
    box(420f, 90f, 150f, 10f, 5f, 0xFF69C74A.toInt())
    box(620f, 90f, 150f, 10f, 5f, 0xFF69C74A.toInt())
    box(820f, 90f, 150f, 10f, 5f, 0xFF7D7DFF.toInt())
    box(1020f, 90f, 100f, 10f, 5f, 0xFFE05341.toInt())
    num(420f, 130f, 30f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_COMFORTAA)
    icon(620f, 132f, 26f, TOSU_T_SOFT, 0xF005)
    num(642f, 130f, 30f, TOSU_T_SOFT, TosuStat.STARS, decimals = 2, font = TOSU_FONT_COMFORTAA)
}) {
    override val name = "tosu reComfortaa"
}

/** tosu "simple pp counter by Inlayo" (120x60). */
class HUDTosuSimplePpCounter : TosuOverlayElement(120f, 60f, {
    gradient(0f, 0f, 120f, 60f, 15f, 0xCC222222.toInt(), 0xAA000000.toInt())
    num(10f, 2f, 50f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_LETTERS)
}) {
    override val name = "tosu simple pp counter"
}

/** tosu "tosu-debug by cyperdark" (1920x1080). */
class HUDTosuDebug : TosuOverlayElement(1920f, 1080f, {
    gradient(0f, 0f, 1920f, 1080f, 0f, 0xE6151515.toInt(), 0xE6000000.toInt())
    num(30f, 30f, 36f, TOSU_T_WHITE, TosuStat.PLAYER, prefix = "player ", font = TOSU_FONT_ROBOTO, animate = false)
    num(30f, 80f, 32f, TOSU_T_WHITE, TosuStat.ACC, prefix = "acc ", suffix = "%", decimals = 2, font = TOSU_FONT_ROBOTO)
    num(30f, 124f, 32f, TOSU_T_WHITE, TosuStat.PP, prefix = "pp ", font = TOSU_FONT_ROBOTO)
    num(30f, 168f, 32f, TOSU_T_WHITE, TosuStat.COMBO, prefix = "combo ", suffix = "x", font = TOSU_FONT_ROBOTO)
    num(30f, 212f, 32f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_ROBOTO)
    num(130f, 212f, 32f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_ROBOTO)
    num(230f, 212f, 32f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_ROBOTO)
    num(330f, 212f, 32f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_ROBOTO)
    box(30f, 260f, 800f, 10f, 2f, 0xFF7D6B4F.toInt())
    bar(30f, 260f, 800f, 10f, 2f, 0x00000000.toInt(), 0xFFB88D67.toInt())
}) {
    override val name = "tosu debug"
}

/** tosu "twitch np bot by cyperdark". The chat bot itself lives in [TwitchNpBot]. */
class HUDTosuTwitchNpBot : TosuOverlayElement(600f, 80f, {
    gradient(0f, 0f, 600f, 80f, 10f, 0xE6282828.toInt(), 0xE6000000.toInt())
    num(16f, 12f, 22f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_ROBOTO, animate = false)
    num(16f, 44f, 16f, TOSU_T_SOFT, TosuStat.ARTIST, font = TOSU_FONT_ROBOTO, animate = false)
}) {
    override val name = "tosu twitch np bot"
}

/** tosu "veadotube-integration by Malt, Hai and Blem" (400x80). */
class HUDTosuVeadotube : TosuOverlayElement(400f, 80f, {
    gradient(0f, 0f, 400f, 80f, 10f, 0xE6282828.toInt(), 0xE6000000.toInt())
    num(16f, 12f, 20f, TOSU_T_WHITE, TosuStat.PLAYER, font = TOSU_FONT_ROBOTO, animate = false)
    num(16f, 44f, 16f, 0xFF558CC8.toInt(), TosuStat.COMBO, prefix = "combo ", suffix = "x", font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu veadotube"

    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        super.onGameplayUpdate(game, secondsElapsed)
        com.osudroid.plugin.VeadotubeClient.update(game)
    }
}

/** tosu "vertigo by zeronic" (256x640). */
class HUDTosuVertigo : TosuOverlayElement(256f, 640f, {
    box(20f, 20f, 216f, 220f, 12f, 0xFF292929.toInt())
    num(36f, 40f, 20f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_OVERPAAS)
    num(36f, 80f, 20f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_OVERPAAS)
    num(36f, 120f, 20f, 0xFF696969.toInt(), TosuStat.COMBO, suffix = "x", font = TOSU_FONT_OVERPAAS)
    num(36f, 160f, 20f, 0xFF696969.toInt(), TosuStat.H300, font = TOSU_FONT_OVERPAAS)
    num(36f, 200f, 20f, 0xFF696969.toInt(), TosuStat.MISS, font = TOSU_FONT_OVERPAAS)
    box(20f, 260f, 216f, 60f, 6f, 0xFF292929.toInt())
    num(36f, 272f, 20f, 0xFF696969.toInt(), TosuStat.UR, prefix = "UR ", decimals = 2, font = TOSU_FONT_OVERPAAS)
}) {
    override val name = "tosu vertigo"
}

/** tosu "OBSDecoratePack - SnowFlakes by Citrusis" (384x216). */
class HUDTosuObsSnowflakes : TosuOverlayElement(384f, 216f, {
    box(0f, 0f, 384f, 216f, 0f, 0x00000000.toInt())
}) {

    override val name = "tosu OBS SnowFlakes"

    private class Flake(val view: UIBox, val speed: Float, val drift: Float)

    private val flakes = ArrayList<Flake>()
    private val random = Random(7)

    init {
        repeat(24) {
            val size = 2f + random.nextFloat() * 4f
            val view = UIBox().apply {
                color = com.reco1l.framework.Color4(0xCCFFFFFF.toInt())
                width = size
                height = size
                cornerRadius = size / 2f
                anchor = Anchor.TopLeft
                origin = Anchor.TopLeft
                x = random.nextFloat() * 384f
                y = random.nextFloat() * 216f
            }
            attachChild(view)
            flakes += Flake(view, 20f + random.nextFloat() * 40f, 6f + random.nextFloat() * 10f)
        }
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        for (flake in flakes) {
            val view = flake.view
            view.y += flake.speed * deltaTimeSec
            view.x += flake.drift * deltaTimeSec

            if (view.y > 216f) {
                view.y = -view.height
                view.x = random.nextFloat() * 384f
            }
            if (view.x > 384f) {
                view.x = 0f
            }
        }
        super.onManagedUpdate(deltaTimeSec)
    }
}

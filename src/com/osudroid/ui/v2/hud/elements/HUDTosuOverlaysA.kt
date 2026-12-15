package com.osudroid.ui.v2.hud.elements

/*
 * Native HUD ports of the tosu counter overlays, part 1.
 *
 * Each class keeps the canvas size (metadata.txt "Resolution"), the panel
 * shapes, the colours, the fonts and the CountUp/fade animations of the
 * original counter folder in github.com/tosuapp/counters.
 * Layouts that depend on downloaded images or on a browser-only feature are
 * reproduced with the closest native drawing.
 */

/** tosu "ANON OVERLAY by ANON TOKYO" (1920x1080). */
class HUDTosuAnonOverlay : TosuOverlayElement(1920f, 1080f, {
    box(60f, 840f, 360f, 4f, 2f, 0xFFFFFFFF.toInt())
    num(60f, 700f, 96f, 0xFFFFFFFF.toInt(), TosuStat.PP, font = TOSU_FONT_DIE_GROTESK)
    text(64f, 806f, 28f, 0xFFE0E0E0.toInt(), "pp", TOSU_FONT_DIE_GROTESK)
    num(60f, 880f, 40f, 0xFFFFFFFF.toInt(), TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_DIE_GROTESK)
    num(60f, 940f, 40f, TOSU_T_GREY, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_DIE_GROTESK)
    num(70f, 1000f, 34f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_DIE_GROTESK)
    num(180f, 1000f, 34f, TOSU_T_BLUE, TosuStat.H100, font = TOSU_FONT_DIE_GROTESK)
    num(290f, 1000f, 34f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_DIE_GROTESK)
}) {
    override val name = "tosu ANON"
}

/** tosu "AccuracyPP by unknown" (170x75). */
class HUDTosuAccuracyPP : TosuOverlayElement(170f, 75f, {
    box(0f, 0f, 170f, 75f, 8f, TOSU_T_BLACK)
    num(10f, 10f, 25f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_MONO)
    num(160f, 4f, 34f, TOSU_T_WHITE, TosuStat.RANK, font = TOSU_FONT_MONTSERRAT, origin = com.reco1l.andengine.Anchor.TopRight, animate = false)
    num(10f, 46f, 15f, TOSU_T_SOFT, TosuStat.PP, prefix = "PP if map ends: ", font = TOSU_FONT_MONO)
}) {
    override val name = "tosu AccuracyPP"
}

/** tosu "ArtistTitleDifficulty by unknown" (800x90). */
class HUDTosuArtistTitleDifficulty : TosuOverlayElement(800f, 90f, {
    num(10f, 6f, 24f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_MONTSERRAT, animate = false)
    num(10f, 36f, 16f, TOSU_T_SOFT, TosuStat.ARTIST, font = TOSU_FONT_MONTSERRAT_REGULAR, animate = false)
    box(10f, 60f, 120f, 18f, 4f, TOSU_T_WHITE)
    num(14f, 62f, 10f, 0xFF000000.toInt(), TosuStat.DIFF, font = TOSU_FONT_MONTSERRAT)
    num(10f, 82f, 10f, TOSU_T_WHITE, TosuStat.MODS, font = TOSU_FONT_MONTSERRAT, animate = false)
}) {
    override val name = "tosu ArtistTitleDifficulty"
}

/** tosu "BTMC-Overlay by Happy_24" (710x160). */
class HUDTosuBtmcOverlay : TosuOverlayElement(710f, 160f, {
    shadow(10f, 16f, 570f, 92f, 15f, spread = 10f)
    gradient(10f, 20f, 570f, 92f, 15f, 0xCC3A3A3A.toInt(), 0xB3000000.toInt())
    num(30f, 30f, 19f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_BALOO, animate = false)
    num(30f, 54f, 14f, TOSU_T_SOFT, TosuStat.ARTIST, font = TOSU_FONT_BALOO, animate = false)
    num(30f, 74f, 14f, TOSU_T_SOFT, TosuStat.PLAYER, font = TOSU_FONT_BALOO, animate = false)
    icon(424f, 28f, 16f, 0xFFFFDD55.toInt(), 0xF005)
    num(446f, 28f, 17f, 0xFFFFDD55.toInt(), TosuStat.STARS, decimals = 2, font = TOSU_FONT_BALOO)
    num(30f, 96f, 22f, TOSU_T_WHITE, TosuStat.H300, font = TOSU_FONT_BALOO)
    num(110f, 96f, 22f, TOSU_T_WHITE, TosuStat.H100, font = TOSU_FONT_BALOO)
    num(190f, 96f, 22f, TOSU_T_WHITE, TosuStat.H50, font = TOSU_FONT_BALOO)
    num(270f, 96f, 22f, TOSU_T_WHITE, TosuStat.MISS, font = TOSU_FONT_BALOO)
    num(560f, 40f, 40f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_BALOO)
}) {
    override val name = "tosu BTMC-Overlay"
}

/** tosu "BeatOsu by unknown" (700x340). */
class HUDTosuBeatOsu : TosuOverlayElement(700f, 340f, {
    gradient(0f, 0f, 700f, 340f, 12f, 0xE6000000.toInt(), 0xCC000000.toInt())
    box(20f, 20f, 90f, 90f, 6f, 0x33FFFFFF.toInt())
    image(20f, 20f, 90f, 90f, 6f)
    num(130f, 22f, 24f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_MONTSERRAT, animate = false)
    num(130f, 56f, 16f, TOSU_T_SOFT, TosuStat.ARTIST, font = TOSU_FONT_MONTSERRAT_REGULAR, animate = false)
    box(130f, 82f, 120f, 16f, 4f, TOSU_T_WHITE)
    num(134f, 83f, 10f, 0xFF000000.toInt(), TosuStat.DIFF, font = TOSU_FONT_MONTSERRAT)
    num(420f, 24f, 22f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_MONO)
    num(420f, 56f, 22f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_MONO)
    num(420f, 90f, 30f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_MONO)
    num(20f, 150f, 30f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_MONO)
    num(120f, 150f, 30f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_MONO)
    num(220f, 150f, 30f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_MONO)
    num(320f, 150f, 30f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_MONO)
    icon(20f, 201f, 16f, TOSU_T_WHITE, 0xF005)
    num(38f, 200f, 18f, TOSU_T_WHITE, TosuStat.STARS, decimals = 2, font = TOSU_FONT_MONO)
    num(160f, 200f, 18f, TOSU_T_WHITE, TosuStat.BPM, suffix = " BPM", decimals = 2, font = TOSU_FONT_MONO)
    num(20f, 240f, 16f, TOSU_T_SOFT, TosuStat.MODS, font = TOSU_FONT_MONO, animate = false)
    num(20f, 270f, 16f, TOSU_T_SOFT, TosuStat.PLAYER, font = TOSU_FONT_MONO, animate = false)
}) {
    override val name = "tosu BeatOsu"
}

/** tosu "Combo by unknown" (350x40). */
class HUDTosuComboCounter : TosuOverlayElement(350f, 40f, {
    num(0f, 0f, 30f, TOSU_T_WHITE, TosuStat.COMBO, font = TOSU_FONT_MONO)
    num(80f, 10f, 20f, TOSU_T_SOFT, TosuStat.MAX_COMBO, prefix = "/", suffix = " Combo", font = TOSU_FONT_MONO)
}) {
    override val name = "tosu Combo"
}

/** tosu "DarkAndWhite by cyperdark" (840x161). */
class HUDTosuDarkAndWhite : TosuOverlayElement(840f, 161f, {
    box(0f, 20f, 840f, 121f, 10f, 0xD9000000.toInt())
    num(30f, 36f, 70f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_ROBOTO)
    text(30f, 112f, 22f, TOSU_T_GREY, "pp", TOSU_FONT_ROBOTO)
    num(420f, 40f, 26f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_ROBOTO)
    icon(420f, 78f, 22f, TOSU_T_WHITE, 0xF005)
    num(442f, 76f, 26f, TOSU_T_WHITE, TosuStat.STARS, decimals = 2, font = TOSU_FONT_ROBOTO)
    num(420f, 112f, 26f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_ROBOTO)
    num(700f, 40f, 26f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_ROBOTO)
    num(700f, 76f, 26f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_ROBOTO)
    num(700f, 112f, 26f, TOSU_T_GREY, TosuStat.SB, font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu DarkAndWhite"
}

/** tosu "EvosOverlay by Paraliyzed_evo" (2560x1440). */
class HUDTosuEvosOverlay : TosuOverlayElement(2560f, 1440f, {
    avatar(80f, 1120f, 122f)
    num(230f, 1110f, 44f, TOSU_T_WHITE, TosuStat.PLAYER, font = TOSU_FONT_NUNITO, animate = false)
    num(230f, 1170f, 48f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_NUNITO)
    num(230f, 1230f, 30f, TOSU_T_SOFT, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_NUNITO)
    num(80f, 1270f, 34f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_NUNITO)
    num(200f, 1270f, 34f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_NUNITO)
    num(320f, 1270f, 34f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_NUNITO)
    num(440f, 1270f, 34f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_NUNITO)
}) {
    override val name = "tosu EvosOverlay"
}

/** tosu "Fullcombo by hizak" (500x200). */
class HUDTosuFullcombo : TosuOverlayElement(500f, 200f, {
    num(0f, 0f, 60f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_NUNITO)
    text(0f, 70f, 22f, TOSU_T_SOFT, "if FC", TOSU_FONT_NUNITO)
    num(0f, 100f, 34f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_NUNITO)
    num(0f, 145f, 34f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_NUNITO)
    num(90f, 145f, 34f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_NUNITO)
}) {
    override val name = "tosu Fullcombo"
}

/** tosu "Hit Count by Albert" (240x400). */
class HUDTosuHitCount : TosuOverlayElement(240f, 400f, {
    text(10f, 10f, 27f, TOSU_T_WHITE, "300", TOSU_FONT_CHEWY)
    num(160f, 10f, 27f, TOSU_T_WHITE, TosuStat.H300, font = TOSU_FONT_CHEWY)
    text(10f, 70f, 27f, TOSU_T_WHITE, "100", TOSU_FONT_CHEWY)
    num(160f, 70f, 27f, TOSU_T_WHITE, TosuStat.H100, font = TOSU_FONT_CHEWY)
    text(10f, 130f, 27f, TOSU_T_WHITE, "50", TOSU_FONT_CHEWY)
    num(160f, 130f, 27f, TOSU_T_WHITE, TosuStat.H50, font = TOSU_FONT_CHEWY)
    text(10f, 190f, 27f, TOSU_T_WHITE, "Miss", TOSU_FONT_CHEWY)
    num(160f, 190f, 27f, TOSU_T_WHITE, TosuStat.MISS, font = TOSU_FONT_CHEWY)
    text(10f, 250f, 27f, TOSU_T_WHITE, "Combo", TOSU_FONT_CHEWY)
    num(160f, 250f, 27f, TOSU_T_WHITE, TosuStat.COMBO, font = TOSU_FONT_CHEWY)
}) {
    override val name = "tosu Hit Count"
}

/** tosu "HitCounts by unknown" (350x35). */
class HUDTosuHitCounts : TosuOverlayElement(350f, 35f, {
    num(0f, 0f, 30f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_MONO)
    num(80f, 0f, 30f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_MONO)
    num(160f, 0f, 30f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_MONO)
    num(230f, 0f, 30f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_MONO)
    num(300f, 0f, 30f, TOSU_T_GREY, TosuStat.SB, font = TOSU_FONT_MONO)
}) {
    override val name = "tosu HitCounts"
}

/** tosu "HitErrorMeter by KapiWilq" (720x100). */
class HUDTosuHitErrorMeter : TosuOverlayElement(720f, 100f, {
    num(300f, 0f, 24f, TOSU_T_WHITE, TosuStat.UR, prefix = "UR ", decimals = 2, font = TOSU_FONT_ROBOTO)
    box(40f, 44f, 640f, 8f, 4f, 0xFF444444.toInt())
    box(359f, 32f, 4f, 32f, 2f, TOSU_T_WHITE)
    box(120f, 40f, 2f, 16f, 1f, 0xFF69C74A.toInt())
    box(200f, 40f, 2f, 16f, 1f, 0xFF69C74A.toInt())
    box(280f, 40f, 2f, 16f, 1f, 0xFF69C74A.toInt())
    box(440f, 40f, 2f, 16f, 1f, 0xFF69C74A.toInt())
    box(520f, 40f, 2f, 16f, 1f, 0xFF69C74A.toInt())
    box(600f, 40f, 2f, 16f, 1f, 0xFF69C74A.toInt())
    num(40f, 62f, 16f, TOSU_T_SOFT, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu HitErrorMeter"
}

/** tosu "Judgement Visualizer by Albert" (1000x250). */
class HUDTosuJudgementVisualizer : TosuOverlayElement(1000f, 250f, {
    text(0f, 0f, 40f, TOSU_T_WHITE, "300", TOSU_FONT_CHEWY)
    num(90f, 0f, 40f, TOSU_T_WHITE, TosuStat.H300, font = TOSU_FONT_CHEWY)
    text(250f, 0f, 40f, TOSU_T_WHITE, "100", TOSU_FONT_CHEWY)
    num(340f, 0f, 40f, TOSU_T_WHITE, TosuStat.H100, font = TOSU_FONT_CHEWY)
    text(500f, 0f, 40f, TOSU_T_WHITE, "50", TOSU_FONT_CHEWY)
    num(590f, 0f, 40f, TOSU_T_WHITE, TosuStat.H50, font = TOSU_FONT_CHEWY)
    text(750f, 0f, 40f, TOSU_T_WHITE, "miss", TOSU_FONT_CHEWY)
    num(880f, 0f, 40f, TOSU_T_WHITE, TosuStat.MISS, font = TOSU_FONT_CHEWY)
    box(0f, 90f, 1000f, 3f, 1f, 0x66FFFFFF.toInt())
    box(500f, 60f, 4f, 60f, 2f, TOSU_T_WHITE)
    num(0f, 140f, 28f, TOSU_T_SOFT, TosuStat.UR, prefix = "UR ", decimals = 2, font = TOSU_FONT_CHEWY)
}) {
    override val name = "tosu Judgement Visualizer"
}

/** tosu "Kerli 1 by Dartandr" (794x124). */
class HUDTosuKerli1 : TosuOverlayElement(794f, 124f, {
    box(0f, 0f, 794f, 124f, 0f, TOSU_T_MAPBG)
    box(0f, 0f, 794f, 124f, 0f, 0xA6000000.toInt())
    num(18f, 8f, 30f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_MPLUS, animate = false)
    num(18f, 50f, 24f, TOSU_T_SOFT, TosuStat.PP, prefix = "PP ", font = TOSU_FONT_MPLUS)
    num(18f, 86f, 20f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_MPLUS)
    text(300f, 90f, 14f, TOSU_T_SOFT, "CS", TOSU_FONT_MPLUS)
    box(330f, 98f, 80f, 6f, 4f, 0xFF9C9236.toInt())
    text(430f, 90f, 14f, TOSU_T_SOFT, "AR", TOSU_FONT_MPLUS)
    box(460f, 98f, 80f, 6f, 4f, 0xFF4A9C36.toInt())
    num(600f, 20f, 30f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_MPLUS)
}) {
    override val name = "tosu Kerli 1"
}

/** tosu "Kerli 2 by Dartandr" (794x124). */
class HUDTosuKerli2 : TosuOverlayElement(794f, 124f, {
    box(0f, 30f, 136f, 42f, 15f, 0xFF232323.toInt())
    num(10f, 35f, 30f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_MPLUS)
    num(150f, 34f, 30f, TOSU_T_WHITE, TosuStat.H300, font = TOSU_FONT_MPLUS)
    num(150f, 74f, 30f, TOSU_T_WHITE, TosuStat.H100, font = TOSU_FONT_MPLUS)
    num(280f, 34f, 30f, TOSU_T_WHITE, TosuStat.H50, font = TOSU_FONT_MPLUS)
    num(280f, 74f, 30f, TOSU_T_WHITE, TosuStat.MISS, font = TOSU_FONT_MPLUS)
    box(150f, 66f, 80f, 10f, 10f, 0xFF158713.toInt())
    box(280f, 66f, 80f, 10f, 10f, 0xFF132C87.toInt())
    box(150f, 106f, 80f, 10f, 10f, 0xFF871313.toInt())
}) {
    override val name = "tosu Kerli 2"
}

/** tosu "Live Overlay by unknown" (700x250). */
class HUDTosuLiveOverlay : TosuOverlayElement(700f, 250f, {
    shadow(0f, 4f, 700f, 250f, 12f, spread = 12f)
    gradient(0f, 0f, 700f, 250f, 12f, 0xB3000000.toInt(), 0x66000000.toInt())
    num(14f, 10f, 20f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_COMFORTAA, animate = false)
    num(14f, 38f, 12f, TOSU_T_SOFT, TosuStat.ARTIST, font = TOSU_FONT_COMFORTAA, animate = false)
    num(14f, 56f, 12f, TOSU_T_SOFT, TosuStat.DIFF, font = TOSU_FONT_COMFORTAA, animate = false)
    box(14f, 82f, 60f, 26f, 15f, 0x66FFFFFF.toInt())
    num(20f, 85f, 14f, TOSU_T_WHITE, TosuStat.CS, prefix = "CS ", decimals = 1, font = TOSU_FONT_COMFORTAA)
    box(80f, 82f, 60f, 26f, 15f, 0x66FFFFFF.toInt())
    num(86f, 85f, 14f, TOSU_T_WHITE, TosuStat.AR, prefix = "AR ", decimals = 1, font = TOSU_FONT_COMFORTAA)
    box(146f, 82f, 60f, 26f, 15f, 0x66FFFFFF.toInt())
    num(152f, 85f, 14f, TOSU_T_WHITE, TosuStat.OD, prefix = "OD ", decimals = 1, font = TOSU_FONT_COMFORTAA)
    num(14f, 124f, 18f, TOSU_T_GREEN, TosuStat.H300, prefix = "300 ", font = TOSU_FONT_COMFORTAA)
    num(140f, 124f, 18f, TOSU_T_GREEN, TosuStat.H100, prefix = "100 ", font = TOSU_FONT_COMFORTAA)
    num(266f, 124f, 18f, TOSU_T_BLUE, TosuStat.H50, prefix = "50 ", font = TOSU_FONT_COMFORTAA)
    num(360f, 124f, 18f, TOSU_T_RED, TosuStat.MISS, prefix = "miss ", font = TOSU_FONT_COMFORTAA)
    num(510f, 20f, 40f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_COMFORTAA)
    num(510f, 70f, 20f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_COMFORTAA)
    num(510f, 100f, 20f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_COMFORTAA)
    icon(510f, 131f, 18f, TOSU_T_SOFT, 0xF005)
    num(530f, 130f, 20f, TOSU_T_SOFT, TosuStat.STARS, decimals = 2, font = TOSU_FONT_COMFORTAA)
}) {
    override val name = "tosu Live Overlay"
}

/** tosu "Luscent Remake by Dartandr" (1920x1080). */
class HUDTosuLuscentRemake : TosuOverlayElement(1920f, 1080f, {
    image(0f, 0f, 1920f, 1080f)
    box(0f, 0f, 1920f, 1080f, 0f, 0x8C000000.toInt())
    num(60f, 780f, 30f, 0xCCFFFFFF.toInt(), TosuStat.TITLE, font = TOSU_FONT_CABIN, animate = false)
    num(60f, 820f, 20f, 0xB3FFFFFF.toInt(), TosuStat.PLAYER, font = TOSU_FONT_CABIN, animate = false)
    num(60f, 850f, 25f, 0xCCC7C7C7.toInt(), TosuStat.PP, font = TOSU_FONT_CABIN)
    num(60f, 890f, 20f, 0xB3FFFFFF.toInt(), TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_CABIN)
    num(60f, 920f, 20f, 0xB3FFFFFF.toInt(), TosuStat.COMBO, suffix = "x", font = TOSU_FONT_CABIN)
}) {
    override val name = "tosu Luscent Remake"
}

/** tosu "Map Display by unknown" (1000x90). */
class HUDTosuMapDisplay : TosuOverlayElement(1000f, 90f, {
    box(0f, 0f, 1000f, 70f, 35f, 0xEEEEEEEE.toInt())
    num(20f, 8f, 20f, 0xFF444444.toInt(), TosuStat.TITLE, font = TOSU_FONT_COMFORTAA, animate = false)
    num(20f, 38f, 12f, 0xFF666666.toInt(), TosuStat.DIFF, font = TOSU_FONT_COMFORTAA, animate = false)
    icon(560f, 10f, 12f, 0xFF444444.toInt(), 0xF005)
    num(576f, 10f, 12f, 0xFF444444.toInt(), TosuStat.STARS, decimals = 2, font = TOSU_FONT_COMFORTAA)
    num(650f, 10f, 12f, 0xFF444444.toInt(), TosuStat.BPM, suffix = " BPM", decimals = 2, font = TOSU_FONT_COMFORTAA)
    num(560f, 40f, 12f, 0xFF444444.toInt(), TosuStat.CS, prefix = "CS ", decimals = 1, font = TOSU_FONT_COMFORTAA)
    num(650f, 40f, 12f, 0xFF444444.toInt(), TosuStat.AR, prefix = "AR ", decimals = 1, font = TOSU_FONT_COMFORTAA)
    num(740f, 40f, 12f, 0xFF444444.toInt(), TosuStat.OD, prefix = "OD ", decimals = 1, font = TOSU_FONT_COMFORTAA)
    num(830f, 40f, 12f, 0xFF444444.toInt(), TosuStat.PROGRESS, suffix = "%", decimals = 0, font = TOSU_FONT_COMFORTAA)
}) {
    override val name = "tosu Map Display"
}

/** tosu "Map Overlay by unknown" (1000x300). */
class HUDTosuMapOverlay : TosuOverlayElement(1000f, 300f, {
    box(0f, 0f, 1000f, 300f, 32f, 0xCC000000.toInt())
    num(30f, 24f, 35f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_MONTSERRAT, animate = false)
    num(30f, 72f, 25f, TOSU_T_SOFT, TosuStat.DIFF, font = TOSU_FONT_MONTSERRAT, animate = false)
    num(30f, 110f, 20f, TOSU_T_WHITE, TosuStat.PLAYER, font = TOSU_FONT_MONTSERRAT_REGULAR, animate = false)
    bar(30f, 150f, 940f, 15f, 8f, 0x44000000.toInt(), 0xFFFFFF00.toInt())
    box(30f, 190f, 150f, 36f, 13f, 0x40000000.toInt())
    icon(40f, 196f, 16f, TOSU_T_WHITE, 0xF005)
    num(60f, 196f, 16f, TOSU_T_WHITE, TosuStat.STARS, decimals = 2, font = TOSU_FONT_MONTSERRAT)
    box(190f, 190f, 150f, 36f, 13f, 0x40000000.toInt())
    num(200f, 196f, 16f, TOSU_T_WHITE, TosuStat.BPM, suffix = " BPM", decimals = 2, font = TOSU_FONT_MONTSERRAT)
    box(350f, 190f, 150f, 36f, 13f, 0x40000000.toInt())
    num(360f, 196f, 16f, TOSU_T_WHITE, TosuStat.CS, prefix = "CS ", decimals = 1, font = TOSU_FONT_MONTSERRAT)
    box(510f, 190f, 150f, 36f, 13f, 0x40000000.toInt())
    num(520f, 196f, 16f, TOSU_T_WHITE, TosuStat.AR, prefix = "AR ", decimals = 1, font = TOSU_FONT_MONTSERRAT)
    box(670f, 190f, 150f, 36f, 13f, 0x40000000.toInt())
    num(680f, 196f, 16f, TOSU_T_WHITE, TosuStat.OD, prefix = "OD ", decimals = 1, font = TOSU_FONT_MONTSERRAT)
    box(830f, 190f, 140f, 36f, 13f, 0x40000000.toInt())
    num(840f, 196f, 16f, TOSU_T_WHITE, TosuStat.HP, prefix = "HP ", decimals = 1, font = TOSU_FONT_MONTSERRAT)
}) {
    override val name = "tosu Map Overlay"
}

/** tosu "Mappool Display by Jason House" (400x106). */
class HUDTosuMappoolDisplay : TosuOverlayElement(400f, 106f, {
    box(0f, 0f, 400f, 106f, 6f, 0xCC000000.toInt())
    text(12f, 10f, 28f, TOSU_T_WHITE, "NM", TOSU_FONT_ROBOTO)
    num(120f, 10f, 32f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_ROBOTO, animate = false)
    num(12f, 54f, 16f, TOSU_T_SOFT, TosuStat.DIFF, font = TOSU_FONT_ROBOTO, animate = false)
    icon(12f, 78f, 16f, TOSU_T_WHITE, 0xF005)
    num(30f, 78f, 16f, TOSU_T_WHITE, TosuStat.STARS, decimals = 2, font = TOSU_FONT_ROBOTO)
    num(150f, 78f, 16f, TOSU_T_SOFT, TosuStat.BPM, suffix = " BPM", decimals = 0, font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu Mappool Display"
}

/** tosu "MaximalLime by cyperdark" (808x300). */
class HUDTosuMaximalLime : TosuOverlayElement(808f, 300f, {
    shadow(4f, 4f, 800f, 300f, 20f, spread = 14f)
    gradient(4f, 0f, 800f, 300f, 20f, 0xD91A1A1A.toInt(), 0xD9000000.toInt())
    num(24f, 20f, 80f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_ROBOTO)
    text(30f, 110f, 24f, TOSU_T_GREY, "pp", TOSU_FONT_ROBOTO)
    num(24f, 150f, 48f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_ROBOTO)
    num(24f, 210f, 40f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_ROBOTO)
    num(430f, 30f, 40f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_ROBOTO)
    num(430f, 90f, 40f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_ROBOTO)
    num(430f, 150f, 40f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_ROBOTO)
    num(430f, 210f, 40f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_ROBOTO)
    icon(650f, 32f, 28f, TOSU_T_WHITE, 0xF005)
    num(680f, 30f, 30f, TOSU_T_WHITE, TosuStat.STARS, decimals = 2, font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu MaximalLime"
}

/** tosu "MinimalLime by cyperdark" (640x120). */
class HUDTosuMinimalLime : TosuOverlayElement(640f, 120f, {
    gradient(0f, 20f, 140f, 80f, 40f, 0xE6262626.toInt(), 0xCC000000.toInt())
    gradient(150f, 20f, 200f, 80f, 40f, 0xE6262626.toInt(), 0xCC000000.toInt())
    gradient(360f, 20f, 280f, 80f, 40f, 0xE6262626.toInt(), 0xCC000000.toInt())
    num(24f, 40f, 40f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_ROBOTO)
    num(170f, 40f, 40f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_ROBOTO)
    num(380f, 40f, 36f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_ROBOTO)
    num(470f, 40f, 36f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_ROBOTO)
    num(560f, 40f, 36f, TOSU_T_GREY, TosuStat.SB, font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu MinimalLime"
}

/** tosu "Modern by iSweat" (880x165). */
class HUDTosuModern : TosuOverlayElement(880f, 165f, {
    shadow(5f, 12f, 870f, 150f, 12f, spread = 14f)
    gradient(5f, 8f, 870f, 150f, 12f, 0xE62A2A2A.toInt(), 0xE6000000.toInt())
    num(24f, 20f, 64f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_POPPINS)
    text(24f, 92f, 24f, 0xFF3F51B5.toInt(), "pp", TOSU_FONT_POPPINS)
    num(250f, 20f, 64f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_POPPINS)
    text(250f, 92f, 24f, 0xFF3F51B5.toInt(), "accuracy", TOSU_FONT_POPPINS)
    num(560f, 20f, 64f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_POPPINS)
    text(560f, 92f, 24f, 0xFF3F51B5.toInt(), "combo", TOSU_FONT_POPPINS)
    box(24f, 134f, 130f, 11f, 10f, 0xFF69C74A.toInt())
    box(164f, 134f, 130f, 11f, 10f, 0xFFE0C341.toInt())
    box(304f, 134f, 130f, 11f, 10f, 0xFFE05341.toInt())
    num(470f, 126f, 24f, TOSU_T_WHITE, TosuStat.H300, font = TOSU_FONT_POPPINS)
    num(560f, 126f, 24f, TOSU_T_WHITE, TosuStat.H100, font = TOSU_FONT_POPPINS)
    num(650f, 126f, 24f, TOSU_T_WHITE, TosuStat.H50, font = TOSU_FONT_POPPINS)
    num(740f, 126f, 24f, TOSU_T_WHITE, TosuStat.MISS, font = TOSU_FONT_POPPINS)
}) {
    override val name = "tosu Modern"
}

/** tosu "MonokaiPane by Xynogen" (512x150). */
class HUDTosuMonokaiPane : TosuOverlayElement(512f, 150f, {
    shadow(0f, 4f, 512f, 150f, 8f, spread = 10f)
    gradient(0f, 0f, 512f, 150f, 8f, 0xCC1E1E1E.toInt(), 0xCC000000.toInt())
    num(16f, 12f, 34f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_MONO)
    num(200f, 16f, 26f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_MONO)
    num(360f, 16f, 30f, TOSU_T_WHITE, TosuStat.RANK, font = TOSU_FONT_MONTSERRAT, animate = false)
    num(16f, 60f, 22f, TOSU_T_GREEN, TosuStat.H300, font = TOSU_FONT_MONO)
    num(90f, 60f, 22f, TOSU_T_GREEN, TosuStat.H100, font = TOSU_FONT_MONO)
    num(170f, 60f, 22f, TOSU_T_BLUE, TosuStat.H50, font = TOSU_FONT_MONO)
    num(250f, 60f, 22f, TOSU_T_RED, TosuStat.MISS, font = TOSU_FONT_MONO)
    box(16f, 106f, 480f, 4f, 2f, 0x33FFFFFF.toInt())
    bar(16f, 106f, 480f, 4f, 2f, 0x00000000.toInt(), 0xCCFFFFFF.toInt())
}) {
    override val name = "tosu MonokaiPane"
}

/** tosu "OBSDecoratePack - Background by Citrusis" (384x216). */
class HUDTosuObsBackground : TosuOverlayElement(384f, 216f, {
    image(0f, 0f, 384f, 216f)
    gradient(0f, 0f, 384f, 216f, 0f, 0xE6000000.toInt(), 0x66000000.toInt())
}) {
    override val name = "tosu OBS Background"
}

/** tosu "OffsetSuggester by Pinossaur" (350x230). */
class HUDTosuOffsetSuggester : TosuOverlayElement(350f, 230f, {
    box(0f, 0f, 350f, 230f, 10f, 0xD9000000.toInt())
    text(16f, 12f, 18f, TOSU_T_SOFT, "Average offset", TOSU_FONT_ROBOTO)
    num(16f, 40f, 48f, TOSU_T_WHITE, TosuStat.UR, suffix = " ms", decimals = 2, font = TOSU_FONT_ROBOTO)
    text(16f, 110f, 16f, TOSU_T_SOFT, "Suggested local offset", TOSU_FONT_ROBOTO)
    num(16f, 136f, 32f, 0xFF69C74A.toInt(), TosuStat.UR, prefix = "+", suffix = " ms", decimals = 0, font = TOSU_FONT_ROBOTO)
    num(16f, 190f, 16f, TOSU_T_SOFT, TosuStat.ACC, prefix = "Accuracy ", suffix = "%", decimals = 2, font = TOSU_FONT_ROBOTO)
}) {
    override val name = "tosu OffsetSuggester"
}

/** tosu "OldClassic by Dartandr" (500x190). */
class HUDTosuOldClassic : TosuOverlayElement(500f, 190f, {
    image(0f, 0f, 500f, 125f)
    box(0f, 0f, 500f, 125f, 0f, 0xA6000000.toInt())
    gradient(0f, 125f, 500f, 65f, 0f, 0xFF1E1E1E.toInt(), 0xFF141414.toInt())
    num(14f, 6f, 25f, TOSU_T_WHITE, TosuStat.TITLE, font = TOSU_FONT_JUNEGULL, animate = false)
    num(14f, 38f, 40f, TOSU_T_WHITE, TosuStat.PP, font = TOSU_FONT_JUNEGULL)
    num(14f, 86f, 20f, 0xFF7C7879.toInt(), TosuStat.MISS, prefix = "Mistakes ", font = TOSU_FONT_JUNEGULL)
    num(14f, 132f, 24f, TOSU_T_WHITE, TosuStat.ACC, suffix = "%", decimals = 2, font = TOSU_FONT_JUNEGULL)
    num(200f, 132f, 24f, TOSU_T_WHITE, TosuStat.COMBO, suffix = "x", font = TOSU_FONT_JUNEGULL)
    num(340f, 132f, 24f, TOSU_T_WHITE, TosuStat.RANK, font = TOSU_FONT_JUNEGULL, animate = false)
}) {
    override val name = "tosu OldClassic"
}

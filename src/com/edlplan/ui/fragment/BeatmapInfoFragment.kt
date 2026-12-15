package com.edlplan.ui.fragment

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.edlplan.framework.easing.Easing
import com.edlplan.ui.ChartView
import com.edlplan.ui.EasingHelper
import com.edlplan.ui.StrainCalculator
import com.osudroid.data.BeatmapInfo
import com.osudroid.data.BeatmapSetInfo
import com.osudroid.utils.async
import com.osudroid.utils.mainThread
import com.reco1l.framework.blurBitmap
import ru.nsu.ccfit.zuev.osu.Config
import ru.nsu.ccfit.zuev.osu.GlobalManager
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import ru.nsu.ccfit.zuev.osu.online.OnlineManager
import ru.nsu.ccfit.zuev.osuplusplus.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Native beatmap page. Everything that exists on the device is read from the
 * local [BeatmapInfo] / [BeatmapSetInfo]; only the score ladder and the play
 * counter come from the server (`GET /api/beatmap/{md5}`).
 */
class BeatmapInfoFragment : BaseFragment() {

    private val textColor = 0xFFFFFFFF.toInt()
    private val mutedColor = 0xFFB2B2CC.toInt()
    private val accentColor = 0xFFF37373.toInt()
    private val tileColor = 0xFF1E1E2E.toInt()

    private var beatmap: BeatmapInfo? = null
    private var set: BeatmapSetInfo? = null
    private var plays: Long = -1

    private var scores: JSONArray? = null
    private var modFilter: String? = null
    private var strainMd5 = ""
    private var coverPath = ""

    override val layoutID: Int
        get() = R.layout.beatmap_info_fragment

    fun show(beatmap: BeatmapInfo, set: BeatmapSetInfo?) {
        this.beatmap = beatmap
        this.set = set
        this.plays = -1
        show()
    }

    override fun onLoadView() {
        findViewById<View>(R.id.close)?.setOnClickListener { callDismissOnBackPress() }
        findViewById<View>(R.id.playMapButton)?.setOnClickListener { playBeatmap() }
        buildModFilters()
        renderLocalData()
        loadScores()
        playOnLoadAnim()
    }

    /** Dismisses the page and starts the map through the regular song menu path. */
    private fun playBeatmap() {
        val map = beatmap ?: return
        val songMenu = try {
            GlobalManager.getInstance().songMenu
        } catch (e: Exception) {
            null
        } ?: return

        dismiss()
        try {
            // The first call selects the difficulty when it is not selected yet,
            // the second one starts gameplay for the selected map.
            songMenu.selectBeatmap(map, false)
            songMenu.selectBeatmap(map, false)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // region Local data

    private fun renderLocalData() {
        val map = beatmap ?: return

        findViewById<TextView>(R.id.headerTitle)?.text = map.titleText
        findViewById<TextView>(R.id.artistText)?.text = map.artistText.ifBlank { "Unknown artist" }
        findViewById<TextView>(R.id.titleText)?.text = displayTitle(map.titleText, map.version)

        val star = map.getStarRating().toDouble()
        val status = when (map.status) {
            1 -> "Ranked"
            null -> null
            else -> "Unranked"
        }
        val meta = buildList {
            if (status != null) add(status)
            if (star > 0) add(String.format(Locale.US, "%.2f★", star))
            if (map.creator.isNotBlank()) add("mapped by ${map.creator}")
            if (plays >= 0) add("${formatNumber(plays)} plays")
        }.joinToString(" · ")
        findViewById<TextView>(R.id.metaText)?.text = meta

        renderStats(map)
        renderDifficulties()
        updateStrain()
        loadCover(map)
    }

    /**
     * The background is a file inside the local beatmap folder, so it is read
     * straight from disk; nothing is downloaded or parsed per request.
     */
    private fun loadCover(map: BeatmapInfo) {
        val path = map.backgroundPath
        if (path == coverPath) return
        coverPath = path

        val view = findViewById<ImageView>(R.id.cover)
        view?.setImageDrawable(null)

        async {
            val bitmap = try {
                val file = File(path)
                if (file.exists()) decodeSampled(path) else null
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }

            mainThread {
                if (!isAdded || root == null) return@mainThread
                if (path != coverPath) return@mainThread
                if (bitmap != null) {
                    view?.setImageBitmap(bitmap)
                }
            }
        }
    }

    /** Decodes a scaled-down copy; the tile is a few hundred pixels wide. */
    private fun decodeSampled(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val target = dp(720)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= target && bounds.outHeight / (sample * 2) >= dp(300)) {
            sample *= 2
        }

        val blur = Config.isBackgroundBlurEnabled()
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inMutable = blur
        }
        val bitmap = BitmapFactory.decodeFile(path, options) ?: return null
        return if (blur) bitmap.blurBitmap() else bitmap
    }

    private fun displayTitle(title: String, version: String): String =
        if (version.isBlank()) title else "$title [$version]"

    private fun renderStats(map: BeatmapInfo) {
        val grid = findViewById<LinearLayout>(R.id.statsGrid) ?: return
        grid.removeAllViews()

        val bpm = if (map.mostCommonBPM > 0) map.mostCommonBPM.toDouble() else map.bpmMax.toDouble()
        val entries = listOf(
            "BPM" to (if (bpm > 0) String.format(Locale.US, "%.0f", bpm) else "—"),
            "Length" to formatDuration((map.length / 1000).toInt()),
            "Max combo" to (if (map.maxCombo > 0) formatNumber(map.maxCombo.toLong()) else "—"),
            "Plays" to (if (plays >= 0) formatNumber(plays) else "—"),
            "Circle size" to String.format(Locale.US, "%.1f", map.circleSize.toDouble()),
            "Approach rate" to String.format(Locale.US, "%.1f", map.approachRate.toDouble()),
            "Overall difficulty" to String.format(Locale.US, "%.1f", map.overallDifficulty.toDouble()),
            "HP drain" to String.format(Locale.US, "%.1f", map.hpDrainRate.toDouble()),
        )

        var row: LinearLayout? = null
        entries.forEachIndexed { index, entry ->
            if (index % 4 == 0) {
                row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    )
                }
                grid.addView(row)
            }
            row?.addView(statTile(entry.first, entry.second))
        }
    }

    private fun statTile(label: String, value: String): LinearLayout {
        val tile = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(tileColor)
            setPadding(0, dp(8), 0, dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
        }

        tile.addView(TextView(context).apply {
            text = value
            setTextColor(textColor)
            textSize = 15f
            gravity = Gravity.CENTER
        })

        tile.addView(TextView(context).apply {
            text = label
            setTextColor(mutedColor)
            textSize = 10f
            gravity = Gravity.CENTER
        })

        return tile
    }

    /** Difficulties are part of the local beatmapset, so no request is needed. */
    private fun renderDifficulties() {
        val list = findViewById<LinearLayout>(R.id.diffList) ?: return
        list.removeAllViews()

        val current = beatmap
        val localDiffs = set?.beatmaps
            ?.sortedWith(compareBy({ it.getStarRating() }, { it.version }))
            ?: emptyList()

        if (localDiffs.isEmpty()) {
            list.addView(hintRow("No other difficulties in this beatmapset."))
            return
        }

        localDiffs.forEach { diff ->
            val diffStar = diff.getStarRating().toDouble()
            val isCurrent = current != null && diff.md5.equals(current.md5, ignoreCase = true)

            val row = TextView(context).apply {
                text = buildString {
                    append(diff.version)
                    append("   ")
                    append(if (diffStar > 0) String.format(Locale.US, "%.2f★", diffStar) else "—")
                    append(" · ")
                    append(formatDuration((diff.length / 1000).toInt()))
                }
                setTextColor(if (isCurrent) accentColor else textColor)
                textSize = 13f
                setPadding(dp(4), dp(10), dp(4), dp(10))
                isClickable = !isCurrent
                if (!isCurrent) {
                    setOnClickListener { selectDifficulty(diff) }
                }
            }
            list.addView(row)
        }
    }

    private fun selectDifficulty(diff: BeatmapInfo) {
        val current = beatmap ?: return
        if (diff.md5.equals(current.md5, ignoreCase = true)) return

        beatmap = diff
        plays = -1
        findViewById<ScrollView>(R.id.scroll)?.scrollTo(0, 0)
        renderLocalData()
        loadScores()
    }

    // endregion

    // region Server data (scores and play count)

    private fun loadScores() {
        val map = beatmap ?: return
        val requestedMd5 = map.md5

        findViewById<TextView>(R.id.statusText)?.apply {
            text = "Loading scores…"
            visibility = View.VISIBLE
        }
        scores = null
        findViewById<LinearLayout>(R.id.scoreList)?.removeAllViews()
        findViewById<TextView>(R.id.scoreSummary)?.text = ""
        findViewById<ChartView>(R.id.ppChart)?.setBars(FloatArray(0))

        val url = OnlineManager.endpoint + "beatmap/" + requestedMd5
        async {
            var payload: JSONObject? = null
            try {
                val request = Request.Builder().url(url).build()
                OnlineManager.client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string()
                        if (!body.isNullOrBlank()) {
                            payload = JSONObject(body)
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            val result = payload
            mainThread {
                if (!isAdded || root == null) return@mainThread
                // The user may have switched difficulty while the request ran.
                if (!requestedMd5.equals(beatmap?.md5, ignoreCase = true)) return@mainThread
                bindScores(result)
            }
        }
    }

    private fun bindScores(payload: JSONObject?) {
        val status = findViewById<TextView>(R.id.statusText)

        if (payload == null) {
            status?.text = "Could not load scores. Check your connection."
            status?.visibility = View.VISIBLE
            return
        }

        val serverPlays = payload.optJSONObject("map")?.optLong("plays", -1) ?: -1
        if (serverPlays >= 0) {
            plays = serverPlays
            renderLocalData()
        }

        scores = payload.optJSONArray("scores") ?: JSONArray()
        renderScores()
        status?.visibility = View.GONE
    }

    private fun renderScores() {
        val list = findViewById<LinearLayout>(R.id.scoreList) ?: return
        list.removeAllViews()

        val all = scores ?: return
        val visible = (0 until all.length())
            .mapNotNull { all.optJSONObject(it) }
            .filter { matchesFilter(modAcronyms(it.optString("mods", ""))) }

        if (visible.isEmpty()) {
            list.addView(
                hintRow(
                    if (all.length() == 0) "No scores on this map yet." else "No scores with this mod filter.",
                ),
            )
        } else {
            visible.forEachIndexed { index, score ->
                list.addView(scoreRow(index + 1, score))
            }
        }

        renderScoreSummary(all, visible)
        renderPpChart(visible)
    }

    private fun renderScoreSummary(all: JSONArray, visible: List<JSONObject>) {
        val summary = findViewById<TextView>(R.id.scoreSummary) ?: return

        val bestPp = visible.maxOfOrNull { ppOf(it) } ?: 0.0
        val text = buildString {
            append(if (modFilter == null) "${all.length()} scores" else "${visible.size} of ${all.length()} scores")
            if (bestPp > 0) {
                append(" · best ")
                append(String.format(Locale.US, "%,.0fpp", bestPp))
            }

            val userId = try {
                OnlineManager.getInstance().userId
            } catch (e: Exception) {
                0L
            }
            val ownIndex = if (userId > 0) {
                visible.indexOfFirst { it.optLong("player_id", 0) == userId }
            } else {
                -1
            }
            if (ownIndex >= 0) {
                append(" · your best #")
                append(ownIndex + 1)
            }
        }
        summary.text = text
    }

    private fun renderPpChart(visible: List<JSONObject>) {
        val chart = findViewById<ChartView>(R.id.ppChart) ?: return
        val values = visible.take(24).map { ppOf(it).toFloat() }.toFloatArray()
        chart.setBars(values)
    }

    private fun ppOf(score: JSONObject): Double = maxOf(
        score.optDouble("dpp", 0.0),
        score.optDouble("rx_pp", 0.0),
        score.optDouble("appp", 0.0),
        score.optDouble("pp", 0.0),
    )

    // endregion

    // region Strain graph

    /** Reads the local `.osu` file; no server data is needed for the graph. */
    private fun updateStrain() {
        val map = beatmap ?: return
        if (map.md5 == strainMd5) return
        strainMd5 = map.md5

        val info = findViewById<TextView>(R.id.strainInfo)
        findViewById<ChartView>(R.id.strainChart)?.setSeries(FloatArray(0))
        info?.text = "Calculating…"

        val file = File(map.path)
        async {
            val series = try {
                if (file.exists()) StrainCalculator.compute(file.readText()) else null
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }

            mainThread {
                if (!isAdded || root == null) return@mainThread
                if (map.md5 != strainMd5) return@mainThread
                if (series == null) {
                    info?.text = "No strain data for this map."
                    return@mainThread
                }
                info?.text = "${series.objects} objects · ${formatDuration((series.durationMs / 1000).toInt())} · " +
                    "approximate flow, not the official strain"
                findViewById<ChartView>(R.id.strainChart)?.setSeries(series.points)
            }
        }
    }

    // endregion

    // region Mod filters

    private val modFilters: List<Pair<String, String?>> = listOf(
        "All" to null,
        "NM" to "NM",
        "HD" to "HD",
        "HR" to "HR",
        "DT" to "DT",
        "RX" to "RX",
        "AP" to "AP",
    )

    private fun buildModFilters() {
        val row = findViewById<LinearLayout>(R.id.filterRow) ?: return
        row.removeAllViews()

        modFilters.forEach { (label, value) ->
            val chip = TextView(context).apply {
                text = label
                textSize = 12f
                setPadding(dp(10), dp(6), dp(10), dp(6))
                setOnClickListener {
                    modFilter = value
                    updateFilterStyles()
                    renderScores()
                }
            }
            chip.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { marginEnd = dp(4) }
            row.addView(chip)
        }
        updateFilterStyles()
    }

    private fun updateFilterStyles() {
        val row = findViewById<LinearLayout>(R.id.filterRow) ?: return
        for (index in 0 until row.childCount) {
            val chip = row.getChildAt(index) as? TextView ?: continue
            val selected = modFilters.getOrNull(index)?.second == modFilter
            chip.setTextColor(if (selected) textColor else mutedColor)
            chip.setBackgroundColor(if (selected) tileColor else 0x00000000)
        }
    }

    private fun matchesFilter(acronyms: List<String>): Boolean = when (val filter = modFilter) {
        null -> true
        "NM" -> acronyms.isEmpty()
        "DT" -> acronyms.any { it == "DT" || it == "NC" }
        else -> acronyms.any { it == filter }
    }

    private fun scoreRow(rank: Int, score: JSONObject): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(8), dp(2), dp(8))
        }

        row.addView(TextView(context).apply {
            text = "#$rank"
            setTextColor(if (rank <= 3) accentColor else mutedColor)
            textSize = 13f
            gravity = Gravity.CENTER
            width = dp(34)
        })

        val player = score.optString("username", "Unknown")
        val acc = String.format(Locale.US, "%.2f%%", score.optDouble("acc", 0.0))
        val mods = modsText(score.optString("mods", ""))
        val isSelf = try {
            OnlineManager.getInstance().userId > 0 && score.optLong("player_id", 0) == OnlineManager.getInstance().userId
        } catch (e: Exception) {
            false
        }
        val date = formatDate(score.optLong("date", 0))

        row.addView(TextView(context).apply {
            text = buildString {
                append(player)
                append("\n")
                append(mods)
                append(" · ")
                append(acc)
                if (date.isNotBlank()) {
                    append(" · ")
                    append(date)
                }
            }
            setTextColor(if (isSelf) accentColor else textColor)
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })

        val pp = ppOf(score)

        row.addView(TextView(context).apply {
            text = if (pp > 0) String.format(Locale.US, "%,.0fpp", pp) else formatNumber(score.optLong("score", 0))
            setTextColor(textColor)
            textSize = 13f
            gravity = Gravity.END
        })

        return row
    }

    // endregion

    // region Helpers

    private fun hintRow(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(mutedColor)
        textSize = 13f
        setPadding(dp(4), dp(8), dp(4), dp(8))
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun formatNumber(value: Long): String = String.format(Locale.US, "%,d", value)

    private fun formatDuration(seconds: Int): String {
        val total = seconds.coerceAtLeast(0)
        return String.format(Locale.US, "%d:%02d", total / 60, total % 60)
    }

    private fun formatDate(value: Long): String {
        if (value <= 0) return ""
        val millis = if (value < 100_000_000_000L) value * 1000 else value
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    private fun modsText(mods: String): String {
        val acronyms = modAcronyms(mods)
        return if (acronyms.isEmpty()) "NM" else acronyms.joinToString(" ")
    }

    private fun modAcronyms(mods: String): List<String> {
        if (mods.isBlank()) return emptyList()
        return try {
            val array = JSONArray(mods)
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.optString("acronym")?.takeIf { it.isNotBlank() }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun playOnLoadAnim() {
        val body = findViewById<View>(R.id.fullLayout) ?: return
        body.translationY = dp(60).toFloat()
        body.alpha = 0f
        body.animate().cancel()
        body.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(160)
            .setInterpolator(EasingHelper.asInterpolator(Easing.InOutQuad))
            .start()
        playBackgroundHideInAnim(160)
    }

    // endregion
}

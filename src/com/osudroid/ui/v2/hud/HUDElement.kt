package com.osudroid.ui.v2.hud

import android.graphics.PointF
import com.osudroid.ui.v2.hud.elements.*
import com.reco1l.andengine.*
import com.reco1l.andengine.container.UIContainer
import com.reco1l.andengine.shape.*
import com.reco1l.framework.Color4
import com.reco1l.framework.math.Vec2
import com.osudroid.ui.v2.hud.editor.HUDElementOverlay
import com.reco1l.andengine.component.*
import com.osudroid.beatmaps.constants.HitObjectType
import com.osudroid.beatmaps.hitobjects.HitObject
import org.anddev.andengine.input.touch.TouchEvent
import org.json.JSONObject
import kotlin.math.abs
import kotlin.reflect.KClass
import ru.nsu.ccfit.zuev.osu.Config
import ru.nsu.ccfit.zuev.osu.game.GameScene
import ru.nsu.ccfit.zuev.osu.scoring.StatisticV2


/**
 * List all the elements that can be added to the HUD.
 */
@Suppress("EnumEntryName")
enum class HUDElements(val type: KClass<out HUDElement>) {

    accuracy_counter(HUDAccuracyCounter::class),
    combo_counter(HUDComboCounter::class),
    health_bar(HUDHealthBar::class),
    pie_song_progress(HUDPieSongProgress::class),
    pp_counter(HUDPPCounter::class),
    pp_hit_counter(HUDPPHitCounter::class),
    tosu_ingame1(HUDTosuInGame1::class),
    tosu_ingame2(HUDTosuInGame2::class),
    tosu_ingame3(HUDTosuInGame3::class),
    score_counter(HUDScoreCounter::class),
    ur_counter(HUDUnstableRateCounter::class),
    avg_offset_counter(HUDAverageOffsetCounter::class),
    hit_error_meter(HUDBarHitErrorMeter::class),
    color_hit_error_meter(HUDColorHitErrorMeter::class),
    aim_error_meter(HUDAimErrorMeter::class),
    linear_song_progress(HUDLinearSongProgress::class),
    great_counter(HUDGreatCounter::class),
    ok_counter(HUDOkCounter::class),
    meh_counter(HUDMehCounter::class),
    miss_counter(HUDMissCounter::class),
    slider_break_counter(HUDSliderBreakCounter::class),
    bpm_counter(HUDBPMCounter::class),
    notes_per_second_counter(HUDNotesPerSecondCounter::class),
    taps_per_second_counter(HUDTapsPerSecondCounter::class),
    back_button(HUDBackButton::class),
    grade_display(HUDGradeDisplay::class),
    mods(HUDModsDisplay::class),
    leaderboard(HUDLeaderboard::class),
    cursor_speed(HUDCursorSpeed::class),
    key_counter(HUDKeyCounter::class),
    strain_graph(HUDStrainGraph::class),

    // Native ports of the tosu counter overlays, in the same order as the
    // tosuapp/counters repository. They stay at the bottom of the editor list.
    tosu_anon_overlay(HUDTosuAnonOverlay::class),
    tosu_accuracy_pp(HUDTosuAccuracyPP::class),
    tosu_artist_title_difficulty(HUDTosuArtistTitleDifficulty::class),
    tosu_btmc_key_overlay(HUDTosuBtmcKeyOverlay::class),
    tosu_btmc_overlay(HUDTosuBtmcOverlay::class),
    tosu_beat_osu(HUDTosuBeatOsu::class),
    tosu_combo_counter(HUDTosuComboCounter::class),
    tosu_dark_and_white(HUDTosuDarkAndWhite::class),
    tosu_evos_overlay(HUDTosuEvosOverlay::class),
    tosu_fullcombo(HUDTosuFullcombo::class),
    tosu_hit_count(HUDTosuHitCount::class),
    tosu_hit_counts(HUDTosuHitCounts::class),
    tosu_hit_error_meter(HUDTosuHitErrorMeter::class),
    tosu_judgement_visualizer(HUDTosuJudgementVisualizer::class),
    tosu_kerli_1(HUDTosuKerli1::class),
    tosu_kerli_2(HUDTosuKerli2::class),
    tosu_key_overlay_hosizoran(HUDTosuKeyOverlayHosizoran::class),
    tosu_key_overlay(HUDTosuKeyOverlay::class),
    tosu_live_overlay(HUDTosuLiveOverlay::class),
    tosu_luscent_remake(HUDTosuLuscentRemake::class),
    tosu_map_display(HUDTosuMapDisplay::class),
    tosu_map_overlay(HUDTosuMapOverlay::class),
    tosu_mappool_display(HUDTosuMappoolDisplay::class),
    tosu_maximal_lime(HUDTosuMaximalLime::class),
    tosu_minimal_lime(HUDTosuMinimalLime::class),
    tosu_modern(HUDTosuModern::class),
    tosu_monokai_pane(HUDTosuMonokaiPane::class),
    tosu_obs_background(HUDTosuObsBackground::class),
    tosu_obs_snowflakes(HUDTosuObsSnowflakes::class),
    tosu_offset_suggester(HUDTosuOffsetSuggester::class),
    tosu_old_classic(HUDTosuOldClassic::class),
    tosu_pp_blossom(HUDTosuPpBlossom::class),
    tosu_pp_belikhun(HUDTosuPpBelikhun::class),
    tosu_pp_counter(HUDTosuPpCounter::class),
    tosu_rank_and_accuracy(HUDTosuRankAndAccuracy::class),
    tosu_simple_overlay(HUDTosuSimpleOverlay::class),
    tosu_simplistic(HUDTosuSimplistic::class),
    tosu_souei_overlay(HUDTosuSoueiOverlay::class),
    tosu_timing_feedback(HUDTosuTimingFeedback::class),
    tosu_traffic_light(HUDTosuTrafficLight::class),
    tosu_triangles_lazer_pp(HUDTosuTrianglesLazerPp::class),
    tosu_unstable_rate_hit_errors(HUDTosuUnstableRateHitErrors::class),
    tosu_user_card(HUDTosuUserCard::class),
    tosu_victim_crasher_compact(HUDTosuVictimCrasherCompact::class),
    tosu_victim_crasher_overlay(HUDTosuVictimCrasherOverlay::class),
    tosu_wave_tournament(HUDTosuWaveTournament::class),
    tosu_basic_unstable_rate(HUDTosuBasicUnstableRate::class),
    tosu_bpm_overlay(HUDTosuBpmOverlay::class),
    tosu_classic(HUDTosuClassic::class),
    tosu_custom_hit_error_bar(HUDTosuCustomHitErrorBar::class),
    tosu_grind_timer(HUDTosuGrindTimer::class),
    tosu_mitour(HUDTosuMitour::class),
    tosu_osu_like(HUDTosuOsuLike::class),
    tosu_osu_user_stats(HUDTosuOsuUserStats::class),
    tosu_paradox(HUDTosuParadox::class),
    tosu_re_comfortaa(HUDTosuReComfortaa::class),
    tosu_simple_pp_counter(HUDTosuSimplePpCounter::class),
    tosu_debug(HUDTosuDebug::class),
    tosu_twitch_np_bot(HUDTosuTwitchNpBot::class),
    tosu_veadotube(HUDTosuVeadotube::class),
    tosu_vertigo(HUDTosuVertigo::class);

    companion object {
        operator fun get(type: KClass<out HUDElement>) = entries.first { it.type == type }
        operator fun get(name: String) = entries.find { it.name == name }
    }
}


abstract class HUDElement : UIContainer(), IGameplayEvents {

    /**
     * Returns the name of this element.
     */
    open val name
        get() = HUDElements[this::class].name.replace('_', ' ').capitalize()

    /**
     * Indicates whether the element is selected.
     */
    val isSelected
        get() = (parent as? GameplayHUD)?.selected == this

    /**
     * Whether this [HUDElement] should be shown.
     */
    open val shouldBeShown = !Config.isHideInGameUI()

    /**
     * The overlay for this element to be used in edit mode.
     */
    var editorOverlay: HUDElementOverlay? = null

    /**
     * The restore data of the element.
     */
    var restoreData: HUDElementSkinData? = null


    protected var isInEditMode = false
        private set


    private var connectionLine: UILine? = null


    //region Skinning

    /**
     * Sets the skin data of the element.
     */
    open fun setSkinData(data: HUDElementSkinData?) {
        if (data == null) {
            return
        }

        anchor = data.anchor
        origin = data.origin
        // Rotation always pivots around the visual center, independently of the origin.
        rotationCenter = Anchor.Center
        rotation = data.rotation
        setScale(
            data.scale * if (data.flipX) -1f else 1f,
            data.scale * if (data.flipY) -1f else 1f
        )
        setPosition(data.position.x, data.position.y)
        setSettings(data.settings)

        // When the element is restored it's usually selected so we need to update the connection line.
        if (isSelected) {
            editorOverlay?.updateOutline()
            updateConnectionLine()
        }
    }

    /**
     * Creates a [HUDElementSkinData] object with the current element's skin data.
     */
    open fun getSkinData() = HUDElementSkinData(
        type = this::class,
        anchor = anchor,
        origin = origin,
        scale = (abs(mScaleX) + abs(mScaleY)) / 2f,
        position = Vec2(x, y),
        settings = getSettings(),
        rotation = rotation,
        flipX = mScaleX < 0f,
        flipY = mScaleY < 0f
    )

    /**
     * Returns element-specific settings to be persisted in the skin JSON.
     */
    open fun getSettings(): JSONObject? = null

    /**
     * Applies element-specific settings read from the skin JSON.
     */
    open fun setSettings(settings: JSONObject?) {}

    /**
     * Restores the element to its original state before any changes were made.
     */
    fun restore() {
        setSkinData(restoreData)
    }

    //endregion

    //region Element events

    /**
     * Sets the edit mode of the element.
     */
    open fun setEditMode(value: Boolean) {
        isInEditMode = value

        if (value) {
            background = UIBox().apply {
                color = Color4(0x29F27272)
                alpha = 0.15f
            }
            editorOverlay = HUDElementOverlay(this)

            parent!!.attachChild(editorOverlay!!)
        } else {
            connectionLine?.detachSelf()
            editorOverlay?.detachSelf()

            connectionLine = null
            background = null
            editorOverlay = null
        }
    }

    /**
     * Called when the selection state of the element changes.
     */
    open fun onSelectionStateChange(isSelected: Boolean) {

        background?.clearEntityModifiers()
        background?.fadeTo(if (isSelected) 0.5f else 0.15f, 0.1f)

        editorOverlay?.clearEntityModifiers()
        editorOverlay?.fadeTo(if (isSelected) 1f else 0f, 0.1f)

        if (isSelected) {
            updateConnectionLine()
        } else {
            wasSelected = false
        }

        connectionLine?.clearEntityModifiers()
        connectionLine?.fadeTo(if (isSelected) 1f else 0f, 0.1f)
    }

    //endregion

    //region Gameplay events

    override fun onGameplayUpdate(gameScene: GameScene, secondsElapsed: Float) {}

    override fun onGameplayTouchDown(time: Float) {}

    override fun onHitObjectLifetimeStart(obj: HitObject) {}

    override fun onNoteHit(statistics: StatisticV2) {}

    override fun onBreakStateChange(isBreak: Boolean) {}

    override fun onAccuracyRegister(type: HitObjectType, accuracy: Float) {}

    override fun onAimJudgement(objectPosition: PointF, cursorPosition: PointF, objectRadius: Float) {}

    override fun onSeek() {}

    //endregion

    //region Entity events

    private var initialX = 0f
    private var initialY = 0f

    private var wasSelected = false
    private var wasMoved = false


    override fun onAreaTouched(event: TouchEvent, localX: Float, localY: Float): Boolean {

        if (isInEditMode) {
            val hud = parent as GameplayHUD

            val parentLocalX = absoluteX + localX
            val parentLocalY = absoluteY + localY

            val deltaX = parentLocalX - initialX
            val deltaY = parentLocalY - initialY

            if (event.isActionDown) {
                initialX = parentLocalX
                initialY = parentLocalY

                wasMoved = false
                wasSelected = hud.selected == this

                hud.selected = this
                return true
            }

            if (event.isActionMove) {
                // Preventing from moving the element if it's not selected.
                if (isSelected) {
                    move(deltaX, deltaY)
                    wasMoved = true

                    initialX = parentLocalX
                    initialY = parentLocalY
                    return true
                }
            }

            if (event.isActionUp) {
                if (wasSelected && isSelected && !wasMoved) {
                    hud.forEachElement { element ->

                        if (element != this && element.contains(parentLocalX, parentLocalY)) {
                            hud.selected = element
                            return@forEachElement
                        }
                    }
                }
                return true
            }
        }

        return false
    }

    override fun onInvalidateTransformations() {
        super.onInvalidateTransformations()
        editorOverlay?.onInvalidateTransformations()
    }

    //endregion

    //region Edit mode

    private fun applyClosestAnchorOrigin() {

        val drawSize = Vec2(size.x * abs(scaleX), size.y * abs(scaleY))
        val drawPosition = anchorPosition + position - drawSize * origin
        val parentDrawSize = (parent as UIComponent).size

        val relativeTopLeft = drawPosition / parentDrawSize
        val relativeTopRight = (drawPosition + Vec2(drawSize.x, 0f)) / parentDrawSize
        val relativeBottomRight = (drawPosition + drawSize) / parentDrawSize
        val relativeBottomLeft = (drawPosition + Vec2(0f, drawSize.y)) / parentDrawSize

        val closest = Anchor.all.minBy {
            minOf(
                abs(relativeTopLeft.distance(it)),
                abs(relativeTopRight.distance(it)),
                abs(relativeBottomRight.distance(it)),
                abs(relativeBottomLeft.distance(it))
            )
        }

        if (anchor != closest) {
            val previousAnchorOffset = anchorPosition
            anchor = closest
            position -= anchorPosition - previousAnchorOffset
        }

        if (origin != closest) {
            val previousOriginOffset = -(drawSize * origin)
            val originOffset = -(drawSize * closest)
            origin = closest
            rotationCenter = Anchor.Center
            position -= originOffset - previousOriginOffset
        }
    }

    private fun updateConnectionLine() {

        if (connectionLine == null) {
            connectionLine = UILine().apply {
                color = Color4(0xFFF27272)
                lineWidth = 10f
                alpha = 0f
            }
            parent!!.attachChild(connectionLine!!)
        }

        val drawSize = Vec2(size.x * abs(scaleX), size.y * abs(scaleY))

        connectionLine!!.fromPoint = anchorPosition
        connectionLine!!.toPoint = (editorOverlay?.outlinePosition ?: Vec2.Zero) + drawSize * origin
    }

    override fun setScaleX(pScaleX: Float) {
        super.setScaleX(pScaleX)
        updateConnectionLine()
    }

    override fun setScaleY(pScaleY: Float) {
        super.setScaleY(pScaleY)
        updateConnectionLine()
    }

    override fun setScale(pScale: Float) {
        super.setScale(pScale)
        updateConnectionLine()
    }

    override fun setScale(pScaleX: Float, pScaleY: Float) {
        super.setScale(pScaleX, pScaleY)
        updateConnectionLine()
    }

    override fun detachSelf(): Boolean {
        editorOverlay?.detachSelf()
        connectionLine?.detachSelf()

        return super.detachSelf()
    }

    /**
     * Mirrors the element horizontally, keeping its position.
     */
    fun flipHorizontally() {
        setScale(-scaleX, scaleY)
    }

    /**
     * Mirrors the element vertically, keeping its position.
     */
    fun flipVertically() {
        setScale(scaleX, -scaleY)
    }

    /**
     * Rotates the element by the specified amount of degrees.
     */
    fun rotateBy(degrees: Float) {
        rotation = (rotation + degrees) % 360f
    }

    /**
     * Moves the element by the specified delta.
     */
    fun move(deltaX: Float, deltaY: Float) {
        setPosition(x + deltaX, y + deltaY)
        applyClosestAnchorOrigin()
        updateConnectionLine()
    }

    /**
     * Removes the element from the HUD.
     */
    fun remove() {
        setEditMode(false)
        detachSelf()
    }

    //endregion
}

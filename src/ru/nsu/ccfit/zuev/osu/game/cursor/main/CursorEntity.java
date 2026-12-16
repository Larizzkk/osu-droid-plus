package ru.nsu.ccfit.zuev.osu.game.cursor.main;

import com.osudroid.graphics.shader.CursorBlurOverlay;
import com.reco1l.andengine.component.UIComponent;

import com.reco1l.andengine.Anchor;
import com.reco1l.andengine.sprite.UISprite;

import org.anddev.andengine.entity.Entity;
import org.anddev.andengine.entity.particle.emitter.PointParticleEmitter;
import org.anddev.andengine.entity.scene.Scene;
import org.anddev.andengine.engine.camera.Camera;
import org.anddev.andengine.opengl.texture.region.TextureRegion;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import ru.nsu.ccfit.zuev.osu.Config;
import ru.nsu.ccfit.zuev.osu.GlobalManager;
import ru.nsu.ccfit.zuev.osu.ResourceManager;
import ru.nsu.ccfit.zuev.osu.game.cursor.trail.CursorTrail;
import ru.nsu.ccfit.zuev.osu.game.cursor.trail.CursorTrailClassic;
import ru.nsu.ccfit.zuev.osu.game.cursor.trail.CursorTrailOptimized;

public class CursorEntity extends UIComponent {
    protected CursorSprite cursorSprite;
    private CursorMotionBlur motionBlur;
    /** True while the GLES2 overlay draws the only visible cursor. */
    private boolean blurHidesCursor;
    protected Object trail = null; // CursorTrail (legacy) or CursorTrailOptimized (long)
    private boolean isShowing = false;
    protected int trailImplementation = 1; // Default to long (optimized) trail

    // Original osu!droid particle trail (style 2).
    private PointParticleEmitter classicEmitter = null;
    private float classicOffsetX = 0f;
    private float classicOffsetY = 0f;

    // Trail delay: only show trail when cursor is held >1s
    private float showTimer = 0f;
    private boolean trailEnabled = false;
    // Flag to prevent double trail update in AutoCursor mode
    private boolean trailUpdatedThisFrame = false;
    // When true, trail is enabled immediately regardless of delay (for replay playback)
    private boolean forceTrailEnabled = false;

    /** Skin generation the sprite/trail textures were built from. */
    private int skinVersion;

    // osu! "Cursor ripples": a short expanding ring drawn under the cursor on
    // every press. Kept at scene level so a moving cursor does not drag it.
    private static final float RIPPLE_DURATION = 0.7f;
    private static final float RIPPLE_START_SCALE = 0.2f;
    private static final float RIPPLE_END_SCALE = 1.6f;
    private static final float RIPPLE_START_ALPHA = 0.7f;
    private final List<Ripple> ripples = new ArrayList<>();

    /** Cursor size multiplier from the automatic cursor sizing setting. */
    private final float cursorScale;

    /** Transform wrapper used for the squash-and-stretch cursor deformation. */
    private static final class DeformContainer extends UIComponent {
    }

    private final DeformContainer deformRoot = new DeformContainer();
    private boolean squashStretchEnabled = true;
    private boolean hasLastCursorPos;
    private float lastCursorX;
    private float lastCursorY;
    private boolean hasMotionVelocity;
    private float motionVelocityX;
    private float motionVelocityY;
    private float currentStretch;
    private float deformAngle;
    private boolean hasDeformAngle;

    private static final class Ripple {
        final UISprite sprite;
        float age;

        Ripple(UISprite sprite) {
            this.sprite = sprite;
        }
    }

    /**
     * Throttled settings refresh: Config.get*() hits SharedPreferences, so the
     * trail keys must not be read from update() every frame. Persistent cursors
     * (the menu cursor) rely on this to pick up settings-screen changes live.
     */
    private static final float SETTINGS_REFRESH_INTERVAL = 0.5f;
    private float settingsRefreshTimer = 0f;
    private boolean trailDelayEnabled = true;


    public CursorEntity() {
        this(1f);
    }

    /**
     * @param cursorScale Extra cursor scale, used by the automatic cursor sizing
     *                    setting (osu! "Automatic cursor sizing").
     */
    public CursorEntity(float cursorScale) {
        this.cursorScale = cursorScale;
        skinVersion = ResourceManager.getInstance().getSkinVersion();
        CursorBlurOverlay.setSkinPath(Config.getSkinPath());
        // The port's CursorSprite anchors itself to the centre and loads the
        // skin texture on its own.
        cursorSprite = new CursorSprite(cursorScale);
        // New key: the old ghost-trail implementation used "cursorMotionBlur"
        // with a default of OFF, and that stale preference must not silently
        // disable the new directional blur.
        // Load trail implementation from config
        loadTrailImplementation();
        trailDelayEnabled = Config.getBoolean("trailDelayEnabled", true);

        if (Config.isUseParticles()) {
            TextureRegion trailTex = ResourceManager.getInstance().getTexture("cursortrail");

            // Create trail based on implementation
            createTrail(trailTex);
        }

        // The blur tracker is a child of the cursor and is attached after the
        // sprite, so its draw callback runs with the final cursor position. It
        // draws nothing in this GLES1 context; the shader overlay does the work.
        squashStretchEnabled = Config.getBoolean("cursorSquashStretch", true);
        deformRoot.attachChild(cursorSprite);
        attachChild(deformRoot);
        ensureMotionBlur();
        if (motionBlur != null && !motionBlur.hasParent()) {
            attachChild(motionBlur);
        }
        setVisible(false);

        // Not necessary to update by itself since it's done by GameScene.
        setIgnoreUpdate(true);
    }

    private void loadTrailImplementation() {
        try {
            trailImplementation = Integer.parseInt(Config.getString("trailImplementation", "1"));
        } catch (Exception e) {
            trailImplementation = 1;
        }
        // Clamp to valid range: 0=legacy, 1=long (optimized), 2=osu!droid
        trailImplementation = Math.max(0, Math.min(2, trailImplementation));
    }

    /**
     * Creates the blur tracker once per cursor. It does not depend on the skin
     * texture: the GLES2 overlay loads cursor.png itself and can reload it after
     * a skin switch.
     */
    private void ensureMotionBlur() {
        if (motionBlur != null) {
            return;
        }

        motionBlur = new CursorMotionBlur(this);
        if (cursorSprite.hasParent()) {
            attachChild(motionBlur);
        }
    }

    private void createTrail(TextureRegion trailTex) {
        switch (trailImplementation) {
            case 0: // Legacy trail — stable's standard time-gated points (torn look)
                trail = new CursorTrail(trailTex, cursorSprite);
                ((CursorTrail) trail).setParticlesSpawnEnabled(false);
                break;

            case 1: // Long trail (optimized)
                trail = new CursorTrailOptimized(trailTex, cursorSprite);
                break;

            case 2: // Original osu!droid particle trail
                classicOffsetX = -trailTex.getWidth() / 2f;
                classicOffsetY = -trailTex.getHeight() / 2f;
                classicEmitter = new PointParticleEmitter(classicOffsetX, classicOffsetY);
                int spawnRate = (int) (GlobalManager.getInstance().getMainActivity().getRefreshRate() * 2);
                trail = new CursorTrailClassic(classicEmitter, spawnRate, trailTex, cursorSprite);
                break;

            default:
                trail = new CursorTrailOptimized(trailTex, cursorSprite);
                break;
        }
    }

    /**
     * Set trail implementation (0=legacy, 1=long/optimized)
     * Note: This requires recreating the trail
     */
    public void setTrailImplementation(int implementation) {
        implementation = Math.max(0, Math.min(2, implementation));
        if (trailImplementation != implementation) {
            trailImplementation = implementation;
            Config.setString("trailImplementation", String.valueOf(trailImplementation));

            // Recreate trail if particles are enabled
            if (Config.isUseParticles()) {
                TextureRegion trailTex = ResourceManager.getInstance().getTexture("cursortrail");
                Entity oldTrail = trail instanceof Entity ? (Entity) trail : null;

                if (oldTrail != null) {
                    oldTrail.detachSelf();
                    if (oldTrail instanceof CursorTrailOptimized) {
                        // Releases the old sprite batch (its texture is final) before the
                        // object is dropped; the legacy trail has no native resources.
                        ((CursorTrailOptimized) oldTrail).cleanup();
                    }
                }

                createTrail(trailTex);

                // The trail must render below the cursor, and attachChild() appends.
                // Re-attach the cursor after the new trail, but detach it first: a
                // second attach without detaching throws "pEntity already has a parent!".
                if (getParent() instanceof Scene && trail instanceof Entity) {
                    Scene parent = (Scene) getParent();
                    if (hasParent()) {
                        detachSelf();
                    }
                    parent.attachChild((Entity) trail);
                    parent.attachChild(this);
                }
            }
        }
    }

    /**
     * Get current trail implementation
     */
    public int getTrailImplementation() {
        return trailImplementation;
    }

    /**
     * Re-reads the "trailImplementation" preference and rebuilds the trail in
     * place when it differs from the one captured at construction. Needed by
     * persistent cursors (e.g. the menu cursor) that outlive a settings change.
     * No-op when the preference is unchanged. CursorEntity.update() already calls
     * it on a 0.5s throttle, so callers normally do not need to poll it.
     */
    public void refreshTrailImplementation() {
        int requested;
        try {
            requested = Integer.parseInt(Config.getString("trailImplementation", "1"));
        } catch (Exception e) {
            requested = 1;
        }
        // Clamp to valid range: 0=legacy, 1=long (optimized), 2=osu!droid
        requested = Math.max(0, Math.min(2, requested));

        if (requested != trailImplementation) {
            setTrailImplementation(requested);
        }
    }

    /**
     * Applies the "Cursor trail" (particles) toggle without recreating the
     * cursor. Menu cursors are persistent, so unlike gameplay they never get a
     * fresh CursorEntity when the setting changes; without this the old trail
     * kept drawing until the scene was rebuilt.
     */
    private void refreshTrailEnabled() {
        boolean wanted = Config.isUseParticles();
        if (!wanted) {
            removeTrail();
            return;
        }
        if (trail != null) {
            return;
        }

        TextureRegion trailTex = ResourceManager.getInstance().getTexture("cursortrail");
        if (trailTex == null) {
            return;
        }
        createTrail(trailTex);

        // Keep the trail below the cursor when re-attaching to an existing scene.
        if (trail instanceof Entity && getParent() instanceof Scene && hasParent()) {
            Scene parent = (Scene) getParent();
            Entity trailEntity = (Entity) trail;
            if (trailEntity.hasParent()) {
                trailEntity.detachSelf();
            }
            detachSelf();
            parent.attachChild(trailEntity);
            parent.attachChild(this);
        }
        resetTrail();
    }

    /** Immediately detaches and releases the current trail. */
    private void removeTrail() {
        if (trail == null) {
            return;
        }
        if (trail instanceof Entity) {
            Entity oldTrail = (Entity) trail;
            if (oldTrail.hasParent()) {
                oldTrail.detachSelf();
            }
            if (oldTrail instanceof CursorTrailOptimized) {
                ((CursorTrailOptimized) oldTrail).cleanup();
            }
        }
        trail = null;
        classicEmitter = null;
        trailEnabled = false;
        trailUpdatedThisFrame = false;
    }

    /**
     * When true, trail bypasses the delay timer and enables immediately.
     * Used during replay playback where frequent UP/DOWN transitions would
     * otherwise reset the delay timer and prevent the trail from ever showing.
     */
    public void setForceTrailEnabled(boolean force) {
        forceTrailEnabled = force;
        if (force && isShowing && !trailEnabled && trail != null) {
            trailEnabled = true;
            if (trailImplementation == 0) {
                ((CursorTrail) trail).setParticlesSpawnEnabled(true);
            } else if (trailImplementation == 2) {
                ((CursorTrailClassic) trail).setParticlesSpawnEnabled(true);
            }
        }
    }

    /**
     * Reset trail state. Used during replay to clear old position data.
     */
    public void resetTrail() {
        if (trail != null) {
            switch (trailImplementation) {
                case 0: ((CursorTrail) trail).reset(); break;
                case 1: ((CursorTrailOptimized) trail).reset(); break;
                case 2: ((CursorTrailClassic) trail).reset(); break;
            }
        }
    }

    /**
     * While the blur overlay is drawing the cursor, the sharp sprite must not
     * draw on top of it. The overlay is a separate surface above the game, so
     * leaving this sprite visible produced a second, sharp cursor next to the
     * blurred one.
     */
    void setMotionBlurHidesCursor(boolean hide) {
        blurHidesCursor = hide;
        if (cursorSprite != null) {
            cursorSprite.setVisible(!hide);
        }
    }

    public boolean isShowing() {
        return isShowing;
    }

    public void setShowing(boolean showing) {
        if (motionBlur != null && showing != isShowing) {
            // A tap/UP is a discontinuity for the blur just like it is for the
            // trail: never smear across the previous position.
            motionBlur.reset();
        }
        if (!showing) {
            setMotionBlurHidesCursor(false);
            // Cursor hidden: reset timer and disable trail
            showTimer = 0f;
            trailEnabled = false;
            if (trail != null) {
                switch (trailImplementation) {
                    case 0:
                        // Original osu! behavior: existing points are NOT erased when the
                        // cursor hides — spawning stops and the remaining points age out on
                        // their own (stable just returns early, no wipe). The spawn gate
                        // timestamp persists, so resuming continues after ≤16.67ms.
                        ((CursorTrail) trail).setParticlesSpawnEnabled(false);
                        break;
                    case 1:
                        // Do NOT erase the ribbon: mark the input discontinuity so the next
                        // position update starts a fresh ribbon instead of interpolating from
                        // the lift point, and let the remaining points age out naturally via
                        // updateRemovalOnly() while hidden (danser-go behavior).
                        ((CursorTrailOptimized) trail).markDiscontinuity();
                        break;
                    case 2:
                        ((CursorTrailClassic) trail).setParticlesSpawnEnabled(false);
                        break;
                }
            }
        } else if (!isShowing) {
            // Cursor re-appearing (new tap somewhere else)
            showTimer = 0f;
            if (trailImplementation == 0) {
                // Legacy particles spawn immediately upon cursor show (no trail delay).
                trailEnabled = true;
                if (trail != null) {
                    ((CursorTrail) trail).setParticlesSpawnEnabled(true);
                }
            } else if (trailImplementation == 2) {
                // Original osu!droid trail also needs no delay.
                trailEnabled = true;
                if (trail != null) {
                    ((CursorTrailClassic) trail).setParticlesSpawnEnabled(true);
                }
            } else {
                if (!forceTrailEnabled) {
                    trailEnabled = false;
                }
                if (trail != null) {
                    ((CursorTrailOptimized) trail).markDiscontinuity();
                }
            }
        }
        isShowing = showing;
        setVisible(showing);
    }

    /**
     * Called by the input paths on every fresh ACTION_DOWN. Guarantees the long
     * trail never interpolates across a re-press even if no hidden frame was
     * rendered between the lift and the new press (thread timing), and regardless
     * of tap distance. The legacy trail needs no discontinuity marker: its stable
     * spawn is time-gated at the CURRENT position and never interpolates.
     */
    public void onCursorPress() {
        if (motionBlur != null) {
            motionBlur.reset();
        }
        if (trail != null && trailImplementation == 1) {
            ((CursorTrailOptimized) trail).markDiscontinuity();
        }
    }

    public void click() {
        cursorSprite.handleClick();
        spawnRipple();
    }

    /** Spawns the osu! cursor ripple at the current cursor position. */
    private void spawnRipple() {
        if (!Config.getBoolean("cursorRipple", false)) {
            return;
        }
        if (!(getParent() instanceof Entity)) {
            return;
        }
        TextureRegion texture = ResourceManager.getInstance().getTexture("hitcircleoverlay");
        if (texture == null) {
            return;
        }

        UISprite sprite = new UISprite(texture);
        // The ripple is a sibling of the cursor in the scene, not a child of the
        // cursor entity. With a centred anchor the scene's width would be added
        // to the position, so anchor at the top-left: the origin (scale centre)
        // still keeps it centred on the cursor.
        sprite.setAnchor(Anchor.TopLeft);
        sprite.setOrigin(Anchor.Center);
        sprite.setPosition(getX(), getY());
        sprite.setScale(RIPPLE_START_SCALE);
        sprite.setAlpha(RIPPLE_START_ALPHA);
        ((Entity) getParent()).attachChild(sprite);
        ripples.add(new Ripple(sprite));
    }

    private void updateRipples(float pSecondsElapsed) {
        if (ripples.isEmpty()) {
            return;
        }
        for (Iterator<Ripple> iterator = ripples.iterator(); iterator.hasNext(); ) {
            Ripple ripple = iterator.next();
            ripple.age += pSecondsElapsed;
            float progress = ripple.age / RIPPLE_DURATION;

            if (progress >= 1f) {
                ripple.sprite.detachSelf();
                iterator.remove();
                continue;
            }

            ripple.sprite.setScale(RIPPLE_START_SCALE
                    + (RIPPLE_END_SCALE - RIPPLE_START_SCALE) * progress);
            ripple.sprite.setAlpha(RIPPLE_START_ALPHA * (1f - progress));
        }
    }

    /** Resets the squash-and-stretch state (cursor hidden, disabled or jumped). */
    private void resetDeformation() {
        hasLastCursorPos = false;
        hasMotionVelocity = false;
        motionVelocityX = 0f;
        motionVelocityY = 0f;
        currentStretch = 0f;
        deformAngle = 0f;
        hasDeformAngle = false;
        if (deformRoot != null) {
            deformRoot.setScale(1f);
            deformRoot.setRotation(0f);
        }
    }

    /**
     * Deforms the cursor like a bouncy ball: it stretches along the motion
     * direction when moving or speeding up, and squashes along it when slowing
     * down. The deformation uses the wrapper so the sprite's click scale
     * animation and skin rotation still work normally.
     */
    private void updateCursorDeformation(float dt) {
        if (!squashStretchEnabled || dt <= 0f || dt > 0.5f) {
            resetDeformation();
            return;
        }

        final float x = getX();
        final float y = getY();
        if (!hasLastCursorPos) {
            lastCursorX = x;
            lastCursorY = y;
            hasLastCursorPos = true;
            return;
        }

        final float dx = x - lastCursorX;
        final float dy = y - lastCursorY;
        lastCursorX = x;
        lastCursorY = y;

        final Camera camera = GlobalManager.getInstance().getCamera();
        final float reference = camera != null && camera.getWidth() > 0f ? camera.getWidth() : 1280f;

        final float vx = dx / dt;
        final float vy = dy / dt;
        final float speed = (float) Math.sqrt(vx * vx + vy * vy);
        if (!Float.isFinite(speed) || speed > reference * 40f) {
            resetDeformation();
            hasLastCursorPos = true;
            lastCursorX = x;
            lastCursorY = y;
            return;
        }

        final float normSpeed = speed / reference;
        float targetStretch = Math.min(1f, Math.max(0f, (normSpeed - 0.12f) / 3.2f)) * 0.34f;

        if (hasMotionVelocity && speed > 1f) {
            final float ax = (vx - motionVelocityX) / dt;
            final float ay = (vy - motionVelocityY) / dt;
            final float along = (ax * vx + ay * vy) / speed;
            final float normalizedAcceleration = along / (reference * 12f);
            if (normalizedAcceleration >= 0f) {
                targetStretch += Math.min(1f, normalizedAcceleration) * 0.14f;
            } else {
                targetStretch -= Math.min(1f, -normalizedAcceleration) * 0.24f;
            }
        }

        if (speed > 1f) {
            final float angle = (float) Math.atan2(vy, vx);
            if (!hasDeformAngle) {
                deformAngle = angle;
                hasDeformAngle = true;
            } else {
                float delta = angle - deformAngle;
                while (delta > Math.PI) delta -= (float) (Math.PI * 2.0);
                while (delta < -Math.PI) delta += (float) (Math.PI * 2.0);
                deformAngle += delta * (1f - (float) Math.exp(-dt * 24f));
            }
            motionVelocityX = vx;
            motionVelocityY = vy;
            hasMotionVelocity = true;
        } else {
            hasMotionVelocity = false;
        }

        targetStretch = Math.max(-0.26f, Math.min(0.38f, targetStretch));
        currentStretch += (targetStretch - currentStretch) * (1f - (float) Math.exp(-dt * 22f));

        if (Math.abs(currentStretch) < 0.001f) {
            currentStretch = 0f;
            deformRoot.setScale(1f);
        } else {
            deformRoot.setRotation((float) Math.toDegrees(deformAngle));
            deformRoot.setScaleX(1f + currentStretch);
            deformRoot.setScaleY(1f - currentStretch * 0.55f);
        }
    }

    private void clearRipples() {
        for (Ripple ripple : ripples) {
            ripple.sprite.detachSelf();
        }
        ripples.clear();
    }

    public void update(float pSecondsElapsed) {
        updateRipples(pSecondsElapsed);

        if (isShowing) {
            updateCursorDeformation(pSecondsElapsed);
        } else if (hasLastCursorPos || currentStretch != 0f) {
            resetDeformation();
        }

        // Re-pull the skin textures when the player switches skins.
        int currentSkinVersion = ResourceManager.getInstance().getSkinVersion();
        if (currentSkinVersion != skinVersion) {
            skinVersion = currentSkinVersion;
            refreshSkinTextures();
        }

        // Pick up cursor/trail setting changes without a reload. Throttled: this is
        // the only place persistent cursors get their settings refreshed from.
        settingsRefreshTimer += pSecondsElapsed;
        if (settingsRefreshTimer >= SETTINGS_REFRESH_INTERVAL) {
            settingsRefreshTimer = 0f;
            refreshTrailImplementation();
            refreshTrailEnabled();
            updateTrailLength();
            trailDelayEnabled = Config.getBoolean("trailDelayEnabled", true);
            squashStretchEnabled = Config.getBoolean("cursorSquashStretch", true);
            if (!squashStretchEnabled) {
                resetDeformation();
            }
            ensureMotionBlur();
            if (motionBlur != null) {
                motionBlur.reloadSettings();
            }
        }

        if (isShowing) {
            cursorSprite.update(pSecondsElapsed);

            // Track how long cursor has been showing
            showTimer += pSecondsElapsed;

            if (trailImplementation == 0) {
                trailEnabled = true;
                if (trail != null) {
                    ((CursorTrail) trail).setParticlesSpawnEnabled(true);
                    // Stable standard branch: feed the cursor position once per frame;
                    // the trail emits a point every ~16.67ms at the current position
                    // (no segment interpolation → visibly torn at speed).
                    ((CursorTrail) trail).feedPosition(getX(), getY());
                }
            } else if (trailImplementation == 2) {
                trailEnabled = true;
                if (trail != null) {
                    ((CursorTrailClassic) trail).setParticlesSpawnEnabled(true);
                    ((CursorTrailClassic) trail).update();
                }
            } else if (forceTrailEnabled || !trailDelayEnabled) {
                if (!trailEnabled) {
                    trailEnabled = true;
                    if (trail != null) {
                        ((CursorTrailOptimized) trail).reset();
                    }
                }
            } else if (showTimer > 1.0f && !trailEnabled) {
                // Trail delay elapsed: enable the long trail for real gameplay.
                trailEnabled = true;
                if (trail != null) {
                    ((CursorTrailOptimized) trail).reset();
                }
            }
        } else {
            showTimer = 0f;
        }

        // Update trail position if not already updated by updateTrailFromMovement().
        // Skip while hidden: in replay mode (forceTrailEnabled) the trail stays "enabled"
        // through ACTION_UP, and feeding it the stale cursor position would keep drawing
        // segments from the lift point.
        if (!trailUpdatedThisFrame && isShowing && trailEnabled && trail != null) {
            float tx = getX();
            float ty = getY();
            switch (trailImplementation) {
                case 0:
                    // Legacy trail is fed from the block above (feedPosition).
                    break;
                case 1: ((CursorTrailOptimized) trail).updatePosition(tx, ty, pSecondsElapsed); break;
                case 2:
                    // Particle emitter follows the cursor via setPosition().
                    break;
            }
        } else if (!isShowing && trailImplementation == 1 && trail != null) {
            // Hidden cursor: keep aging the remaining points out (danser-go removal runs
            // every frame from the point count), so the trail disappears after the finger
            // is lifted even though no positions are being fed.
            ((CursorTrailOptimized) trail).updateRemovalOnly(pSecondsElapsed);
        }
        trailUpdatedThisFrame = false;

        super.onManagedUpdate(pSecondsElapsed);
    }

    public void attachToScene(Scene fgScene) {
        // Attach order = render order: the trail goes first, the cursor sprite on
        // top of it, so the ribbon never covers the cursor itself.
        if (trail != null) {
            if (trail instanceof Entity && ((Entity) trail).hasParent()) {
                ((Entity) trail).detachSelf();
            }
            fgScene.attachChild((Entity) trail);
        }
        if (hasParent()) {
            detachSelf();
        }
        fgScene.attachChild(this);
    }

    /**
     * Update trail with current cursor position.
     * Called AFTER setPosition() in updateMovement() so the trail always
     * reads the CURRENT frame's position, not the previous frame's.
     * This eliminates the 1-frame lag that caused trail detachment.
     */
    public void updateTrailFromMovement(float deltaTimeSeconds) {
        if (!trailEnabled || trail == null) return;
        float x = getX();
        float y = getY();
        switch (trailImplementation) {
            case 1:
                ((CursorTrailOptimized) trail).updatePosition(x, y, deltaTimeSeconds);
                break;
        }
        trailUpdatedThisFrame = true;
    }

    public void updateTrailLength() {
        if (trail != null) {
            switch (trailImplementation) {
                case 0:
                    // Legacy trail is fixed-length (upstream behavior); nothing to update.
                    break;
                case 1: // Long trail
                    ((CursorTrailOptimized) trail).updateTrailLength();
                    break;
                case 2:
                    // The classic particle trail has a fixed lifetime.
                    break;
            }
        }
    }

    /**
     * Clean up trail resources. Must be called when the cursor entity is removed.
     */
    /**
     * Re-pulls skin textures after a mid-game skin switch (replay visual panel).
     * AndEngine Sprite has no texture setter, so the cursor sprite is rebuilt in
     * place: transform state (position/scale/visibility) is preserved manually.
     */
    public void refreshSkinTextures() {
        TextureRegion cursorTex = ResourceManager.getInstance().getTexture("cursor");
        if (cursorTex == null) {
            return;
        }
        skinVersion = ResourceManager.getInstance().getSkinVersion();

        float x = getX(), y = getY();
        boolean visible = isVisible();
        float scale = cursorSprite.getScaleX();

        deformRoot.detachChild(cursorSprite);
        cursorSprite.onDetached();

        cursorSprite = new CursorSprite(cursorScale);
        // A skin switch while the overlay owns the cursor must not bring the
        // sharp sprite back for one frame.
        cursorSprite.setVisible(!blurHidesCursor);
        deformRoot.attachChild(cursorSprite);

        // Keep the tracker after the new sprite so it samples the cursor at the
        // same point in the draw pass that renders the visible cursor.
        if (motionBlur != null) {
            if (motionBlur.hasParent()) {
                motionBlur.detachSelf();
            }
            attachChild(motionBlur);
        }

        CursorBlurOverlay.setSkinPath(Config.getSkinPath());
        if (motionBlur != null) {
            // The rebuilt sprite starts at a new draw-pass state; do not bridge
            // the blur history across it.
            motionBlur.reset();
        }

        setPosition(x, y);
        cursorSprite.setScale(scale);
        setVisible(visible);

        if (trail != null) {
            TextureRegion newTrailTex = ResourceManager.getInstance().getTexture("cursortrail");
            if (newTrailTex != null) {
                if (trail instanceof CursorTrailOptimized) {
                    ((CursorTrailOptimized) trail).refreshTexture(newTrailTex, cursorSprite);
                    ((CursorTrailOptimized) trail).markDiscontinuity();
                    ((CursorTrailOptimized) trail).syncToPosition(x, y);
                } else if (trail instanceof CursorTrailClassic) {
                    // The particle system's texture is final; recreate it in place.
                    ((CursorTrailClassic) trail).setParticlesSpawnEnabled(false);
                    ((CursorTrailClassic) trail).detachSelf();
                    createTrail(newTrailTex);
                    if (getParent() instanceof Scene && trail instanceof Entity) {
                        ((Scene) getParent()).attachChild((Entity) trail);
                    }
                    setPosition(x, y);
                } else {
                    // Legacy trail rebinds in place too: live points keep fading with
                    // the new texture instead of being wiped by a full recreate, and the
                    // rebuilt cursor sprite reference is handed over.
                    ((CursorTrail) trail).refreshTexture(newTrailTex, cursorSprite);
                }
            }
        }
    }

    @Override
    public void setPosition(float pX, float pY) {
        if (classicEmitter != null) {
            classicEmitter.setCenter(pX + classicOffsetX, pY + classicOffsetY);
        }
        super.setPosition(pX, pY);
    }

    CursorSprite getCursorSprite() {
        return cursorSprite;
    }

    /** Clears the blur and restores the sharp cursor, e.g. when pausing. */
    public void clearMotionBlur() {
        if (motionBlur != null) {
            motionBlur.reset();
        } else {
            setMotionBlurHidesCursor(false);
        }
    }

    /** Releases native/overlay resources before the entity is discarded. */
    public void dispose() {
        if (motionBlur != null) {
            motionBlur.release();
            motionBlur = null;
        }
        clearRipples();
        cleanupTrail();
    }

    public void cleanupTrail() {
        if (trail != null) {
            switch (trailImplementation) {
                case 1:
                    ((CursorTrailOptimized) trail).cleanup();
                    break;
                case 0:
                    ((CursorTrail) trail).reset();
                    break;
                case 2:
                    ((CursorTrailClassic) trail).reset();
                    break;
            }
            trail = null;
        }
    }
}

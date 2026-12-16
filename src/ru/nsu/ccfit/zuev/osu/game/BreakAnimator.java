package ru.nsu.ccfit.zuev.osu.game;

import com.osudroid.multiplayer.Multiplayer;
import com.osudroid.ui.v2.game.BreakOverlayView;
import com.osudroid.ui.v2.hud.GameplayHUD;
import org.anddev.andengine.entity.primitive.Rectangle;
import org.anddev.andengine.entity.scene.Scene;

import ru.nsu.ccfit.zuev.osu.Config;
import ru.nsu.ccfit.zuev.osu.ResourceManager;
import ru.nsu.ccfit.zuev.osu.scoring.StatisticV2;

public class BreakAnimator extends GameObject {
    private Rectangle dimRectangle;
    private final BreakOverlayView overlay;
    private final StatisticV2 stat;
    private float length;
    private float time;
    private String ending;
    private boolean isbreak = false;
    private boolean over = false;
    private boolean sectionSoundPlayed = false;
    private float dimBrightness = Config.getBackgroundBrightness();

    public BreakAnimator(final Scene scene, final StatisticV2 stat, GameplayHUD hud) {
        length = 0;
        this.stat = stat;
        this.overlay = new BreakOverlayView(hud);
    }

    public void setDimRectangle(Rectangle dimRectangle) {
        this.dimRectangle = dimRectangle;
    }

    public void setDimBrightness(float brightness) {
        dimBrightness = brightness;
    }

    public boolean isBreak() {
        return isbreak;
    }

    public boolean isOver() {
        final boolean isover = over;
        over = false;
        return isover;
    }

    public void reset() {
        isbreak = false;
        over = false;
        length = 0;
        time = 0;
        sectionSoundPlayed = false;
        overlay.resetState();
        resumeBgFade();
    }

    public void init(final float length) {
        init(length, 0);
    }

    public void init(final float length, final float initialTime) {
        if (this.length > 0 && time < this.length) {
            return;
        }
        isbreak = true;
        over = false;
        this.length = length;
        time = initialTime;
        sectionSoundPlayed = false;
        ending = stat.getHp() > 0.5f ? "pass" : "fail";

        overlay.start(length, initialTime, stat.getAccuracy() * 100.0, stat.getMark());

        // Apply the background brightness that matches the current position within the break.
        // The update() loop only uses crossing-event checks to set this, so we must prime it
        // here for seek cases where time starts past those thresholds.
        if (length > 1) {
            if (initialTime < 0.5f) {
                setBgFade(initialTime * 2);
            } else if (length - initialTime < 0.5f) {
                setBgFade((length - initialTime) * 2);
            } else {
                setBgFade(1);
            }
        }
    }

    private void setBgFade(float percent) {
        if (dimRectangle != null && !Config.isNoChangeDimInBreaks()) {
            dimRectangle.setAlpha((1 - dimBrightness) * (1 - percent));
        }
    }

    private void resumeBgFade() {
        if (dimRectangle != null && !Config.isNoChangeDimInBreaks()) {
            dimRectangle.setAlpha(1 - dimBrightness);
        }
    }

    @Override
    public void update(final float dt) {
        if (length == 0 || time >= length) {
            return;
        }
        time += dt;

        overlay.update(dt, stat.getAccuracy() * 100.0, stat.getMark());

        // The old pass/fail card was replaced by the osu! break overlay, but the
        // section sound is kept on the same cue.
        if (length > 3 && !sectionSoundPlayed && time > (length - 1) / 2) {
            sectionSoundPlayed = true;
            var sound = ResourceManager.getInstance().getCustomSound("section" + ending, 1);
            if (sound != null)
                sound.play();
        }
        if (length - time <= 1 && length - time + dt > 1) {
            if (Multiplayer.isMultiplayer) {
                Multiplayer.roomScene.getChat().hide();
            }
        }
        if (length > 1) {
            if (time < 0.5f) {
                setBgFade(time * 2);
            } else if (length - time < 0.5f) {
                setBgFade((length - time) * 2);
            } else if (time >= 0.5f && time - dt < 0.5f)
                setBgFade(1);
        }

        if (time >= length) {
            isbreak = false;
            over = true;
            overlay.hide();
            resumeBgFade();
        }
    }

}

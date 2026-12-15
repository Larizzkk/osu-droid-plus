package com.osudroid.graphics;

import android.util.Log;

import org.anddev.andengine.opengl.util.GLHelper;
import org.anddev.andengine.opengl.view.RenderSurfaceView;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import javax.microedition.khronos.opengles.GL10;
import javax.microedition.khronos.opengles.GL11;

import ru.nsu.ccfit.zuev.osu.Config;

/**
 * Bloom post effect, ported from the "Bloom" shader of osu! (stable).
 *
 * <p>The game renderer is OpenGL ES 1.0 and cannot run fragment shaders, so the
 * same effect is built from two fixed-function steps: the finished frame is
 * copied into a texture, then that texture is drawn over the frame a few times
 * with additive blending and a small offset. Bright pixels therefore bleed into
 * their surroundings, which is what the bloom shader does with its taps.</p>
 *
 * <p>The effect works on phones only while the user enables it. The frame copy
 * is a GPU-side blit, and the taps are four full-screen quads, so the cost stays
 * low enough for a 2D game. It is off by default, like in osu!.</p>
 */
public final class BloomEffect implements RenderSurfaceView.Renderer.PostDrawListener {

    private static final String TAG = "BloomEffect";

    /** How far a tap reads from its own pixel, in texture units. */
    private static final float TAP_OFFSET = 0.004f;

    /** Additive strength of one tap. Four taps add up to a soft glow. */
    private static final float TAP_INTENSITY = 0.08f;

    /** How often the settings value is re-read, in nanoseconds. */
    private static final long SETTING_REFRESH_NS = 500_000_000L;

    /** Length of the blur transition between screens. */
    private static final long TRANSITION_NS = 350_000_000L;

    /** How long to wait before another attempt after a GL failure. */
    private static final long RETRY_DELAY_NS = 1_000_000_000L;

    /** Blur distance of the first and the last transition frame. */
    private static final float TRANSITION_OFFSET_START = 0.002f;
    private static final float TRANSITION_OFFSET_END = 0.018f;

    private static BloomEffect instance;

    private final FloatBuffer vertices;
    private final FloatBuffer texCoords;

    private boolean unsupported;
    private boolean enabled;
    private long lastSettingCheck;
    private long retryAfter;
    private volatile long transitionStart = -1L;

    private int textureId;
    private int textureWidth;
    private int textureHeight;

    private BloomEffect() {
        vertices = directBuffer(new float[] {
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f
        });
        texCoords = directBuffer(new float[8]);
    }

    /** Registers the effect. Call once, before the first frame is drawn. */
    public static void install() {
        if (instance == null) {
            instance = new BloomEffect();
            RenderSurfaceView.Renderer.setPostDrawListener(instance);
        }
    }

    /**
     * Starts the blur transition. The engine calls this on every scene change,
     * so the last frame of the old screen blurs away over the new screen.
     */
    public static void onSceneChanged() {
        BloomEffect effect = instance;
        if (effect != null) {
            effect.transitionStart = System.nanoTime();
        }
    }

    @Override
    public void onPostDraw(GL10 gl, int width, int height) {
        if (unsupported) {
            return;
        }

        updateEnabled();

        if (!enabled) {
            return;
        }

        long now = System.nanoTime();

        if (now < retryAfter) {
            return;
        }

        long start = transitionStart;

        // While the old screen is still fading out, the frame in the texture is
        // kept as it is: copying now would replace it with the new screen.
        if (start >= 0 && now - start < TRANSITION_NS
                && textureId != 0 && textureWidth == width && textureHeight == height) {
            drawTransition(gl, (now - start) / (float) TRANSITION_NS);
            return;
        }

        if (textureId == 0 || textureWidth != width || textureHeight != height) {
            createTexture(gl, width, height);
            if (textureId == 0) {
                return;
            }
        }

        if (!copyFrame(gl, width, height)) {
            return;
        }

        drawGlow(gl);
    }

    private void updateEnabled() {
        long now = System.nanoTime();
        if (now - lastSettingCheck < SETTING_REFRESH_NS) {
            return;
        }
        lastSettingCheck = now;
        enabled = Config.isShaderEffectsEnabled();
    }

    private void createTexture(GL10 gl, int width, int height) {
        if (width > GLHelper.GlMaxTextureWidth || height > GLHelper.GlMaxTextureWidth) {
            Log.w(TAG, "Surface is larger than the maximum texture size; shader effects disabled");
            unsupported = true;
            return;
        }

        releaseTexture(gl);

        drainErrors(gl);

        int[] ids = new int[1];
        gl.glGenTextures(1, ids, 0);
        if (ids[0] == 0) {
            // A failed allocation is retried later: the engine may simply be
            // short on texture memory for a moment (for example while the mod
            // menu is open).
            retryAfter = System.nanoTime() + RETRY_DELAY_NS;
            return;
        }

        gl.glBindTexture(GL10.GL_TEXTURE_2D, ids[0]);
        gl.glTexImage2D(
            GL10.GL_TEXTURE_2D,
            0,
            GL10.GL_RGB,
            width,
            height,
            0,
            GL10.GL_RGB,
            GL10.GL_UNSIGNED_SHORT_5_6_5,
            null
        );
        gl.glTexParameterf(GL10.GL_TEXTURE_2D, GL10.GL_TEXTURE_MIN_FILTER, GL10.GL_LINEAR);
        gl.glTexParameterf(GL10.GL_TEXTURE_2D, GL10.GL_TEXTURE_MAG_FILTER, GL10.GL_LINEAR);
        gl.glTexParameterf(GL10.GL_TEXTURE_2D, GL10.GL_TEXTURE_WRAP_S, GL10.GL_CLAMP_TO_EDGE);
        gl.glTexParameterf(GL10.GL_TEXTURE_2D, GL10.GL_TEXTURE_WRAP_T, GL10.GL_CLAMP_TO_EDGE);

        if (gl.glGetError() != GL10.GL_NO_ERROR) {
            gl.glDeleteTextures(1, ids, 0);
            retryAfter = System.nanoTime() + RETRY_DELAY_NS;
            return;
        }

        textureId = ids[0];
        textureWidth = width;
        textureHeight = height;
    }

    private boolean copyFrame(GL10 gl, int width, int height) {
        drainErrors(gl);

        gl.glBindTexture(GL10.GL_TEXTURE_2D, textureId);
        gl.glCopyTexSubImage2D(GL10.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);

        if (gl.glGetError() != GL10.GL_NO_ERROR) {
            // Keep the effect alive and try again soon instead of turning it off
            // for the rest of the session.
            releaseTexture(gl);
            retryAfter = System.nanoTime() + RETRY_DELAY_NS;
            return false;
        }
        return true;
    }

    /**
     * Clears errors left by the engine, so the checks below only see the calls
     * made by this effect.
     */
    private static void drainErrors(GL10 gl) {
        for (int i = 0; i < 16 && gl.glGetError() != GL10.GL_NO_ERROR; i++) {
            // Each call returns and clears one pending error.
        }
    }

    private void drawGlow(GL10 gl) {
        beginFullScreenPass(gl);

        gl.glBlendFunc(GL10.GL_ONE, GL10.GL_ONE);
        gl.glColor4f(TAP_INTENSITY, TAP_INTENSITY, TAP_INTENSITY, 1f);

        for (int i = 0; i < 4; i++) {
            float offsetX = (i == 0 || i == 3) ? TAP_OFFSET : -TAP_OFFSET;
            float offsetY = (i < 2) ? TAP_OFFSET : -TAP_OFFSET;
            drawQuad(gl, offsetX, offsetY);
        }

        endFullScreenPass(gl);
    }

    /**
     * Fades the previous screen out while widening the blur, revealing the new
     * screen under it. It runs only while the Shader effects setting is on.
     */
    private void drawTransition(GL10 gl, float progress) {
        float alpha = 1f - progress;
        float offset = TRANSITION_OFFSET_START
            + (TRANSITION_OFFSET_END - TRANSITION_OFFSET_START) * progress;

        beginFullScreenPass(gl);

        gl.glBlendFunc(GL10.GL_SRC_ALPHA, GL10.GL_ONE_MINUS_SRC_ALPHA);
        gl.glColor4f(1f, 1f, 1f, alpha);

        for (int i = 0; i < 4; i++) {
            float offsetX = (i == 0 || i == 3) ? offset : -offset;
            float offsetY = (i < 2) ? offset : -offset;
            drawQuad(gl, offsetX, offsetY);
        }

        endFullScreenPass(gl);
    }

    private void beginFullScreenPass(GL10 gl) {
        GLHelper.switchToProjectionMatrix(gl);
        gl.glPushMatrix();
        gl.glLoadIdentity();
        gl.glOrthof(0f, 1f, 0f, 1f, -1f, 1f);

        GLHelper.switchToModelViewMatrix(gl);
        gl.glPushMatrix();
        gl.glLoadIdentity();

        // A scissor left active by the engine would cut the effect at its rect.
        GLHelper.disableScissorTest(gl);
        GLHelper.enableTextures(gl);
        GLHelper.enableBlend(gl);

        gl.glEnableClientState(GL10.GL_VERTEX_ARRAY);
        gl.glEnableClientState(GL10.GL_TEXTURE_COORD_ARRAY);

        // The engine may have left a vertex buffer object bound; the taps use
        // client-side buffers instead.
        if (gl instanceof GL11) {
            ((GL11) gl).glBindBuffer(GL11.GL_ARRAY_BUFFER, 0);
        }

        gl.glBindTexture(GL10.GL_TEXTURE_2D, textureId);

        vertices.position(0);
        gl.glVertexPointer(2, GL10.GL_FLOAT, 0, vertices);
    }

    private void drawQuad(GL10 gl, float offsetX, float offsetY) {
        texCoords.position(0);
        texCoords.put(offsetX).put(offsetY);
        texCoords.put(1f + offsetX).put(offsetY);
        texCoords.put(offsetX).put(1f + offsetY);
        texCoords.put(1f + offsetX).put(1f + offsetY);
        texCoords.position(0);

        gl.glTexCoordPointer(2, GL10.GL_FLOAT, 0, texCoords);
        gl.glDrawArrays(GL10.GL_TRIANGLE_STRIP, 0, 4);
    }

    private void endFullScreenPass(GL10 gl) {
        gl.glDisableClientState(GL10.GL_TEXTURE_COORD_ARRAY);
        gl.glDisableClientState(GL10.GL_VERTEX_ARRAY);

        gl.glBindTexture(GL10.GL_TEXTURE_2D, 0);
        gl.glBlendFunc(GL10.GL_SRC_ALPHA, GL10.GL_ONE_MINUS_SRC_ALPHA);
        gl.glColor4f(1f, 1f, 1f, 1f);

        gl.glPopMatrix();

        GLHelper.switchToProjectionMatrix(gl);
        gl.glPopMatrix();

        GLHelper.resetCachesAfterPostEffect();
    }

    private void releaseTexture(GL10 gl) {
        if (textureId != 0) {
            gl.glDeleteTextures(1, new int[] { textureId }, 0);
            textureId = 0;
        }
        textureWidth = 0;
        textureHeight = 0;
    }

    private static FloatBuffer directBuffer(float[] data) {
        FloatBuffer buffer = ByteBuffer
            .allocateDirect(data.length * Float.BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer();
        buffer.put(data).position(0);
        return buffer;
    }
}

package ru.nsu.ccfit.zuev.osuplusplus.menu;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.microedition.khronos.opengles.GL10;
import org.anddev.andengine.entity.Entity;
import org.anddev.andengine.entity.sprite.batch.ColoredSpriteBatch;
import org.anddev.andengine.opengl.texture.region.TextureRegion;
import ru.nsu.ccfit.zuev.osu.Config;
import ru.nsu.ccfit.zuev.osu.GlobalManager;
import ru.nsu.ccfit.zuev.osu.ResourceManager;

/**
 * Port of danser-go's triangle background visualiser
 * (app/graphics/gui/drawables/triangles.go).
 *
 * Large triangles rise from below the screen, speed up with the low FFT bins
 * of the playing track and take their colour from the current background.
 * The constants below intentionally match danser-go so the effect behaves the
 * same way it does there.
 *
 * All triangles are submitted through one ColoredSpriteBatch instead of one
 * Sprite entity per triangle. That keeps the look and the motion identical
 * while reducing up to 200 draw calls to one and removing the per-spawn Sprite
 * and TextureRegion allocations.
 */
public class DanserTriangleBackground extends Entity {

    private static final float SEPARATION = 1.4f;
    private static final float MIN_SIZE = 60f;
    private static final float MAX_SIZE = 200f;
    private static final int FFT_BARS = 10;
    private static final int MAX_TRIANGLES = 40;
    /** triangleDensity can go up to 500%, so 40 * 5 instances are possible. */
    private static final int MAX_INSTANCES = MAX_TRIANGLES * 5;
    private static final int BATCH_CAPACITY = MAX_INSTANCES + 1;
    private static final float SETTINGS_REFRESH = 0.5f;

    private static final Map<String, int[]> PALETTE_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<String, int[]>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, int[]> eldest) {
                    return size() > 8;
                }
            }
    );

    private final Random random = new Random();
    private final float screenWidth = Config.getRES_WIDTH();
    private final float screenHeight = Config.getRES_HEIGHT();
    private final ArrayList<Triangle> triangles = new ArrayList<>(MAX_INSTANCES);
    private final ArrayList<Triangle> pool = new ArrayList<>(MAX_INSTANCES);

    private float velocity;
    private boolean firstUpdate = true;
    private volatile int[] colorPalette;

    private TextureRegion triangleTexture;
    private TextureRegion shadowTexture;
    private TextureRegion activeTexture;
    private TextureRegion flippedRegion;
    private TriangleBatch batch;
    private int textureWidth;
    private int textureHeight;

    private boolean enabled = true;
    private boolean shadowed = true;
    private float density = 1f;
    private float scale = 1f;
    private float speed = 1f;
    /** Background alpha from danser-go: triangles are multiplied by it. */
    private volatile float brightness = 1f;
    private float settingsAge;
    private final float[] fftBars = new float[FFT_BARS];

    private static final class Triangle {
        float x;
        float y;
        float size;
        float width;
        float shade;
        int colorIndex;
        boolean flipped;
    }

    /**
     * One draw call for the whole field. Vertex positions come from the shared
     * triangle list, colours are calculated in the shader color buffer.
     */
    private final class TriangleBatch extends ColoredSpriteBatch {

        TriangleBatch(TextureRegion region) {
            super(region.getTexture(), BATCH_CAPACITY);
            // SpriteBatch leaves the blend function at (0, 0) for textures that
            // are not premultiplied; the old Sprite used the normal alpha blend.
            setBlendFunction(GL10.GL_SRC_ALPHA, GL10.GL_ONE_MINUS_SRC_ALPHA);
            setIgnoreUpdate(true);
        }

        @Override
        protected boolean onUpdateSpriteBatch() {
            setIndex(0);
            resetColors();

            final int count = triangles.size();
            if (count == 0) {
                return true;
            }

            final int[] palette = colorPalette;
            final boolean hasPalette = palette != null && palette.length > 0;
            final float bgBrightness = brightness;
            final TextureRegion normal = activeTexture;
            final TextureRegion flipped = flippedRegion;
            int rect = 0;

            for (int i = 0; i < count; i++) {
                final Triangle t = triangles.get(i);
                final float r;
                final float g;
                final float b;

                if (hasPalette) {
                    final int color = palette[t.colorIndex % palette.length];
                    r = (((color >> 16) & 0xff) / 255f) * bgBrightness;
                    g = (((color >> 8) & 0xff) / 255f) * bgBrightness;
                    b = ((color & 0xff) / 255f) * bgBrightness;
                } else {
                    final float shaded = t.shade * bgBrightness;
                    r = shaded;
                    g = shaded;
                    b = shaded;
                }

                drawWithoutChecks(
                        t.flipped ? flipped : normal,
                        t.x,
                        t.y,
                        t.width,
                        t.size
                );
                putColor(rect++, r, g, b, 1f);
            }

            setIndex(rect);
            return true;
        }
    }

    public DanserTriangleBackground(String backgroundPath) {
        triangleTexture = getOrLoad("triangle", "gfx/triangle.png");
        shadowTexture = getOrLoad(
            "triangle-shadow",
            "gfx/triangle-shadow.png"
        );
        activeTexture = triangleTexture != null ? triangleTexture : shadowTexture;
        if (activeTexture != null) {
            textureWidth = activeTexture.getWidth();
            textureHeight = activeTexture.getHeight();
        }
        refreshSettings();
        setBackgroundPath(backgroundPath);
    }

    /** SharedPreferences reads are batched; a changed setting applies within 0.5 s. */
    private void refreshSettings() {
        enabled = Config.getBoolean("trianglesEnabled", true);
        shadowed = Config.getBoolean("triangleShadowed", true);
        density = Math.max(0f, Config.getInt("triangleDensity", 100) / 100f);
        scale = Math.max(0.1f, Config.getInt("triangleScale", 100) / 100f);
        speed = Math.max(0.1f, Config.getInt("triangleSpeed", 100) / 100f);

        TextureRegion next = shadowed && shadowTexture != null
            ? shadowTexture
            : triangleTexture;
        if (next == null) {
            next = activeTexture;
        }
        if (next != null && (next != activeTexture || batch == null)) {
            activeTexture = next;
            textureWidth = next.getWidth();
            textureHeight = next.getHeight();
            flippedRegion = next.deepCopy();
            flippedRegion.setFlippedVertical(true);

            if (batch != null) {
                batch.detachSelf();
            }
            batch = new TriangleBatch(activeTexture);
            attachChild(batch);
        }
    }

    private TextureRegion getOrLoad(String name, String path) {
        TextureRegion region = ResourceManager.getInstance().getTexture(name);
        if (region == null) {
            region = ResourceManager.getInstance().loadTexture(
                name,
                path,
                false
            );
        }
        return region;
    }

    @Override
    protected void onManagedUpdate(float dt) {
        super.onManagedUpdate(dt);

        settingsAge += dt;
        if (settingsAge >= SETTINGS_REFRESH) {
            settingsAge = 0f;
            refreshSettings();
        }

        if (!enabled || activeTexture == null) {
            if (!triangles.isEmpty()) clearAll();
            return;
        }

        float deltaMs = Math.max(0f, dt * 1000f);
        velocity = Math.max(velocity, fftBoost());
        velocity *= 1f - (0.05f * deltaMs) / 16f;
        if (velocity < 0f) velocity = 0f;

        float currentSpeed = (velocity + 0.5f) * speed;
        float heightScale = screenHeight / 768f;
        float topLimit = -screenHeight / 2f;

        for (int i = triangles.size() - 1; i >= 0; i--) {
            Triangle triangle = triangles.get(i);

            float normalisedScale =
                (triangle.size / textureHeight) *
                textureWidth /
                MAX_SIZE /
                heightScale /
                scale;
            float factor =
                0.2f + (1f - normalisedScale * 0.8f) * SEPARATION;
            triangle.y -=
                (deltaMs / 16f) *
                currentSpeed *
                factor *
                heightScale;

            // danser removes a triangle when its centre is fully above the
            // top edge plus half its height, not as soon as its bottom touches 0.
            if (triangle.y + triangle.size / 2f < topLimit - triangle.size / 2f) {
                triangles.remove(i);
                if (pool.size() < MAX_INSTANCES) {
                    pool.add(triangle);
                }
            }
        }

        int target = Math.min(MAX_INSTANCES, (int) (MAX_TRIANGLES * density));
        int toAdd = target - triangles.size();
        for (int i = 0; i < toAdd; i++) {
            spawn(firstUpdate);
        }
        if (toAdd > 0) firstUpdate = false;
    }

    private float fftBoost() {
        try {
            var songService = GlobalManager.getInstance().getSongService();
            if (songService == null) return 0f;
            if (!songService.getSpectrum(fftBars, FFT_BARS)) return 0f;

            double boost = 0;
            for (int i = 0; i < FFT_BARS; i++) {
                boost +=
                    (2 * (double) fftBars[i] * fftBars[i] *
                        (FFT_BARS - i)) /
                    FFT_BARS;
            }
            return (float) Math.min(boost * 12, 12);
        } catch (Throwable ignored) {
            return 0f;
        }
    }

    private void spawn(boolean onscreen) {
        float size =
            (MIN_SIZE + random.nextFloat() * (MAX_SIZE - MIN_SIZE)) *
            (screenHeight / 768f) *
            scale;
        float width = size * textureWidth / textureHeight;

        boolean flipped = random.nextFloat() >= 0.5f;

        float centerX = (random.nextFloat() - 0.5f) * screenWidth;
        float centerY = screenHeight + size;
        if (onscreen) {
            centerY =
                screenHeight / 2f -
                (random.nextFloat() - 0.5f) * (screenHeight + size);
        }

        float shade = random.nextFloat() * 0.2f;
        int colorIndex = random.nextInt(Integer.MAX_VALUE);

        Triangle triangle;
        if (pool.isEmpty()) {
            triangle = new Triangle();
        } else {
            triangle = pool.remove(pool.size() - 1);
        }

        triangle.size = size;
        triangle.width = width;
        triangle.x = screenWidth / 2f + centerX - width / 2f;
        triangle.y = centerY - size / 2f;
        triangle.shade = shade;
        triangle.colorIndex = colorIndex;
        triangle.flipped = flipped;

        triangles.add(triangle);
    }

    /** Offsets the whole field for danser's 0.5x background parallax. */
    public void setParallax(float x, float y) {
        setPosition(x * 0.5f, y * 0.5f);
    }

    /** Rebuilds the palette when the menu/gameplay background changes. */
    public void setBackgroundPath(String path) {
        if (path == null || path.isEmpty()) {
            colorPalette = null;
            return;
        }

        int[] cached = PALETTE_CACHE.get(path);
        if (cached == null) {
            cached = extractPalette(path);
            if (cached != null) {
                PALETTE_CACHE.put(path, cached);
            }
        }
        colorPalette = cached;
    }

    /**
     * Matches danser-go's bgAlpha: the background dim rectangle is not a parent
     * of this layer, so the triangles must receive the same brightness factor
     * themselves. 1 = fully visible, 0 = black.
     */
    public void setBrightness(float brightness) {
        float next = Math.max(0f, Math.min(1f, brightness));
        if (Math.abs(next - this.brightness) < 0.001f) {
            return;
        }
        this.brightness = next;
    }

    public void clearAll() {
        if (!triangles.isEmpty()) {
            for (Triangle triangle : triangles) {
                if (pool.size() < MAX_INSTANCES) {
                    pool.add(triangle);
                }
            }
            triangles.clear();
        }
        velocity = 0f;
        firstUpdate = true;
    }

    /**
     * Extracts a small prominent-colour palette from the background image.
     * danser-go uses prominentcolor's k-means; this keeps the same idea
     * (quantise, skip black, return the most frequent distinct colours)
     * without pulling an image-processing dependency into the APK.
     */
    private static int[] extractPalette(String path) {
        if (path == null || path.isEmpty()) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            BitmapFactory.Options options = new BitmapFactory.Options();
            int step = Math.max(
                1,
                Math.min(bounds.outWidth, bounds.outHeight) / 96
            );
            options.inSampleSize = step;
            Bitmap bitmap = BitmapFactory.decodeFile(path, options);
            if (bitmap == null) return null;

            Map<Integer, int[]> buckets = new HashMap<>();
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            int pixelStep = Math.max(1, Math.min(width, height) / 64);
            int[] pixels = new int[width * height];
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
            bitmap.recycle();

            for (int y = 0; y < height; y += pixelStep) {
                int row = y * width;
                for (int x = 0; x < width; x += pixelStep) {
                    int pixel = pixels[row + x];
                    int alpha = (pixel >>> 24) & 0xff;
                    if (alpha < 128) continue;
                    int r = (pixel >> 16) & 0xff;
                    int g = (pixel >> 8) & 0xff;
                    int b = pixel & 0xff;
                    if (r + g + b == 0) continue;

                    int key = ((r >> 3) << 10) | ((g >> 3) << 5) | (b >> 3);
                    int[] bucket = buckets.get(key);
                    if (bucket == null) {
                        bucket = new int[] { 0, 0, 0, 0 };
                        buckets.put(key, bucket);
                    }
                    bucket[0] += r;
                    bucket[1] += g;
                    bucket[2] += b;
                    bucket[3]++;
                }
            }

            List<int[]> sorted = new ArrayList<>(buckets.values());
            sorted.sort((a, b) -> Integer.compare(b[3], a[3]));

            int[] result = new int[10];
            int count = 0;
            for (int[] bucket : sorted) {
                int n = bucket[3];
                int r = bucket[0] / n;
                int g = bucket[1] / n;
                int b = bucket[2] / n;

                boolean tooClose = false;
                for (int i = 0; i < count; i++) {
                    int other = result[i];
                    int dr = r - ((other >> 16) & 0xff);
                    int dg = g - ((other >> 8) & 0xff);
                    int db = b - (other & 0xff);
                    if (dr * dr + dg * dg + db * db < 900) {
                        tooClose = true;
                        break;
                    }
                }
                if (tooClose) continue;

                result[count++] = (0xff << 24) | (r << 16) | (g << 8) | b;
                if (count == result.length) break;
            }

            if (count == 0) return null;
            int[] trimmed = new int[count];
            System.arraycopy(result, 0, trimmed, 0, count);
            return trimmed;
        } catch (Throwable ignored) {
            return null;
        }
    }
}

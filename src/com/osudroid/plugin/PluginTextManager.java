package com.osudroid.plugin;

import android.util.SparseArray;

import org.anddev.andengine.entity.Entity;
import org.anddev.andengine.entity.text.ChangeableText;
import org.anddev.andengine.opengl.font.Font;

import ru.nsu.ccfit.zuev.osu.ResourceManager;

/**
 * Manages text elements created by Lua plugins.
 *
 * <p>AndEngine fonts are immutable, so a requested size is mapped to the
 * closest bundled font; changing the size rebuilds the entity in place while
 * preserving position, colour, alpha and visibility.</p>
 *
 * <p>Alignment is implemented here by measuring the rendered text and moving
 * the entity relative to the anchor passed to {@code createText}/{@code moveText}.
 * Outline is drawn with four offset copies behind the text, so it works with
 * every bundled font and never needs a stroke font.</p>
 */
public final class PluginTextManager {

    private static final int MAX_TEXT_LENGTH = 256;
    private static final SparseArray<ChangeableText> textViews = new SparseArray<>();
    private static final SparseArray<String> textValues = new SparseArray<>();
    private static final SparseArray<Font> textFonts = new SparseArray<>();
    private static final SparseArray<float[]> textAnchors = new SparseArray<>();
    private static final SparseArray<String> textAlignments = new SparseArray<>();
    private static final SparseArray<ChangeableText[]> textOutlines = new SparseArray<>();
    private static final SparseArray<float[]> outlineSettings = new SparseArray<>();
    private static int nextHandle = 1;
    private static Entity pluginLayer;
    private static Font defaultFont;

    private PluginTextManager() {}

    public static void init(Entity fgScene) {
        pluginLayer = new Entity();
        fgScene.attachChild(pluginLayer);
        defaultFont = ResourceManager.getInstance().getFont("smallFont");
    }

    private static Font fontForSize(float sizeSp) {
        ResourceManager resources = ResourceManager.getInstance();
        if (sizeSp > 26f) {
            Font font = resources.getFont("font");
            return font != null ? font : defaultFont;
        }
        if (sizeSp > 22f) {
            Font font = resources.getFont("middleFont");
            return font != null ? font : defaultFont;
        }
        Font font = resources.getFont("smallFont");
        return font != null ? font : defaultFont;
    }

    public static int createText(String text, float x, float y, float sizeSp,
                                  float r, float g, float b, float a) {
        Font font = fontForSize(sizeSp);
        if (pluginLayer == null || font == null) {
            return -1;
        }

        int handle = nextHandle++;
        String value = clampText(text);

        ChangeableText ct = new ChangeableText(x, y, font, value, MAX_TEXT_LENGTH);
        ct.setColor(r, g, b, a);

        pluginLayer.attachChild(ct);
        textViews.put(handle, ct);
        textValues.put(handle, value);
        textFonts.put(handle, font);
        textAnchors.put(handle, new float[]{x, y});
        textAlignments.put(handle, "left-top");
        return handle;
    }

    public static void updateText(int handle, String newText) {
        ChangeableText ct = textViews.get(handle);
        if (ct != null) {
            String value = clampText(newText);
            ct.setText(value);
            textValues.put(handle, value);
            applyLayout(handle);
        }
    }

    public static void moveText(int handle, float x, float y) {
        ChangeableText ct = textViews.get(handle);
        if (ct != null) {
            textAnchors.put(handle, new float[]{x, y});
            applyLayout(handle);
        }
    }

    public static float getTextWidth(int handle) {
        ChangeableText ct = textViews.get(handle);
        return ct != null ? ct.getWidthScaled() : 0f;
    }

    public static float getTextHeight(int handle) {
        ChangeableText ct = textViews.get(handle);
        return ct != null ? ct.getHeightScaled() : 0f;
    }

    public static void setTextColor(int handle, float r, float g, float b, float a) {
        ChangeableText ct = textViews.get(handle);
        if (ct != null) {
            ct.setColor(r, g, b, a);
        }
    }

    public static void setTextSize(int handle, float sizeSp) {
        ChangeableText old = textViews.get(handle);
        String value = textValues.get(handle);
        if (old == null || value == null || pluginLayer == null) {
            return;
        }

        Font font = fontForSize(sizeSp);
        if (font == null || textFonts.get(handle) == font) {
            return;
        }

        ChangeableText replacement = new ChangeableText(
            old.getX(), old.getY(), font, value, MAX_TEXT_LENGTH
        );
        replacement.setColor(old.getRed(), old.getGreen(), old.getBlue(), old.getAlpha());
        replacement.setVisible(old.isVisible());
        replacement.setRotation(old.getRotation());
        replacement.setScale(old.getScaleX(), old.getScaleY());

        if (old.hasParent()) {
            old.detachSelf();
        }
        pluginLayer.attachChild(replacement);
        textViews.put(handle, replacement);
        textFonts.put(handle, font);

        rebuildOutline(handle);
        applyLayout(handle);
    }

    public static void setTextOutline(int handle, float r, float g, float b, float a,
                                       float thicknessPx) {
        ChangeableText ct = textViews.get(handle);
        if (ct == null) {
            return;
        }

        float thickness = Math.max(0f, Math.min(6f, thicknessPx));
        if (thickness <= 0f) {
            clearOutline(handle);
            return;
        }

        outlineSettings.put(handle, new float[]{r, g, b, a, thickness});
        rebuildOutline(handle);
        applyLayout(handle);
    }

    public static void setTextAlignment(int handle, String alignment) {
        ChangeableText ct = textViews.get(handle);
        if (ct == null) {
            return;
        }
        textAlignments.put(handle, normalizeAlignment(alignment));
        applyLayout(handle);
    }

    public static void setTextAlpha(int handle, float alpha) {
        ChangeableText ct = textViews.get(handle);
        if (ct != null) {
            ct.setAlpha(alpha);
            ChangeableText[] outlines = textOutlines.get(handle);
            if (outlines != null) {
                for (ChangeableText outline : outlines) {
                    outline.setAlpha(alpha);
                }
            }
        }
    }

    public static void setTextVisible(int handle, boolean visible) {
        ChangeableText ct = textViews.get(handle);
        if (ct != null) {
            ct.setVisible(visible);
            ChangeableText[] outlines = textOutlines.get(handle);
            if (outlines != null) {
                for (ChangeableText outline : outlines) {
                    outline.setVisible(visible);
                }
            }
        }
    }

    public static void setTextRotation(int handle, float degrees) {
        ChangeableText ct = textViews.get(handle);
        if (ct != null) {
            ct.setRotation(degrees);
            ChangeableText[] outlines = textOutlines.get(handle);
            if (outlines != null) {
                for (ChangeableText outline : outlines) {
                    outline.setRotation(degrees);
                }
            }
        }
    }

    public static void setTextScale(int handle, float scale) {
        ChangeableText ct = textViews.get(handle);
        if (ct != null) {
            float value = Math.max(0f, Math.min(20f, scale));
            ct.setScale(value);
            ChangeableText[] outlines = textOutlines.get(handle);
            if (outlines != null) {
                for (ChangeableText outline : outlines) {
                    outline.setScale(value);
                }
            }
            applyLayout(handle);
        }
    }

    public static void setTextZIndex(int handle, int index) {
        ChangeableText ct = textViews.get(handle);
        if (ct == null || pluginLayer == null || !ct.hasParent()) {
            return;
        }
        ChangeableText[] outlines = textOutlines.get(handle);
        pluginLayer.detachChild(ct);
        if (outlines != null) {
            for (ChangeableText outline : outlines) {
                if (outline.hasParent()) {
                    outline.detachSelf();
                }
            }
        }

        int target = Math.max(0, Math.min(index, pluginLayer.getChildCount()));
        // Insert the outline slices first, then the text, so the text stays on
        // top of its own outline while keeping the requested z-order.
        if (outlines != null) {
            for (ChangeableText outline : outlines) {
                pluginLayer.attachChild(outline, target);
            }
        }
        pluginLayer.attachChild(ct, Math.min(target + (outlines != null ? outlines.length : 0),
            pluginLayer.getChildCount()));
    }

    public static void destroyText(int handle) {
        clearOutline(handle);
        ChangeableText ct = textViews.get(handle);
        if (ct != null) {
            if (ct.hasParent()) {
                ct.detachSelf();
            }
            textViews.remove(handle);
        }
        textValues.remove(handle);
        textFonts.remove(handle);
        textAnchors.remove(handle);
        textAlignments.remove(handle);
        outlineSettings.remove(handle);
    }

    public static void destroyAll() {
        for (int i = textViews.size() - 1; i >= 0; i--) {
            ChangeableText text = textViews.valueAt(i);
            if (text.hasParent()) {
                text.detachSelf();
            }
        }
        for (int i = textOutlines.size() - 1; i >= 0; i--) {
            ChangeableText[] outlines = textOutlines.valueAt(i);
            for (ChangeableText outline : outlines) {
                if (outline.hasParent()) {
                    outline.detachSelf();
                }
            }
        }
        textViews.clear();
        textValues.clear();
        textFonts.clear();
        textAnchors.clear();
        textAlignments.clear();
        textOutlines.clear();
        outlineSettings.clear();
    }

    public static void destroy() {
        destroyAll();
        pluginLayer = null;
        defaultFont = null;
    }

    // === Layout helpers ===

    private static void applyLayout(int handle) {
        ChangeableText ct = textViews.get(handle);
        if (ct == null) {
            return;
        }

        float[] anchor = textAnchors.get(handle);
        if (anchor == null) {
            anchor = new float[]{ct.getX(), ct.getY()};
            textAnchors.put(handle, anchor);
        }

        String alignment = normalizeAlignment(textAlignments.get(handle));
        float width = ct.getWidthScaled();
        float height = ct.getHeightScaled();

        float x = anchor[0];
        float y = anchor[1];

        if (alignment.contains("center")) {
            x -= width / 2f;
        } else if (alignment.contains("right")) {
            x -= width;
        }

        if (alignment.contains("middle")) {
            y -= height / 2f;
        } else if (alignment.contains("bottom")) {
            y -= height;
        }

        ct.setPosition(x, y);

        float[] outline = outlineSettings.get(handle);
        ChangeableText[] shadows = textOutlines.get(handle);
        if (outline != null && shadows != null) {
            float thickness = outline[4];
            float[] dx = {-thickness, thickness, 0, 0};
            float[] dy = {0, 0, -thickness, thickness};
            for (int i = 0; i < shadows.length; i++) {
                shadows[i].setPosition(x + dx[i], y + dy[i]);
            }
        }
    }

    private static void rebuildOutline(int handle) {
        clearOutline(handle);

        ChangeableText ct = textViews.get(handle);
        String value = textValues.get(handle);
        Font font = textFonts.get(handle);
        float[] settings = outlineSettings.get(handle);
        if (ct == null || value == null || font == null || settings == null || pluginLayer == null) {
            return;
        }

        ChangeableText[] shadows = new ChangeableText[4];
        int insertIndex = ct.hasParent()
            ? pluginLayer.getChildIndex(ct)
            : pluginLayer.getChildCount();

        for (int i = 0; i < shadows.length; i++) {
            ChangeableText shadow = new ChangeableText(
                ct.getX(), ct.getY(), font, value, MAX_TEXT_LENGTH
            );
            shadow.setColor(settings[0], settings[1], settings[2], settings[3]);
            shadow.setAlpha(ct.getAlpha());
            shadow.setVisible(ct.isVisible());
            shadow.setRotation(ct.getRotation());
            shadow.setScale(ct.getScaleX(), ct.getScaleY());
            pluginLayer.attachChild(shadow, insertIndex + i);
            shadows[i] = shadow;
        }

        textOutlines.put(handle, shadows);
    }

    private static void clearOutline(int handle) {
        ChangeableText[] shadows = textOutlines.get(handle);
        if (shadows != null) {
            for (ChangeableText shadow : shadows) {
                if (shadow.hasParent()) {
                    shadow.detachSelf();
                }
            }
        }
        textOutlines.remove(handle);
    }

    private static String normalizeAlignment(String alignment) {
        if (alignment == null) {
            return "left-top";
        }
        String value = alignment.toLowerCase(java.util.Locale.US).trim();
        boolean hasHorizontal = value.contains("left") || value.contains("center") || value.contains("right");
        boolean hasVertical = value.contains("top") || value.contains("middle") || value.contains("bottom");
        if (!hasHorizontal && !hasVertical) {
            return "left-top";
        }
        String horizontal = value.contains("center") ? "center"
            : value.contains("right") ? "right" : "left";
        String vertical = value.contains("middle") ? "middle"
            : value.contains("bottom") ? "bottom" : "top";
        return horizontal + "-" + vertical;
    }

    private static String clampText(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > MAX_TEXT_LENGTH ? text.substring(0, MAX_TEXT_LENGTH) : text;
    }
}

package com.osudroid.plugin;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.util.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.nsu.ccfit.zuev.osu.ResourceManager;

/**
 * Loads PNG/JPEG/WebP images from a plugin's own data directory.
 *
 * <p>Textures are registered with the game's ResourceManager under a reserved
 * key, so Lua can pass that key straight to {@code addSprite}. The name is
 * opaque and cannot collide with game or skin textures. Only regular files
 * inside the plugin sandbox are accepted; there is no API to load arbitrary
 * paths.</p>
 */
public final class PluginTextureManager {

    private static final String TAG = "PluginTextureManager";
    private static final String KEY_PREFIX = "plugintex:";
    private static final int MAX_TEXTURES_PER_PLUGIN = 64;
    private static final long MAX_TEXTURE_BYTES = 8L * 1024 * 1024;

    private static final Map<String, TextureInfo> textures = new HashMap<>();
    private static int nextKey = 1;

    private PluginTextureManager() {}

    private static final class TextureInfo {
        final String key;
        final String pluginName;
        final String filename;

        TextureInfo(String key, String pluginName, String filename) {
            this.key = key;
            this.pluginName = pluginName;
            this.filename = filename;
        }
    }

    /**
     * Loads a texture and returns its opaque key, or null when the file is
     * missing, outside the sandbox, too large, not an image, or failed to load.
     */
    public static synchronized String loadPluginTexture(Context context, String pluginName,
                                                        String filename) {
        if (context == null || pluginName == null || filename == null) {
            return null;
        }

        String normalized = filename.trim();
        String lower = normalized.toLowerCase(Locale.US);
        if (!(lower.endsWith(".png") || lower.endsWith(".jpg")
                || lower.endsWith(".jpeg") || lower.endsWith(".webp"))) {
            Log.w(TAG, "Rejected non-image plugin texture: " + filename);
            return null;
        }

        File file = PluginFileIO.getReadableFile(context, pluginName, normalized);
        if (file == null || file.length() == 0 || file.length() > MAX_TEXTURE_BYTES) {
            Log.w(TAG, "Rejected plugin texture (missing or too large): " + filename);
            return null;
        }

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                || bounds.outWidth > 4096 || bounds.outHeight > 4096) {
            Log.w(TAG, "Rejected plugin texture (invalid dimensions): " + filename);
            return null;
        }

        for (TextureInfo info : textures.values()) {
            if (info.pluginName.equals(pluginName) && info.filename.equals(normalized)) {
                return info.key;
            }
        }

        int count = 0;
        for (TextureInfo info : textures.values()) {
            if (info.pluginName.equals(pluginName)) {
                count++;
            }
        }
        if (count >= MAX_TEXTURES_PER_PLUGIN) {
            Log.w(TAG, "Plugin " + pluginName + " exceeded texture limit");
            return null;
        }

        String key = KEY_PREFIX + nextKey++;
        try {
            if (ResourceManager.getInstance().loadHighQualityFile(key, file) == null) {
                Log.w(TAG, "Could not decode plugin texture: " + filename);
                return null;
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to load plugin texture " + filename, e);
            return null;
        }

        textures.put(key, new TextureInfo(key, pluginName, normalized));
        return key;
    }

    /** Unloads one texture previously returned by {@link #loadPluginTexture}. */
    public static synchronized boolean unloadPluginTexture(String key) {
        TextureInfo info = key != null ? textures.remove(key) : null;
        if (info == null) {
            return false;
        }
        try {
            ResourceManager.getInstance().unloadTexture(info.key);
        } catch (Exception e) {
            Log.w(TAG, "Failed to unload plugin texture " + info.key, e);
        }
        return true;
    }

    public static synchronized boolean isPluginTextureLoaded(String key) {
        return key != null && textures.containsKey(key)
            && ResourceManager.getInstance().isTextureLoaded(key);
    }

    /** Unloads every texture belonging to one plugin (called on unload/reload). */
    public static synchronized void unloadAllForPlugin(String pluginName) {
        List<TextureInfo> toRemove = new ArrayList<>();
        for (TextureInfo info : textures.values()) {
            if (info.pluginName.equals(pluginName)) {
                toRemove.add(info);
            }
        }
        for (TextureInfo info : toRemove) {
            textures.remove(info.key);
            try {
                ResourceManager.getInstance().unloadTexture(info.key);
            } catch (Exception e) {
                Log.w(TAG, "Failed to unload plugin texture " + info.key, e);
            }
        }
    }

    /** Unloads every plugin texture. Called when gameplay is destroyed. */
    public static synchronized void destroyAll() {
        for (TextureInfo info : textures.values()) {
            try {
                ResourceManager.getInstance().unloadTexture(info.key);
            } catch (Exception e) {
                Log.w(TAG, "Failed to unload plugin texture " + info.key, e);
            }
        }
        textures.clear();
    }
}

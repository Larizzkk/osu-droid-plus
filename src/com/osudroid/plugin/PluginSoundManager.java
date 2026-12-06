package com.osudroid.plugin;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.nsu.ccfit.zuev.audio.BassSoundProvider;

/**
 * Sandboxed custom sound playback for plugins.
 *
 * <p>Sounds are read only from the plugin's own data directory and cached per
 * plugin. This is playback only; plugins cannot change game audio, timing or
 * scoring through it.</p>
 */
public final class PluginSoundManager {

    private static final String TAG = "PluginSoundManager";
    private static final int MAX_SOUNDS_PER_PLUGIN = 16;
    private static final long MAX_SOUND_BYTES = 8L * 1024 * 1024;

    private static final Map<String, SoundInfo> sounds = new HashMap<>();

    private PluginSoundManager() {}

    private static final class SoundInfo {
        final String pluginName;
        final String filename;
        final BassSoundProvider provider;

        SoundInfo(String pluginName, String filename, BassSoundProvider provider) {
            this.pluginName = pluginName;
            this.filename = filename;
            this.provider = provider;
        }
    }

    /**
     * Plays a sound from the plugin's data directory. Returns true when the
     * sound was loaded and playback started.
     */
    public static synchronized boolean playPluginSound(Context context, String pluginName,
                                                      String filename) {
        if (context == null || pluginName == null || filename == null) {
            return false;
        }

        String normalized = filename.trim();
        String lower = normalized.toLowerCase(Locale.US);
        if (!(lower.endsWith(".wav") || lower.endsWith(".ogg")
                || lower.endsWith(".mp3"))) {
            Log.w(TAG, "Rejected non-audio plugin sound: " + filename);
            return false;
        }

        String cacheKey = pluginName + "\n" + normalized;
        SoundInfo info = sounds.get(cacheKey);

        if (info == null) {
            File file = PluginFileIO.getReadableFile(context, pluginName, normalized);
            if (file == null || file.length() == 0 || file.length() > MAX_SOUND_BYTES) {
                Log.w(TAG, "Rejected plugin sound (missing or too large): " + filename);
                return false;
            }

            int count = 0;
            for (SoundInfo existing : sounds.values()) {
                if (existing.pluginName.equals(pluginName)) {
                    count++;
                }
            }
            if (count >= MAX_SOUNDS_PER_PLUGIN) {
                Log.w(TAG, "Plugin " + pluginName + " exceeded sound limit");
                return false;
            }

            BassSoundProvider provider = new BassSoundProvider();
            try {
                if (!provider.prepare(file.getPath())) {
                    provider.free();
                    return false;
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to load plugin sound " + filename, e);
                provider.free();
                return false;
            }
            info = new SoundInfo(pluginName, normalized, provider);
            sounds.put(cacheKey, info);
        }

        try {
            info.provider.play();
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Failed to play plugin sound " + filename, e);
            return false;
        }
    }

    public static synchronized void unloadAllForPlugin(String pluginName) {
        List<String> toRemove = new ArrayList<>();
        for (Map.Entry<String, SoundInfo> entry : sounds.entrySet()) {
            if (entry.getValue().pluginName.equals(pluginName)) {
                toRemove.add(entry.getKey());
            }
        }
        for (String key : toRemove) {
            free(sounds.remove(key));
        }
    }

    public static synchronized void destroyAll() {
        for (SoundInfo info : sounds.values()) {
            free(info);
        }
        sounds.clear();
    }

    private static void free(SoundInfo info) {
        if (info == null) {
            return;
        }
        try {
            info.provider.stop();
            info.provider.free();
        } catch (Exception e) {
            Log.w(TAG, "Failed to free plugin sound " + info.filename, e);
        }
    }
}

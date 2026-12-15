package com.osudroid.plugin;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import ru.nsu.ccfit.zuev.osu.Config;
import ru.nsu.ccfit.zuev.osu.game.GameScene;

/**
 * Native version of the tosu counter "veadotube-integration by Malteser,
 * WhatTheHai and Bubbleman".
 *
 * It opens a WebSocket to veadotube mini (default ws://127.0.0.1:8085) and
 * changes the avatar state like the original counter: a shocked state when the
 * combo breaks, a celebration state when the map ends with a full combo and
 * the default state otherwise.
 */
public final class VeadotubeClient {

    private static final String TAG = "VeadotubeClient";

    private static final String DEFAULT_STATE = "BLEM";
    private static final String SHOCKED_STATE = "BUBAN";
    private static final String CELEBRATION_STATE = "BLEM-PRIME";

    private static OkHttpClient client;
    private static WebSocket socket;
    private static Handler handler;

    private static int lastCombo = 0;
    private static boolean celebrationSent = false;

    private VeadotubeClient() {}

    public static void start() {
        int port = 0;
        try {
            port = Integer.parseInt(Config.getString("veadotubePort", "0").trim());
        } catch (NumberFormatException ignored) {
            // Empty or invalid value means the integration is off.
        }

        if (port <= 0) {
            return;
        }

        if (client == null) {
            client = new OkHttpClient.Builder()
                .connectTimeout(3, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build();
        }

        if (handler == null) {
            handler = new Handler(Looper.getMainLooper());
        }

        if (socket != null) {
            socket.close(1000, null);
            socket = null;
        }

        lastCombo = 0;
        celebrationSent = false;

        Request request = new Request.Builder()
            .url("ws://127.0.0.1:" + port + "/?n=osudroid")
            .build();

        socket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket webSocket, Response response) {
                sendState(DEFAULT_STATE);
            }

            @Override
            public void onFailure(WebSocket webSocket, Throwable t, @Nullable Response response) {
                Log.w(TAG, "veadotube is not available: " + t.getMessage());
            }
        });
    }

    public static void stop() {
        if (socket != null) {
            sendState(DEFAULT_STATE);
            socket.close(1000, null);
            socket = null;
        }
    }

    private static void sendState(String state) {
        WebSocket current = socket;
        if (current == null) {
            return;
        }

        String payload = "nodes: {\"event\":\"payload\",\"type\":\"stateEvents\","
            + "\"id\":\"mini\",\"payload\":{\"event\":\"set\",\"state\":\"" + state + "\"}}";

        current.send(payload);
    }

    /** Called every gameplay frame by the veadotube HUD element. */
    public static void update(GameScene game) {
        if (socket == null || game == null) {
            return;
        }

        var stat = game.stat;
        int combo = stat.getCombo();
        int misses = stat.getMisses();
        int sliderBreaks = stat.getSliderBreaks();

        if (combo < lastCombo && (misses > 0 || sliderBreaks > 0)) {
            sendState(SHOCKED_STATE);
            restoreLater(1500);
        }

        lastCombo = combo;

        double duration = game.getPlayableBeatmap() != null ? game.getPlayableBeatmap().getDuration() : 0;
        double elapsed = game.getElapsedTime() * 1000.0;

        if (!celebrationSent && duration > 0 && elapsed >= duration - 250) {
            if (misses == 0 && sliderBreaks == 0) {
                sendState(CELEBRATION_STATE);
                celebrationSent = true;
                restoreLater(4000);
            }
        }
    }

    private static void restoreLater(long delayMs) {
        if (handler == null) {
            return;
        }

        handler.postDelayed(() -> sendState(DEFAULT_STATE), delayMs);
    }
}

package com.osudroid.plugin;

import android.util.Log;

import androidx.annotation.Nullable;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import ru.nsu.ccfit.zuev.osu.Config;

/**
 * Twitch chat "now playing" bot, the native version of the tosu counter
 * "twitch np bot by cyperdark".
 *
 * It connects to the Twitch IRC WebSocket with the token from
 * Settings -> Plugins, joins the configured channel and answers "!np" with
 * the current beatmap, mods, accuracy and PP from {@link GameState}.
 * Nothing is sent anywhere except the answers to "!np".
 */
public final class TwitchNpBot {

    private static final String TAG = "TwitchNpBot";
    private static final String URL = "wss://irc-ws.chat.twitch.tv:443";

    private static OkHttpClient client;
    private static WebSocket socket;
    private static boolean running = false;
    private static boolean reconnect = true;

    private TwitchNpBot() {}

    public static void start() {
        String token = Config.getString("twitchNpToken", "").trim();
        String channel = Config.getString("twitchNpChannel", "").trim().toLowerCase();

        if (token.isEmpty() || channel.isEmpty()) {
            return;
        }

        if (token.startsWith("oauth:")) {
            token = token.substring("oauth:".length());
        }

        running = true;
        reconnect = true;

        if (socket != null) {
            socket.close(1000, null);
            socket = null;
        }

        connect(token, channel);
    }

    public static void stop() {
        running = false;
        reconnect = false;
        if (socket != null) {
            socket.close(1000, null);
            socket = null;
        }
    }

    public static boolean isRunning() {
        return running;
    }

    private static void connect(String token, String channel) {
        if (client == null) {
            client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build();
        }

        Request request = new Request.Builder().url(URL).build();

        socket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket webSocket, Response response) {
                webSocket.send("PASS oauth:" + token);
                webSocket.send("NICK " + channel);
                webSocket.send("JOIN #" + channel);
                webSocket.send("CAP REQ :twitch.tv/tags twitch.tv/commands");
            }

            @Override
            public void onMessage(WebSocket webSocket, String text) {
                for (String line : text.split("\r\n")) {
                    handleLine(webSocket, line);
                }
            }

            @Override
            public void onFailure(WebSocket webSocket, Throwable t, @Nullable Response response) {
                Log.w(TAG, "Connection failed: " + t.getMessage());
                scheduleReconnect(token, channel);
            }

            @Override
            public void onClosed(WebSocket webSocket, int code, String reason) {
                if (reconnect) {
                    scheduleReconnect(token, channel);
                }
            }
        });
    }

    private static void scheduleReconnect(String token, String channel) {
        if (!reconnect || !running) {
            return;
        }

        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (reconnect && running) {
                connect(token, channel);
            }
        }, 5000);
    }

    private static void handleLine(WebSocket webSocket, String line) {
        if (line.startsWith("PING")) {
            webSocket.send("PONG :tmi.twitch.tv");
            return;
        }

        int privmsg = line.indexOf("PRIVMSG ");
        if (privmsg < 0) {
            return;
        }

        int colon = line.indexOf(':', privmsg);
        if (colon < 0) {
            return;
        }

        String message = line.substring(colon + 1).trim();
        String channel = line.substring(privmsg + 8, colon).trim();

        if (message.equalsIgnoreCase("!np")) {
            webSocket.send("PRIVMSG " + channel + " :" + nowPlaying());
        }
    }

    /** One line with the current map and play state. */
    public static String nowPlaying() {
        String title = GameState.getBeatmapName();
        String artist = GameState.getBeatmapArtist();

        if (title == null || title.isEmpty()) {
            title = "no map";
        }

        StringBuilder builder = new StringBuilder();
        builder.append("Now playing: ").append(artist.isEmpty() ? "" : artist + " - ").append(title);

        String difficulty = GameState.getBeatmapDifficulty();
        if (difficulty != null && !difficulty.isEmpty()) {
            builder.append(" [").append(difficulty).append(']');
        }

        String mods = GameState.getActiveMods();
        if (mods != null && !mods.isEmpty()) {
            builder.append(" +").append(mods);
        }

        if (GameState.getStarRating() > 0) {
            builder.append(String.format(java.util.Locale.US, " | %.2f*", GameState.getStarRating()));
        }

        if (GameState.getObjectCount() > 0) {
            builder.append(String.format(java.util.Locale.US, " | %.2f%%", GameState.getAccuracy() * 100f));
        }

        if (GameState.getPP() > 0) {
            builder.append(String.format(java.util.Locale.US, " | %.0fpp", GameState.getPP()));
        }

        return builder.toString();
    }
}

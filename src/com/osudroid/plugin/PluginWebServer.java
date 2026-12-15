package com.osudroid.plugin;

import android.content.Context;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoHTTPD.IHTTPSession;
import fi.iki.elonen.NanoWSD;
import fi.iki.elonen.NanoWSD.WebSocket;
import fi.iki.elonen.NanoWSD.WebSocketFrame;

/**
 * Local tosu-compatible data server for browser overlays.
 *
 * <p>It mirrors the tosu overlay host on the phone: counters are plain folders
 * served at {@code /<name>/}, the game state is streamed as tosu v2 JSON over
 * WebSocket, and the dashboard can install/delete counters and edit their
 * settings. Counter settings follow the tosu Settings API
 * ({@code /api/counters/settings/<name>} plus the {@code /websocket/commands}
 * channel). No game mutation endpoint exists.</p>
 *
 * <p>Endpoints:</p>
 * <ul>
 *   <li>{@code /} dashboard</li>
 *   <li>{@code /<counter>/} counter files, tosu layout</li>
 *   <li>{@code /overlay/<name>/} same files, legacy droid+ layout</li>
 *   <li>{@code /json/v2} and {@code /api/v2/state} current JSON</li>
 *   <li>{@code /websocket/v2}, {@code /websocket/v2/precise}, {@code /ws},
 *       {@code /websocket/commands}</li>
 *   <li>{@code /api/counters/search/<query>}, {@code /api/counters/download},
 *       {@code /api/counters/delete/<name>}, {@code /api/counters/settings/<name>}</li>
 *   <li>{@code /api/v2/plugins}, {@code /api/v2/overlays}</li>
 * </ul>
 */
public final class PluginWebServer {

    public static final int PORT = 24050;
    private static final String TAG = "PluginWebServer";
    private static final int MAX_STATIC_BYTES = 16 * 1024 * 1024;
    private static final int MAX_SETTINGS_BODY_BYTES = 256 * 1024;
    private static final String TOSU_SHIM_ID = "osudroid-tosu-shim";

    private static PluginWebServer instance;

    private final PluginCounterStore counters;
    private final NanoWSD server;
    private final ScheduledExecutorService ticker;
    private final CopyOnWriteArrayList<ClientSocket> clients = new CopyOnWriteArrayList<>();

    private PluginWebServer(Context context, File... roots) {
        this.counters = new PluginCounterStore(context, roots);
        this.server = new NanoWSD(PORT) {
            @Override
            public Response serve(IHTTPSession session) {
                return handleRequest(session);
            }

            @Override
            protected WebSocket openWebSocket(IHTTPSession handshake) {
                String uri = handshake.getUri();
                if (!"/websocket/v2".equals(uri)
                        && !"/websocket/v2/precise".equals(uri)
                        && !"/websocket/commands".equals(uri)
                        && !"/ws".equals(uri)) {
                    return null;
                }

                String overlay = "";
                Map<String, String> params = handshake.getParms();
                if (params != null && params.get("l") != null) {
                    overlay = params.get("l");
                }

                return new ClientSocket(handshake, uri, overlay);
            }
        };
        this.ticker = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "PluginWebServer");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Starts the server once; safe to call on every plugin reload. */
    public static synchronized void ensureStarted(Context context, File... roots) {
        if (instance != null) {
            return;
        }
        try {
            List<File> validRoots = new ArrayList<>();
            if (roots != null) {
                for (File root : roots) {
                    if (root != null) {
                        validRoots.add(root);
                    }
                }
            }
            // Counters are installed into the user-visible folder first.
            Collections.reverse(validRoots);
            PluginWebServer created = new PluginWebServer(
                    context.getApplicationContext(),
                    validRoots.toArray(new File[0])
            );
            created.server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, true);
            created.ticker.scheduleAtFixedRate(created::broadcast, 0, 100, TimeUnit.MILLISECONDS);
            instance = created;
            Log.i(TAG, "Overlay server listening on http://0.0.0.0:" + PORT);
        } catch (Exception e) {
            Log.e(TAG, "Could not start overlay server on port " + PORT, e);
        }
    }

    public static synchronized void stop() {
        if (instance == null) {
            return;
        }
        instance.ticker.shutdownNow();
        for (ClientSocket client : instance.clients) {
            try {
                client.close(NanoWSD.WebSocketFrame.CloseCode.NormalClosure, "Server stopping", false);
            } catch (IOException ignored) {
            }
        }
        instance.clients.clear();
        instance.server.stop();
        instance = null;
    }

    /** Returns the local counter store, or null when the server is not running. */
    public static PluginCounterStore getCounterStore() {
        return instance == null ? null : instance.counters;
    }

    //region WebSocket clients

    private final class ClientSocket extends WebSocket {

        final String path;
        final String overlayName;
        volatile List<String> filters = Collections.emptyList();

        ClientSocket(IHTTPSession handshake, String path, String overlayName) {
            super(handshake);
            this.path = path;
            this.overlayName = overlayName == null ? "" : overlayName;
        }

        @Override
        protected void onOpen() {
            clients.add(this);
            if (!"/websocket/commands".equals(path)) {
                sendSnapshot(this);
            }
        }

        @Override
        protected void onClose(WebSocketFrame.CloseCode code, String reason, boolean initiatedByRemote) {
            clients.remove(this);
        }

        @Override
        protected void onMessage(WebSocketFrame message) {
            handleCommand(this, message.getTextPayload());
        }

        @Override
        protected void onPong(WebSocketFrame pong) {
        }

        @Override
        protected void onException(IOException exception) {
            clients.remove(this);
        }

        void sendText(String text) {
            try {
                if (isOpen()) {
                    send(text);
                } else {
                    clients.remove(this);
                }
            } catch (IOException e) {
                clients.remove(this);
            }
        }
    }

    private void broadcast() {
        if (clients.isEmpty()) {
            return;
        }
        try {
            String payload = snapshot().toString();
            for (ClientSocket client : clients) {
                if ("/websocket/commands".equals(client.path)) {
                    continue;
                }
                String filtered = client.filters.isEmpty()
                        ? payload
                        : applyFilters(snapshot(), client.filters).toString();
                client.sendText(filtered);
            }
        } catch (Exception e) {
            Log.w(TAG, "Snapshot failed: " + e.getMessage());
        }
    }

    private void sendSnapshot(ClientSocket client) {
        String payload = client.filters.isEmpty()
                ? snapshot().toString()
                : applyFilters(snapshot(), client.filters).toString();
        client.sendText(payload);
    }

    /**
     * Tosu command channel. Protocol:
     * {@code command:overlayName[:payload]}.
     */
    private void handleCommand(ClientSocket socket, String data) {
        if (data == null) {
            return;
        }
        int first = data.indexOf(':');
        if (first < 0) {
            return;
        }
        int second = data.indexOf(':', first + 1);

        String command = data.substring(0, first);
        String overlayName = second < 0
                ? urlDecode(data.substring(first + 1))
                : urlDecode(data.substring(first + 1, second));
        String payload = second < 0 ? "" : data.substring(second + 1);

        JsonElement message = null;
        boolean reply = true;

        switch (command) {
            case "getOverlays":
            case "getCounters": {
                if (!"__ingame__".equals(socket.overlayName) || !overlayName.equals(socket.overlayName)) {
                    message = error("Wrong overlay");
                    break;
                }
                message = counterListJson();
                break;
            }
            case "getSettings": {
                if (!overlayName.equals(socket.overlayName)) {
                    message = error("Wrong overlay");
                    break;
                }
                message = counters.readSettingsValues(overlayName);
                break;
            }
            case "updateSettings": {
                try {
                    message = JsonParser.parseString(payload);
                } catch (Exception e) {
                    message = error("Broken json");
                }
                break;
            }
            case "saveSettings": {
                try {
                    JsonElement parsed = JsonParser.parseString(payload);
                    if (!parsed.isJsonArray()) {
                        message = error("Broken json");
                        break;
                    }
                    String error = counters.saveSettings(socket.overlayName, parsed.getAsJsonArray());
                    if (error != null) {
                        message = error(error);
                        break;
                    }
                    broadcastToOverlay(socket.overlayName,
                            "updateSettings:" + socket.overlayName + ":" + payload);
                    reply = false;
                } catch (Exception e) {
                    message = error("Broken json");
                }
                break;
            }
            case "applyFilters": {
                String jsonText = payload.startsWith("[") ? payload : data.substring(first + 1);
                try {
                    JsonElement parsed = JsonParser.parseString(jsonText);
                    if (!parsed.isJsonArray()) {
                        message = error("Filters must be an array");
                        break;
                    }
                    List<String> filters = new ArrayList<>();
                    for (JsonElement item : parsed.getAsJsonArray()) {
                        if (item.isJsonPrimitive()) {
                            filters.add(item.getAsString());
                        }
                    }
                    socket.filters = filters;
                    reply = false;
                } catch (Exception e) {
                    message = error("Broken json");
                }
                break;
            }
            default:
                reply = false;
                break;
        }

        if (!reply) {
            return;
        }

        JsonObject response = new JsonObject();
        response.addProperty("command", command);
        response.add("message", message == null ? new JsonObject() : message);
        socket.sendText(response.toString());
    }

    private void broadcastToOverlay(String overlayName, String raw) {
        for (ClientSocket client : clients) {
            if (overlayName.equals(client.overlayName)) {
                client.sendText(raw);
            }
        }
    }

    private static JsonElement error(String text) {
        JsonObject object = new JsonObject();
        object.addProperty("error", text);
        return object;
    }

    /**
     * Keeps only the requested dot-paths of the snapshot, like tosu filters.
     */
    private JsonObject applyFilters(JsonObject source, List<String> filters) {
        JsonObject result = new JsonObject();
        for (String filter : filters) {
            if (filter == null || filter.isEmpty()) {
                continue;
            }
            copyPath(source, result, filter.split("\\."), 0);
        }
        return result;
    }

    private void copyPath(JsonObject source, JsonObject target, String[] path, int index) {
        String key = path[index];
        JsonElement value = source.get(key);
        if (value == null) {
            return;
        }
        if (index == path.length - 1) {
            target.add(key, value);
            return;
        }
        if (!value.isJsonObject()) {
            return;
        }
        JsonObject child = target.getAsJsonObject(key);
        if (child == null) {
            child = new JsonObject();
            target.add(key, child);
        }
        copyPath(value.getAsJsonObject(), child, path, index + 1);
    }

    //endregion

    //region Snapshot (tosu v2 schema)

    private JsonObject snapshot() {
        JsonObject root = new JsonObject();

        boolean playing = GameState.isPlaying();
        boolean paused = GameState.isPaused();
        int stateNumber = paused ? 5 : (playing ? 2 : 0);
        String stateName = paused ? "Paused" : (playing ? "Play" : "Menu");

        JsonObject state = new JsonObject();
        state.addProperty("number", stateNumber);
        state.addProperty("name", stateName);
        root.add("state", state);

        JsonObject session = new JsonObject();
        session.addProperty("playTime", Math.round(GameState.getElapsedTime() * 1000f));
        session.addProperty("playCount", 0);
        root.add("session", session);

        root.add("settings", settingsJson());

        JsonObject profile = new JsonObject();
        profile.addProperty("id", 0);
        profile.addProperty("name", GameState.getPlayerName());
        JsonObject profileMode = new JsonObject();
        profileMode.addProperty("number", 0);
        profileMode.addProperty("name", "Osu");
        profile.add("mode", profileMode);
        profile.addProperty("rankedScore", 0);
        profile.addProperty("level", 0);
        profile.addProperty("accuracy", 0);
        profile.addProperty("pp", 0);
        profile.addProperty("playCount", 0);
        profile.addProperty("globalRank", 0);
        profile.addProperty("backgroundColour", "ff000000");
        root.add("profile", profile);

        float lengthMs = Math.max(0f, GameState.getBeatmapLength());
        JsonObject beatmap = new JsonObject();
        beatmap.addProperty("checksum", GameState.getBeatmapMD5());
        beatmap.addProperty("id", 0);
        beatmap.addProperty("set", -1);
        beatmap.addProperty("artist", GameState.getBeatmapArtist());
        beatmap.addProperty("artistUnicode", GameState.getBeatmapArtist());
        beatmap.addProperty("title", GameState.getBeatmapName());
        beatmap.addProperty("titleUnicode", GameState.getBeatmapName());
        beatmap.addProperty("mapper", GameState.getBeatmapCreator());
        beatmap.addProperty("version", GameState.getBeatmapDifficulty());

        JsonObject time = new JsonObject();
        time.addProperty("live", Math.round(GameState.getElapsedTime() * 1000f));
        time.addProperty("firstObject", 0);
        time.addProperty("lastObject", Math.round(lengthMs));
        beatmap.add("time", time);

        JsonObject stats = new JsonObject();
        JsonObject stars = new JsonObject();
        stars.addProperty("live", GameState.getStarRating());
        stars.addProperty("total", GameState.getStarRating());
        stats.add("stars", stars);
        stats.add("ar", convertedStat(GameState.getAR()));
        stats.add("cs", convertedStat(GameState.getCS()));
        stats.add("od", convertedStat(GameState.getOD()));
        stats.add("hp", convertedStat(GameState.getHP()));

        JsonObject bpm = new JsonObject();
        bpm.addProperty("common", GameState.getBPM());
        bpm.addProperty("min", GameState.getBPM());
        bpm.addProperty("max", GameState.getBPM());
        stats.add("bpm", bpm);

        JsonObject objects = new JsonObject();
        objects.addProperty("circles", 0);
        objects.addProperty("sliders", 0);
        objects.addProperty("spinners", 0);
        objects.addProperty("holds", 0);
        objects.addProperty("total", GameState.getObjectCount());
        stats.add("objects", objects);
        stats.addProperty("maxCombo", GameState.getBeatmapMaxCombo());
        beatmap.add("stats", stats);

        JsonObject status = new JsonObject();
        status.addProperty("number", 0);
        beatmap.add("status", status);
        root.add("beatmap", beatmap);

        float pp = Math.max(0, GameState.getPP());
        String grade = gradeFor(GameState.getAccuracy(), GameState.getMisses());

        JsonObject play = new JsonObject();
        play.addProperty("playerName", GameState.getPlayerName());

        JsonObject playMode = new JsonObject();
        playMode.addProperty("number", 0);
        playMode.addProperty("name", "Osu");
        play.add("mode", playMode);

        play.addProperty("score", GameState.getScore());
        play.addProperty("accuracy", GameState.getAccuracy() * 100.0);

        JsonObject healthBar = new JsonObject();
        float hpValue = Math.max(0f, Math.min(1f, GameState.getCurrentHp()));
        healthBar.addProperty("normal", hpValue);
        healthBar.addProperty("smooth", hpValue);
        play.add("healthBar", healthBar);

        JsonObject hits = new JsonObject();
        hits.addProperty("0", GameState.getMisses());
        hits.addProperty("50", GameState.getHit50());
        hits.addProperty("100", GameState.getHit100());
        hits.addProperty("300", GameState.getHit300());
        hits.addProperty("geki", 0);
        hits.addProperty("katu", 0);
        hits.addProperty("sliderBreaks", 0);
        play.add("hits", hits);
        play.add("hitErrorArray", new JsonArray());

        JsonObject combo = new JsonObject();
        combo.addProperty("current", GameState.getCombo());
        combo.addProperty("max", GameState.getMaxCombo());
        play.add("combo", combo);

        JsonObject mods = new JsonObject();
        mods.addProperty("number", 0);
        mods.addProperty("name", GameState.getActiveMods());
        play.add("mods", mods);

        JsonObject rank = new JsonObject();
        rank.addProperty("current", grade);
        rank.addProperty("maxThisPlay", grade);
        play.add("rank", rank);

        JsonObject ppJson = new JsonObject();
        ppJson.addProperty("current", pp);
        ppJson.addProperty("fc", 0);
        ppJson.addProperty("maxAchievedThisPlay", pp);
        play.add("pp", ppJson);

        play.addProperty("unstableRate", Math.max(0, GameState.getUnstableRate()));
        root.add("play", play);

        root.add("leaderboard", new JsonArray());

        JsonObject performance = new JsonObject();
        JsonObject accuracy = new JsonObject();
        for (int i = 95; i <= 100; i++) {
            accuracy.addProperty(String.valueOf(i), 0);
        }
        performance.add("accuracy", accuracy);
        JsonObject graph = new JsonObject();
        graph.add("series", new JsonArray());
        graph.add("xaxis", new JsonArray());
        performance.add("graph", graph);
        root.add("performance", performance);

        JsonObject results = new JsonObject();
        results.addProperty("playerName", GameState.getPlayerName());
        JsonObject resultsMode = new JsonObject();
        resultsMode.addProperty("number", 0);
        resultsMode.addProperty("name", "Osu");
        results.add("mode", resultsMode);
        results.addProperty("score", 0);
        results.addProperty("accuracy", 0);
        results.add("hits", new JsonObject());
        results.add("mods", new JsonObject());
        results.addProperty("rank", "");
        results.addProperty("maxCombo", 0);
        results.add("pp", new JsonObject());
        results.addProperty("createdAt", "");
        root.add("resultsScreen", results);

        JsonObject folders = new JsonObject();
        folders.addProperty("game", "");
        folders.addProperty("skin", "");
        folders.addProperty("songs", "");
        folders.addProperty("beatmap", "");
        root.add("folders", folders);

        JsonObject files = new JsonObject();
        files.addProperty("beatmap", "");
        files.addProperty("background", "");
        files.addProperty("audio", "");
        root.add("files", files);

        JsonObject directPath = new JsonObject();
        directPath.addProperty("beatmapFile", "");
        directPath.addProperty("beatmapBackground", "");
        directPath.addProperty("beatmapAudio", "");
        directPath.addProperty("beatmapFolder", "");
        directPath.addProperty("skinFolder", "");
        root.add("directPath", directPath);

        // droid+ extras, ignored by tosu overlays.
        JsonObject gameplay = new JsonObject();
        gameplay.addProperty("isGameplay", playing);
        gameplay.addProperty("isPaused", paused);
        gameplay.addProperty("objectCount", GameState.getObjectCount());
        gameplay.addProperty("objectsHit", GameState.getObjectsHit());
        gameplay.addProperty("misses", GameState.getMisses());
        root.add("gameplay", gameplay);

        JsonObject keys = new JsonObject();
        keys.addProperty("k1", GameState.isKeyDown("k1"));
        keys.addProperty("k2", GameState.isKeyDown("k2"));
        keys.addProperty("m1", GameState.isKeyDown("m1"));
        keys.addProperty("m2", GameState.isKeyDown("m2"));
        root.add("keys", keys);

        JsonObject cursor = new JsonObject();
        cursor.addProperty("x", GameState.getCursorX());
        cursor.addProperty("y", GameState.getCursorY());
        root.add("cursor", cursor);

        return root;
    }

    private JsonObject convertedStat(float original) {
        JsonObject object = new JsonObject();
        object.addProperty("original", original);
        object.addProperty("converted", 0);
        return object;
    }

    private JsonObject settingsJson() {
        JsonObject settings = new JsonObject();
        settings.addProperty("interfaceVisible", true);
        JsonObject resolution = new JsonObject();
        resolution.addProperty("fullscreen", false);
        resolution.addProperty("width", 0);
        resolution.addProperty("height", 0);
        resolution.addProperty("widthFullscreen", 0);
        resolution.addProperty("heightFullscreen", 0);
        settings.add("resolution", resolution);
        return settings;
    }

    private static String gradeFor(float accuracy, int misses) {
        if (misses == 0 && accuracy >= 1f) {
            return "X";
        }
        if (accuracy >= 0.9f) {
            return "A";
        }
        if (accuracy >= 0.8f) {
            return "B";
        }
        if (accuracy >= 0.7f) {
            return "C";
        }
        return "D";
    }

    //endregion

    //region HTTP

    private NanoHTTPD.Response handleRequest(NanoHTTPD.IHTTPSession session) {
        String uri = session.getUri();
        if (uri == null || uri.isEmpty()) {
            uri = "/";
        }

        if (session.getMethod() == NanoHTTPD.Method.OPTIONS) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.NO_CONTENT, "text/plain", ""));
        }

        boolean isPost = session.getMethod() == NanoHTTPD.Method.POST;
        if (isPost && !uri.startsWith("/api/counters/settings/")) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.METHOD_NOT_ALLOWED, "text/plain", "Read-only endpoint"));
        }
        if (!isPost && session.getMethod() != NanoHTTPD.Method.GET) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.METHOD_NOT_ALLOWED, "text/plain", "Read-only endpoint"));
        }

        if ("/".equals(uri)) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.OK, "text/html; charset=utf-8", dashboard(session)));
        }
        if ("/json".equals(uri)
                || "/json/v2".equals(uri)
                || "/json/v2/precise".equals(uri)
                || "/api/v2/state".equals(uri)) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.OK, "application/json; charset=utf-8",
                    snapshot().toString()));
        }
        if ("/api/v2/plugins".equals(uri)) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.OK, "application/json; charset=utf-8",
                    pluginListJson().toString()));
        }
        if ("/api/v2/overlays".equals(uri)) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.OK, "application/json; charset=utf-8",
                    counterListJson().toString()));
        }
        if ("/api/counters".equals(uri) || "/api/v2/counters".equals(uri)
                || "/api/counters/search".equals(uri)) {
            return json(counterListJson());
        }
        if (uri.startsWith("/api/counters/search/")) {
            return json(counterListJson(urlDecode(uri.substring("/api/counters/search/".length()))));
        }
        if ("/api/counters/download".equals(uri)) {
            return installCounter(session);
        }
        if (uri.startsWith("/api/counters/delete/")) {
            String name = urlDecode(uri.substring("/api/counters/delete/".length()));
            String error = counters.delete(name);
            JsonObject response = new JsonObject();
            if (error == null) {
                response.addProperty("status", "deleted");
            } else {
                response.addProperty("error", error);
            }
            return json(response);
        }
        if (uri.startsWith("/api/counters/settings/")) {
            return counterSettings(session, uri.substring("/api/counters/settings/".length()));
        }
        if (uri.startsWith("/overlay/")) {
            return withCors(serveCounter(uri.substring("/overlay/".length()), true));
        }
        if (uri.startsWith("/websocket/") || "/ws".equals(uri)) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.BAD_REQUEST, "text/plain", "WebSocket endpoint"));
        }

        // Tosu serves counters from the root: /<counter>/index.html.
        String path = uri.startsWith("/") ? uri.substring(1) : uri;
        int slash = path.indexOf('/');
        String firstSegment = slash < 0 ? path : path.substring(0, slash);
        if (!firstSegment.isEmpty()) {
            String name = urlDecode(firstSegment);
            if (counters.findRootDir(name) != null) {
                return withCors(serveCounter(path, false));
            }
        }

        return withCors(NanoHTTPD.newFixedLengthResponse(
                NanoHTTPD.Response.Status.NOT_FOUND, "text/plain", "Not found"));
    }

    private NanoHTTPD.Response installCounter(NanoHTTPD.IHTTPSession session) {
        Map<String, String> params = session.getParms();
        String name = params.get("name");
        String url = params.get("url");
        if (name == null || name.isEmpty()) {
            return json(error("Missing counter name"));
        }
        if (url == null || url.isEmpty()) {
            return json(error("Missing archive url"));
        }

        String error = counters.install(name, url);
        JsonObject response = new JsonObject();
        if (error == null) {
            response.addProperty("status", "Finished");
            response.addProperty("folderName", name);
        } else {
            response.addProperty("error", error);
        }
        return json(response);
    }

    private NanoHTTPD.Response counterSettings(NanoHTTPD.IHTTPSession session, String rawName) {
        String name = urlDecode(rawName);
        if (!PluginCounterStore.isValidName(name)) {
            return json(error("Invalid counter name"));
        }

        if (session.getMethod() == NanoHTTPD.Method.POST) {
            Map<String, String> files = new java.util.HashMap<>();
            try {
                session.parseBody(files);
            } catch (Exception e) {
                return json(error("Cannot read body"));
            }
            String body = files.get("postData");
            if (body == null) {
                return json(error("Empty body"));
            }
            if (body.length() > MAX_SETTINGS_BODY_BYTES) {
                return json(error("Body too large"));
            }
            JsonArray payload;
            try {
                JsonElement parsed = JsonParser.parseString(body);
                if (!parsed.isJsonArray()) {
                    return json(error("Body must be an array"));
                }
                payload = parsed.getAsJsonArray();
            } catch (Exception e) {
                return json(error("Broken json"));
            }
            String errorMessage = counters.saveSettings(name, payload);
            if (errorMessage != null) {
                return json(error(errorMessage));
            }
            broadcastToOverlay(name, "updateSettings:" + name + ":" + body);
            JsonObject response = new JsonObject();
            response.addProperty("result", "success");
            return json(response);
        }

        return json(counters.settings(name));
    }

    private NanoHTTPD.Response json(JsonElement element) {
        return withCors(NanoHTTPD.newFixedLengthResponse(
                NanoHTTPD.Response.Status.OK, "application/json; charset=utf-8", element.toString()));
    }

    private com.google.gson.JsonArray counterListJson() {
        return counterListJson(null);
    }

    private com.google.gson.JsonArray counterListJson(String query) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.US).replaceAll("[^a-z0-9 ]", "");
        com.google.gson.JsonArray array = new com.google.gson.JsonArray();
        for (String name : counters.list()) {
            String title = counters.displayName(name);
            String author = counters.displayAuthor(name);
            if (!normalized.isEmpty()) {
                String haystack = (name + " " + title + " " + author).toLowerCase(Locale.US);
                boolean matches = false;
                for (String word : normalized.split("\\s+")) {
                    if (!word.isEmpty() && haystack.contains(word)) {
                        matches = true;
                    }
                }
                if (!matches) {
                    continue;
                }
            }
            JsonObject item = new JsonObject();
            item.addProperty("folderName", name);
            item.addProperty("name", title);
            item.addProperty("author", author);
            item.addProperty("url", "/" + urlEncode(name) + "/");
            array.add(item);
        }
        return array;
    }

    private NanoHTTPD.Response serveCounter(String rest, boolean legacy) {
        String path = rest;
        if (path.startsWith("/")) {
            path = path.substring(1);
        }
        int slash = path.indexOf('/');
        String rawName = slash < 0 ? path : path.substring(0, slash);
        String relative = slash < 0 ? "" : path.substring(slash + 1);
        String name = urlDecode(rawName);
        relative = urlDecode(relative);
        if (relative.isEmpty() || relative.endsWith("/")) {
            relative += "index.html";
        }

        File file = counters.resolve(name, relative);
        if (file == null) {
            return NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.NOT_FOUND, "text/plain", "Counter file not found");
        }
        if (file.length() > MAX_STATIC_BYTES) {
            return NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.NOT_FOUND, "text/plain", "File too large");
        }

        try {
            String mime = mimeType(file.getName());
            if (mime.startsWith("text/html")) {
                String html = injectCounterContext(readUtf8(file), name);
                return NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.OK, mime, html);
            }
            return NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.OK, mime,
                    new FileInputStream(file), file.length());
        } catch (IOException e) {
            return NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.INTERNAL_ERROR, "text/plain", "Cannot read counter file");
        }
    }

    private String dashboard(NanoHTTPD.IHTTPSession session) {
        String host = session.getHeaders().getOrDefault("host", "127.0.0.1:" + PORT);

        StringBuilder counterItems = new StringBuilder();
        for (String name : counters.list()) {
            counterItems.append("<li><a href=\"/")
                    .append(escapeHtml(urlEncode(name)))
                    .append("/\" target=\"_blank\">")
                    .append(escapeHtml(counters.displayName(name)))
                    .append("</a><span class=\"hint\">")
                    .append(escapeHtml(counters.displayAuthor(name)))
                    .append("</span><span class=\"actions\">")
                    .append("<a href=\"/api/counters/settings/")
                    .append(escapeHtml(urlEncode(name)))
                    .append("\" target=\"_blank\">settings</a>")
                    .append("<button data-delete=\"")
                    .append(escapeHtml(name))
                    .append("\">delete</button></span></li>");
        }
        if (counterItems.length() == 0) {
            counterItems.append("<li class=\"empty\">Нет оверлеев. Установите zip по ссылке ниже "
                    + "или положите <code>Plugins/MyCounter/index.html</code>.</li>");
        }

        StringBuilder luaPlugins = new StringBuilder();
        for (LuaPlugin plugin : PluginManager.getInstance().getPlugins()) {
            luaPlugins.append("<li><span>").append(escapeHtml(plugin.getName()))
                    .append("</span><code>v").append(escapeHtml(plugin.getVersion()))
                    .append(" · ").append(escapeHtml(plugin.getAuthor()))
                    .append("</code></li>");
        }
        if (luaPlugins.length() == 0) {
            luaPlugins.append("<li class=\"empty\">Нет Lua-плагинов. Положите <code>Plugins/MyPlugin/plugin.lua</code>.</li>");
        }

        return "<!DOCTYPE html><html lang=\"ru\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<title>osu!droid+ overlays</title><style>"
                + ":root{color-scheme:dark}body{margin:0;background:#0a0a0b;color:#ededf0;"
                + "font:14px/1.55 system-ui,sans-serif}main{max-width:860px;margin:0 auto;padding:40px 22px}"
                + "h1{font-size:26px;margin:0 0 6px}p{color:#b0b0bb;margin:0 0 22px}"
                + "h2{font-size:15px;margin:26px 0 10px;color:#f8a5c2}"
                + "ul{list-style:none;padding:0;margin:0;display:grid;gap:8px}"
                + "li{display:flex;align-items:center;gap:12px;padding:11px 13px;"
                + "border:1px solid #242428;border-radius:9px;background:#141416}"
                + "li a{color:#ededf0;text-decoration:none}li a:hover{color:#f8a5c2}"
                + "code{color:#80808c;font:11px ui-monospace,monospace}"
                + ".hint{color:#80808c;font-size:12px}.actions{margin-left:auto;display:flex;gap:10px;align-items:center}"
                + ".actions a{color:#f8a5c2;font-size:12px}.actions button{background:#2a2a30;color:#ededf0;"
                + "border:1px solid #3a3a42;border-radius:7px;padding:4px 9px;font-size:12px;cursor:pointer}"
                + ".empty{color:#80808c}.endpoints{display:grid;gap:7px}"
                + ".endpoints div{display:flex;justify-content:space-between;gap:12px;padding:9px 12px;"
                + "border:1px solid #1b1b1f;border-radius:7px;background:#0e0e10}"
                + "form{display:grid;gap:8px;padding:13px;border:1px solid #242428;border-radius:9px;background:#141416}"
                + "input{background:#0e0e10;color:#ededf0;border:1px solid #33333a;border-radius:7px;padding:8px 10px;font:13px system-ui}"
                + "button.primary{background:#f8a5c2;color:#1a1013;border:0;border-radius:7px;padding:9px 14px;"
                + "font-weight:600;cursor:pointer}#installStatus{color:#b0b0bb;font-size:12px;min-height:18px}"
                + "</style></head><body><main><h1>osu!droid+ overlays</h1>"
                + "<p>Локальный tosu-совместимый сервер оверлеев. Состояние игры только читается. "
                + "Готовые tosu-счётчики работают без правки адресов: их <code>127.0.0.1:24050</code> "
                + "перенаправляется на этот сервер, а <code>window.COUNTER_PATH</code> подставляется "
                + "для Settings API. Откройте оверлей в браузере или добавьте как Browser Source в OBS.</p>"
                + "<h2>Оверлеи</h2><ul>" + counterItems + "</ul>"
                + "<h2>Установить оверлей</h2>"
                + "<form id=\"installForm\"><input id=\"installName\" placeholder=\"Имя папки, например Simplistic\" required>"
                + "<input id=\"installUrl\" placeholder=\"https://.../counter.zip\" required>"
                + "<button class=\"primary\" type=\"submit\">Установить zip</button>"
                + "<div id=\"installStatus\"></div></form>"
                + "<h2>Lua-плагины</h2><ul>" + luaPlugins + "</ul>"
                + "<h2>Endpoints</h2><div class=\"endpoints\">"
                + endpoint("Dashboard", "/")
                + endpoint("JSON v2", "/json/v2")
                + endpoint("WebSocket v2", "ws://" + host + "/websocket/v2")
                + endpoint("WebSocket precise", "ws://" + host + "/websocket/v2/precise")
                + endpoint("WebSocket commands", "ws://" + host + "/websocket/commands")
                + endpoint("Counter list", "/api/counters")
                + endpoint("Counter settings", "/api/counters/settings/&lt;name&gt;")
                + endpoint("Plugin list", "/api/v2/plugins")
                + "</div>"
                + "<h2>Как сделать оверлей</h2>"
                + "<p>Папка: <code>Plugins/MyCounter/index.html</code> (tosu-стиль) или "
                + "<code>Plugins/MyPlugin/overlay/index.html</code> рядом с <code>plugin.lua</code>. "
                + "Настройки: <code>settings.json</code> в папке оверлея, значения хранит приложение. "
                + "В JS подключитесь к <code>ws://" + escapeHtml(host) + "/websocket/v2</code> "
                + "и обновляйте DOM по JSON.</p>"
                + "</main><script>"
                + "document.querySelectorAll('button[data-delete]').forEach(function(b){b.addEventListener('click',function(){"
                + "if(!confirm('Удалить '+b.dataset.delete+'?'))return;"
                + "fetch('/api/counters/delete/'+encodeURIComponent(b.dataset.delete)).then(function(){location.reload();});});});"
                + "var f=document.getElementById('installForm');f.addEventListener('submit',function(e){e.preventDefault();"
                + "var s=document.getElementById('installStatus');s.textContent='Скачивание...';"
                + "var n=document.getElementById('installName').value,u=document.getElementById('installUrl').value;"
                + "fetch('/api/counters/download?name='+encodeURIComponent(n)+'&url='+encodeURIComponent(u))"
                + ".then(function(r){return r.json();}).then(function(j){if(j.error){s.textContent='Ошибка: '+j.error;}"
                + "else{s.textContent='Готово';location.reload();}}).catch(function(err){s.textContent='Ошибка: '+err;});});"
                + "</script></body></html>";
    }

    private static String endpoint(String label, String value) {
        return "<div><span>" + escapeHtml(label) + "</span><code>" + escapeHtml(value) + "</code></div>";
    }

    /**
     * Tosu overlays read the counter folder from {@code window.COUNTER_PATH}
     * and hardcode {@code 127.0.0.1:24050}. The shim re-homes those addresses
     * to the page origin and injects the counter path, so a dropped-in tosu
     * counter works from a phone or another PC without editing it.
     */
    private static String injectCounterContext(String html, String counterName) {
        String script = "<script>window.COUNTER_PATH=" + new Gson().toJson(counterName) + ";</script>";
        if (!html.contains(TOSU_SHIM_ID)) {
            script += "<script id=\"" + TOSU_SHIM_ID + "\">"
                    + "(function(){if(window.__osudroidTosuShim)return;window.__osudroidTosuShim=true;"
                    + "function remap(u){try{var s=String(u);var p=s.split('://');if(p.length!==2)return u;var pr=p[0].toLowerCase();if(pr!=='ws'&&pr!=='wss'&&pr!=='http'&&pr!=='https')return u;var rest=p[1];var i=rest.indexOf('/');var host=i<0?rest:rest.substring(0,i);var path=i<0?'/':rest.substring(i);var c=host.indexOf(':');if(c>=0)host=host.substring(0,c);if(host!=='127.0.0.1'&&host!=='localhost')return u;var ws=pr==='ws'||pr==='wss';return (ws?(location.protocol==='https:'?'wss:':'ws:'):location.protocol)+'//'+location.host+path;}catch(e){return u;}}"
                    + "var NativeWS=window.WebSocket;if(NativeWS){var W=function(url,protocols){return protocols===undefined?new NativeWS(remap(url)):new NativeWS(remap(url),protocols);};"
                    + "W.prototype=NativeWS.prototype;try{Object.setPrototypeOf(W,NativeWS);}catch(e){}"
                    + "for(var k in NativeWS){try{W[k]=NativeWS[k];}catch(e){}}window.WebSocket=W;}"
                    + "var nativeFetch=window.fetch;if(nativeFetch){window.fetch=function(input,init){try{if(typeof input===\"string\")input=remap(input);else if(input&&input.url)input=new Request(remap(input.url),input);}catch(e){}return nativeFetch.call(this,input,init);};}"
                    + "var xo=XMLHttpRequest.prototype.open;XMLHttpRequest.prototype.open=function(method,url){try{arguments[1]=remap(url);}catch(e){}return xo.apply(this,arguments);};"
                    + "})();</script>";
        }

        int head = html.toLowerCase(Locale.US).lastIndexOf("</head>");
        if (head >= 0) {
            return html.substring(0, head) + script + html.substring(head);
        }
        int body = html.toLowerCase(Locale.US).lastIndexOf("</body>");
        if (body >= 0) {
            return html.substring(0, body) + script + html.substring(body);
        }
        return script + html;
    }

    private JsonObject pluginListJson() {
        JsonObject root = new JsonObject();
        var lua = new com.google.gson.JsonArray();
        for (LuaPlugin plugin : PluginManager.getInstance().getPlugins()) {
            JsonObject item = new JsonObject();
            item.addProperty("name", plugin.getName());
            item.addProperty("version", plugin.getVersion());
            item.addProperty("author", plugin.getAuthor());
            item.addProperty("description", plugin.getDescription());
            lua.add(item);
        }
        root.add("lua", lua);
        root.add("overlays", counterListJson());
        return root;
    }

    private static String readUtf8(File file) throws IOException {
        StringBuilder content = new StringBuilder((int) Math.min(file.length(), MAX_STATIC_BYTES));
        try (InputStreamReader reader = new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8)) {
            char[] buffer = new char[8192];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                content.append(buffer, 0, read);
            }
        }
        return content.toString();
    }

    private static NanoHTTPD.Response withCors(NanoHTTPD.Response response) {
        response.addHeader("Access-Control-Allow-Origin", "*");
        response.addHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.addHeader("Access-Control-Allow-Headers", "Content-Type");
        response.addHeader("Access-Control-Allow-Private-Network", "true");
        response.addHeader("Cache-Control", "no-store");
        return response;
    }

    private static String mimeType(String name) {
        String lower = name.toLowerCase(Locale.US);
        if (lower.endsWith(".html") || lower.endsWith(".htm")) return "text/html; charset=utf-8";
        if (lower.endsWith(".css")) return "text/css; charset=utf-8";
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return "text/javascript; charset=utf-8";
        if (lower.endsWith(".json")) return "application/json; charset=utf-8";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".woff2")) return "font/woff2";
        if (lower.endsWith(".woff")) return "font/woff";
        if (lower.endsWith(".ttf")) return "font/ttf";
        if (lower.endsWith(".otf")) return "font/otf";
        if (lower.endsWith(".mp3")) return "audio/mpeg";
        if (lower.endsWith(".ogg")) return "audio/ogg";
        if (lower.endsWith(".mp4")) return "video/mp4";
        return "application/octet-stream";
    }

    private static String escapeHtml(String value) {
        return value == null ? "" : value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (Exception e) {
            return value;
        }
    }

    private static String urlDecode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return value;
        }
    }

    //endregion
}

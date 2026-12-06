package com.osudroid.plugin;

import android.content.Context;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoWSD;

/**
 * Local tosu-style data server for browser overlays.
 *
 * <p>It exposes a small read-only snapshot of {@link GameState} over HTTP and
 * WebSocket, and serves user-authored overlays from
 * {@code Plugins/&lt;name&gt;/overlay/}. No game mutation endpoint exists.</p>
 *
 * <p>Endpoints:</p>
 * <ul>
 *   <li>{@code /} dashboard</li>
 *   <li>{@code /json/v2} and {@code /api/v2/state} current JSON</li>
 *   <li>{@code /websocket/v2}, {@code /websocket/v2/precise}, {@code /ws}</li>
 *   <li>{@code /api/v2/plugins} installed Lua plugins and overlays</li>
 *   <li>{@code /overlay/&lt;name&gt;/...} static overlay files</li>
 * </ul>
 */
public final class PluginWebServer {

    public static final int PORT = 24050;
    private static final String TAG = "PluginWebServer";
    private static final int MAX_STATIC_BYTES = 8 * 1024 * 1024;
    private static final String TOSU_SHIM_ID = "osudroid-tosu-shim";

    private static PluginWebServer instance;

    private final File[] roots;
    private final NanoWSD server;
    private final ScheduledExecutorService ticker;
    private final CopyOnWriteArrayList<NanoWSD.WebSocket> clients = new CopyOnWriteArrayList<>();
    private final Gson gson = new GsonBuilder().serializeNulls().create();

    private PluginWebServer(Context context, File... roots) {
        this.roots = roots;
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
                        && !"/ws".equals(uri)) {
                    return null;
                }
                return new WebSocket(handshake) {
                    @Override
                    protected void onOpen() {
                        clients.add(this);
                        sendSnapshot(this);
                    }

                    @Override
                    protected void onClose(WebSocketFrame.CloseCode code, String reason, boolean initiatedByRemote) {
                        clients.remove(this);
                    }

                    @Override
                    protected void onMessage(WebSocketFrame message) {
                        // Read-only endpoint: commands are intentionally ignored.
                    }

                    @Override
                    protected void onPong(WebSocketFrame pong) {
                    }

                    @Override
                    protected void onException(IOException exception) {
                        clients.remove(this);
                    }
                };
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
        for (NanoWSD.WebSocket client : instance.clients) {
            try {
                client.close(NanoWSD.WebSocketFrame.CloseCode.NormalClosure, "Server stopping", false);
            } catch (IOException ignored) {
            }
        }
        instance.clients.clear();
        instance.server.stop();
        instance = null;
    }

    private void broadcast() {
        if (clients.isEmpty()) {
            return;
        }
        try {
            String payload = snapshot().toString();
            for (NanoWSD.WebSocket client : clients) {
                try {
                    if (client.isOpen()) {
                        client.send(payload);
                    } else {
                        clients.remove(client);
                    }
                } catch (IOException e) {
                    clients.remove(client);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Snapshot failed: " + e.getMessage());
        }
    }

    private void sendSnapshot(NanoWSD.WebSocket client) {
        try {
            client.send(snapshot().toString());
        } catch (IOException ignored) {
        }
    }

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

        JsonObject beatmap = new JsonObject();
        beatmap.addProperty("artist", GameState.getBeatmapArtist());
        beatmap.addProperty("title", GameState.getBeatmapName());
        beatmap.addProperty("version", GameState.getBeatmapDifficulty());
        beatmap.addProperty("creator", "");
        beatmap.addProperty("md5", GameState.getBeatmapMD5());
        beatmap.addProperty("id", 0);
        beatmap.addProperty("set", 0);

        JsonObject time = new JsonObject();
        time.addProperty("live", Math.round(GameState.getElapsedTime() * 1000f));
        time.addProperty("firstObject", 0);
        time.addProperty("lastObject", 0);
        time.addProperty("mp3Length", 0);
        beatmap.add("time", time);

        JsonObject stats = new JsonObject();
        stats.addProperty("AR", GameState.getAR());
        stats.addProperty("CS", GameState.getCS());
        stats.addProperty("OD", GameState.getOD());
        stats.addProperty("HP", GameState.getHP());
        stats.addProperty("fullSR", 0);
        stats.addProperty("maxCombo", GameState.getMaxCombo());
        beatmap.add("stats", stats);
        root.add("beatmap", beatmap);

        JsonObject play = new JsonObject();
        play.addProperty("score", GameState.getScore());
        play.addProperty("accuracy", GameState.getAccuracy() * 100.0);
        play.addProperty("combo", GameState.getCombo());
        play.addProperty("maxCombo", GameState.getMaxCombo());
        play.addProperty("pp", Math.max(0, GameState.getPP()));
        play.addProperty("unstableRate", Math.max(0, GameState.getUnstableRate()));

        JsonObject hits = new JsonObject();
        hits.addProperty("0", GameState.getMisses());
        hits.addProperty("50", GameState.getHit50());
        hits.addProperty("100", GameState.getHit100());
        hits.addProperty("300", GameState.getHit300());
        play.add("hits", hits);

        JsonObject mods = new JsonObject();
        mods.addProperty("name", GameState.getActiveMods());
        mods.addProperty("rate", GameState.getSpeedMultiplier());
        play.add("mods", mods);
        root.add("play", play);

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

        JsonObject settings = new JsonObject();
        settings.addProperty("interfaceVisible", true);
        settings.addProperty("resolution", "");
        root.add("settings", settings);

        JsonObject performance = new JsonObject();
        performance.addProperty("accuracy", GameState.getAccuracy());
        performance.addProperty("combo", GameState.getCombo());
        performance.addProperty("pp", Math.max(0, GameState.getPP()));
        root.add("performance", performance);

        return root;
    }

    private NanoHTTPD.Response handleRequest(NanoHTTPD.IHTTPSession session) {
        String uri = session.getUri();
        if (uri == null || uri.isEmpty()) {
            uri = "/";
        }

        if (session.getMethod() == NanoHTTPD.Method.OPTIONS) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.NO_CONTENT, "text/plain", ""));
        }
        if (session.getMethod() != NanoHTTPD.Method.GET) {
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
                    overlaysJson().toString()));
        }
        if (uri.startsWith("/overlay/")) {
            return withCors(serveOverlay(uri));
        }
        if (uri.startsWith("/websocket/") || "/ws".equals(uri)) {
            return withCors(NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.BAD_REQUEST, "text/plain", "WebSocket endpoint"));
        }
        return withCors(NanoHTTPD.newFixedLengthResponse(
                NanoHTTPD.Response.Status.NOT_FOUND, "text/plain", "Not found"));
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

        root.add("overlays", overlaysJson());
        return root;
    }

    private com.google.gson.JsonArray overlaysJson() {
        var overlays = new com.google.gson.JsonArray();
        for (String name : listOverlays()) {
            JsonObject item = new JsonObject();
            item.addProperty("name", name);
            item.addProperty("url", "/overlay/" + urlEncode(name) + "/");
            overlays.add(item);
        }
        return overlays;
    }

    private NanoHTTPD.Response serveOverlay(String uri) {
        String rest = uri.substring("/overlay/".length());
        int slash = rest.indexOf('/');
        String name = slash < 0 ? rest : rest.substring(0, slash);
        String relative = slash < 0 ? "index.html" : rest.substring(slash + 1);
        name = urlDecode(name);
        relative = urlDecode(relative);
        if (relative.isEmpty() || relative.endsWith("/")) {
            relative += "index.html";
        }

        File root = findOverlayRoot(name);
        if (root == null) {
            return NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.NOT_FOUND, "text/plain", "Overlay not found");
        }

        try {
            File file = new File(root, relative).getCanonicalFile();
            String rootPath = root.getCanonicalPath() + File.separator;
            if (!file.getPath().startsWith(rootPath)) {
                return NanoHTTPD.newFixedLengthResponse(
                        NanoHTTPD.Response.Status.FORBIDDEN, "text/plain", "Forbidden");
            }
            if (file.isDirectory()) {
                file = new File(file, "index.html").getCanonicalFile();
            }
            if (!file.isFile() || file.length() > MAX_STATIC_BYTES) {
                return NanoHTTPD.newFixedLengthResponse(
                        NanoHTTPD.Response.Status.NOT_FOUND, "text/plain", "Not found");
            }

            String mime = mimeType(file.getName());
            if (mime.startsWith("text/html")) {
                return NanoHTTPD.newFixedLengthResponse(
                        NanoHTTPD.Response.Status.OK, mime,
                        injectTosuShim(readUtf8(file)));
            }

            return NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.OK, mime,
                    new FileInputStream(file), file.length());
        } catch (IOException e) {
            return NanoHTTPD.newFixedLengthResponse(
                    NanoHTTPD.Response.Status.INTERNAL_ERROR, "text/plain", "Cannot read overlay");
        }
    }

    private File findOverlayRoot(String name) {
        for (File root : roots) {
            File overlay = new File(new File(root, name), "overlay");
            if (new File(overlay, "index.html").isFile()) {
                return overlay;
            }
        }
        return null;
    }

    private Set<String> listOverlays() {
        Set<String> names = new LinkedHashSet<>();
        for (File root : roots) {
            File[] children = root.listFiles(File::isDirectory);
            if (children == null) {
                continue;
            }
            for (File child : children) {
                if (new File(new File(child, "overlay"), "index.html").isFile()) {
                    names.add(child.getName());
                }
            }
        }
        return names;
    }

    private String dashboard(NanoHTTPD.IHTTPSession session) {
        String host = session.getHeaders().getOrDefault("host", "127.0.0.1:" + PORT);
        StringBuilder overlays = new StringBuilder();
        for (String name : listOverlays()) {
            overlays.append("<li><a href=\"/overlay/")
                    .append(escapeHtml(urlEncode(name)))
                    .append("/\">")
                    .append(escapeHtml(name))
                    .append("</a><code>/overlay/")
                    .append(escapeHtml(urlEncode(name)))
                    .append("/</code></li>");
        }
        if (overlays.length() == 0) {
            overlays.append("<li class=\"empty\">Нет оверлеев. Создайте <code>Plugins/MyOverlay/overlay/index.html</code>.</li>");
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
                + "font:14px/1.55 system-ui,sans-serif}main{max-width:820px;margin:0 auto;padding:40px 22px}"
                + "h1{font-size:26px;margin:0 0 6px}p{color:#b0b0bb;margin:0 0 22px}"
                + "h2{font-size:15px;margin:26px 0 10px;color:#f8a5c2}"
                + "ul{list-style:none;padding:0;margin:0;display:grid;gap:8px}"
                + "li{display:flex;justify-content:space-between;gap:14px;padding:11px 13px;"
                + "border:1px solid #242428;border-radius:9px;background:#141416}"
                + "a{color:#ededf0;text-decoration:none}a:hover{color:#f8a5c2}"
                + "code{color:#80808c;font:11px ui-monospace,monospace}"
                + ".empty{color:#80808c}.endpoints{display:grid;gap:7px}"
                + ".endpoints div{display:flex;justify-content:space-between;gap:12px;padding:9px 12px;"
                + "border:1px solid #1b1b1f;border-radius:7px;background:#0e0e10}"
                + "</style></head><body><main><h1>osu!droid+ overlays</h1>"
                + "<p>Локальный tosu-подобный сервер. Только чтение состояния игры. "
                + "Готовые tosu/gosumemory оверлеи работают без правки адресов: их "
                + "<code>127.0.0.1:24050</code> автоматически перенаправляется на этот сервер. "
                + "Откройте оверлей в браузере или добавьте его как Browser Source в OBS.</p>"
                + "<h2>Оверлеи</h2><ul>" + overlays + "</ul>"
                + "<h2>Lua-плагины</h2><ul>" + luaPlugins + "</ul>"
                + "<h2>Endpoints</h2><div class=\"endpoints\">"
                + endpoint("Dashboard", "/")
                + endpoint("JSON", "/json")
                + endpoint("JSON v2", "/json/v2")
                + endpoint("JSON v2 precise", "/json/v2/precise")
                + endpoint("WebSocket v2", "ws://" + host + "/websocket/v2")
                + endpoint("WebSocket precise", "ws://" + host + "/websocket/v2/precise")
                + endpoint("Plugin list", "/api/v2/plugins")
                + endpoint("Overlay list", "/api/v2/overlays")
                + "</div>"
                + "<h2>Как сделать оверлей</h2>"
                + "<p>Папка плагина: <code>Plugins/MyPlugin/plugin.lua</code>. "
                + "Оверлей рядом: <code>Plugins/MyPlugin/overlay/index.html</code>. "
                + "Старые плоские <code>Plugins/Name.lua</code> тоже поддерживаются.</p>"
                + "<p>Создайте папку <code>Plugins/MyOverlay/overlay/</code> и положите туда "
                + "<code>index.html</code>, <code>style.css</code>, <code>script.js</code>. "
                + "В JS подключитесь к <code>ws://" + escapeHtml(host) + "/websocket/v2</code> "
                + "и обновляйте DOM по JSON.</p>"
                + "</main></body></html>";
    }

    private static String endpoint(String label, String value) {
        return "<div><span>" + escapeHtml(label) + "</span><code>" + escapeHtml(value) + "</code></div>";
    }

    /**
     * Tosu/gosumemory overlays normally hardcode {@code 127.0.0.1:24050}.
     * When the overlay is opened from a phone or another PC that address points
     * at the viewer, not at the game. The shim re-homes the same paths to the
     * page's own origin so a dropped-in counter works without editing it.
     */
    private static String injectTosuShim(String html) {
        if (html.contains(TOSU_SHIM_ID)) {
            return html;
        }

        String script = "<script id=\"" + TOSU_SHIM_ID + "\">"
                + "(function(){if(window.__osudroidTosuShim)return;window.__osudroidTosuShim=true;"
                + "function remap(u){try{var s=String(u);var p=s.split('://');if(p.length!==2)return u;var pr=p[0].toLowerCase();if(pr!=='ws'&&pr!=='wss'&&pr!=='http'&&pr!=='https')return u;var rest=p[1];var i=rest.indexOf('/');var host=i<0?rest:rest.substring(0,i);var path=i<0?'/':rest.substring(i);var c=host.indexOf(':');if(c>=0)host=host.substring(0,c);if(host!=='127.0.0.1'&&host!=='localhost')return u;var ws=pr==='ws'||pr==='wss';return (ws?(location.protocol==='https:'?'wss:':'ws:'):location.protocol)+'//'+location.host+path;}catch(e){return u;}}"
                + "var NativeWS=window.WebSocket;if(NativeWS){var W=function(url,protocols){return protocols===undefined?new NativeWS(remap(url)):new NativeWS(remap(url),protocols);};"
                + "W.prototype=NativeWS.prototype;try{Object.setPrototypeOf(W,NativeWS);}catch(e){}"
                + "for(var k in NativeWS){try{W[k]=NativeWS[k];}catch(e){}}window.WebSocket=W;}"
                + "var nativeFetch=window.fetch;if(nativeFetch){window.fetch=function(input,init){try{if(typeof input===\"string\")input=remap(input);else if(input&&input.url)input=new Request(remap(input.url),input);}catch(e){}return nativeFetch.call(this,input,init);};}"
                + "var xo=XMLHttpRequest.prototype.open;XMLHttpRequest.prototype.open=function(method,url){try{arguments[1]=remap(url);}catch(e){}return xo.apply(this,arguments);};"
                + "})();</script>";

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
        response.addHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
        response.addHeader("Access-Control-Allow-Headers", "Content-Type");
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
        if (lower.endsWith(".mp3")) return "audio/mpeg";
        if (lower.endsWith(".ogg")) return "audio/ogg";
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
}

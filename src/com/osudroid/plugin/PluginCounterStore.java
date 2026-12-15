package com.osudroid.plugin;

import android.content.Context;
import android.util.Log;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Storage for tosu-style browser counters ("overlays").
 *
 * <p>Tosu keeps counters as plain folders ({@code <name>/index.html}) and
 * installs them from a zip URL through the dashboard. This class gives the
 * Android client the same behaviour: counters are plain folders inside the
 * plugin directories, served at {@code /<name>/}, and installed from a zip.
 * Per-counter settings follow the tosu model as well: the counter ships a
 * {@code settings.json} with the setting definitions, and the chosen values
 * are stored in the app's private storage.</p>
 *
 * <p>All paths are jailed to the plugin directories. Names cannot escape their
 * folder and zip entries with {@code ..} or absolute paths are rejected.</p>
 */
public final class PluginCounterStore {

    private static final String TAG = "PluginCounterStore";
    private static final int MAX_DOWNLOAD_BYTES = 32 * 1024 * 1024;
    private static final int MAX_FILE_BYTES = 16 * 1024 * 1024;
    private static final int MAX_ENTRIES = 2000;
    private static final int MAX_REDIRECTS = 5;
    private static final String SETTINGS_DIR = "overlay-settings";

    private final Context context;
    /** Install order: the first writable root wins. */
    private final List<File> roots = new ArrayList<>();

    public PluginCounterStore(Context context, File... roots) {
        this.context = context.getApplicationContext();
        if (roots != null) {
            for (File root : roots) {
                if (root != null && !this.roots.contains(root)) {
                    this.roots.add(root);
                }
            }
        }
    }

    /** Returns the names of all counter folders, sorted. */
    public synchronized List<String> list() {
        List<String> names = new ArrayList<>();
        for (File root : roots) {
            File[] children = root.listFiles(File::isDirectory);
            if (children == null) {
                continue;
            }
            for (File child : children) {
                String name = child.getName();
                if (name.startsWith(".") || names.contains(name)) {
                    continue;
                }
                if (findIndexForFolder(child) != null) {
                    names.add(name);
                }
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /**
     * Returns the directory that contains the counter's {@code index.html},
     * which is either {@code <root>/<name>/} (tosu layout) or
     * {@code <root>/<name>/overlay/} (Lua plugin layout).
     */
    public synchronized File findRootDir(String name) {
        if (!isValidName(name)) {
            return null;
        }
        for (File root : roots) {
            File base = new File(root, name);
            if (!base.isDirectory()) {
                continue;
            }
            File index = findIndexForFolder(base);
            if (index != null) {
                return index.getParentFile();
            }
        }
        return null;
    }

    /** Returns the folder that contains {@code index.html}, or null. */
    public synchronized File findBaseDir(String name) {
        return findRootDir(name);
    }

    /**
     * Resolves a static file of a counter. Returns null when the name or the
     * relative path is invalid or escapes the counter folder.
     */
    public synchronized File resolve(String name, String relative) {
        File rootDir = findRootDir(name);
        if (rootDir == null) {
            return null;
        }
        String path = relative == null ? "" : relative;
        if (path.isEmpty()) {
            path = "index.html";
        }
        try {
            File file = new File(rootDir, path).getCanonicalFile();
            String base = rootDir.getCanonicalPath() + File.separator;
            if (!file.getPath().equals(rootDir.getCanonicalPath()) && !file.getPath().startsWith(base)) {
                return null;
            }
            if (file.isDirectory()) {
                file = new File(file, "index.html").getCanonicalFile();
                if (!file.getPath().startsWith(base)) {
                    return null;
                }
            }
            return file.isFile() ? file : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** Returns the counter's metadata name (metadata.txt) or the folder name. */
    public synchronized String displayName(String name) {
        File base = findBaseDir(name);
        if (base != null) {
            File metadata = new File(base, "metadata.txt");
            if (metadata.isFile() && metadata.length() < 64 * 1024) {
                String value = readMetadataValue(metadata, "name");
                if (value != null && !value.isEmpty()) {
                    return value;
                }
            }
        }
        return name;
    }

    /** Returns the metadata author (metadata.txt) or an empty string. */
    public synchronized String displayAuthor(String name) {
        File base = findBaseDir(name);
        if (base != null) {
            File metadata = new File(base, "metadata.txt");
            if (metadata.isFile() && metadata.length() < 64 * 1024) {
                String value = readMetadataValue(metadata, "author");
                if (value != null) {
                    return value;
                }
            }
        }
        return "";
    }

    //region Install / delete

    /**
     * Downloads a counter zip and unpacks it into a new counter folder.
     *
     * @return null on success, or a human-readable error.
     */
    public synchronized String install(String name, String url) {
        if (!isValidName(name)) {
            return "Invalid counter name";
        }
        if (url == null || url.isEmpty()) {
            return "Missing url";
        }

        byte[] zip;
        try {
            zip = download(url);
        } catch (IOException e) {
            Log.w(TAG, "Counter download failed: " + e.getMessage());
            return "Download failed: " + e.getMessage();
        }

        File root = pickInstallRoot();
        if (root == null) {
            return "No writable plugin directory";
        }

        File temp = new File(root, ".install-" + name + "-" + System.currentTimeMillis());
        try {
            if (!temp.mkdirs()) {
                return "Cannot create folder";
            }

            if (!unzip(zip, temp)) {
                deleteRecursively(temp);
                return "Invalid zip archive";
            }
            flattenSingleFolder(temp);

            File index = findIndexForFolder(temp);
            if (index == null) {
                deleteRecursively(temp);
                return "Zip has no index.html";
            }

            File target = new File(root, name);
            if (target.exists()) {
                deleteRecursively(target);
            }
            if (!temp.renameTo(target)) {
                deleteRecursively(temp);
                return "Cannot move counter folder";
            }
            Log.i(TAG, "Installed counter " + name + " into " + target.getAbsolutePath());
            return null;
        } catch (Exception e) {
            deleteRecursively(temp);
            Log.e(TAG, "Counter install failed", e);
            return "Install failed: " + e.getMessage();
        }
    }

    /** Deletes a counter folder. Returns null on success or an error. */
    public synchronized String delete(String name) {
        if (!isValidName(name)) {
            return "Invalid counter name";
        }
        File base = findBaseDir(name);
        if (base == null) {
            return "Counter not found";
        }
        if (!deleteRecursively(base)) {
            return "Cannot delete counter";
        }
        return null;
    }

    private File pickInstallRoot() {
        for (File root : roots) {
            if (root == null) {
                continue;
            }
            if (!root.exists() && !root.mkdirs()) {
                continue;
            }
            if (root.isDirectory() && root.canWrite()) {
                return root;
            }
        }
        return null;
    }

    private byte[] download(String url) throws IOException {
        String current = url;
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            URL parsed = new URL(current);
            String protocol = parsed.getProtocol().toLowerCase(Locale.US);
            if (!"http".equals(protocol) && !"https".equals(protocol)) {
                throw new IOException("Unsupported protocol");
            }

            HttpURLConnection connection = (HttpURLConnection) parsed.openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("User-Agent", "osu-droid-plus-overlay");
            connection.setRequestProperty("Accept", "*/*");

            int code = connection.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307 || code == 308) {
                String location = connection.getHeaderField("Location");
                connection.disconnect();
                if (location == null) {
                    throw new IOException("Redirect without location");
                }
                current = new URL(parsed, location).toString();
                continue;
            }
            if (code < 200 || code >= 300) {
                connection.disconnect();
                throw new IOException("HTTP " + code);
            }

            long declared = connection.getContentLengthLong();
            if (declared > MAX_DOWNLOAD_BYTES) {
                connection.disconnect();
                throw new IOException("Archive too large");
            }

            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream output = new ByteArrayOutputStream(
                        declared > 0 ? (int) Math.min(declared, MAX_DOWNLOAD_BYTES) : 64 * 1024);
                byte[] buffer = new byte[16 * 1024];
                int read;
                int total = 0;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_DOWNLOAD_BYTES) {
                        throw new IOException("Archive too large");
                    }
                    output.write(buffer, 0, read);
                }
                return output.toByteArray();
            } finally {
                connection.disconnect();
            }
        }
        throw new IOException("Too many redirects");
    }

    private boolean unzip(byte[] archive, File target) {
        int entries = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++entries > MAX_ENTRIES) {
                    return false;
                }
                if (entry.isDirectory()) {
                    continue;
                }

                String path = sanitizeEntryName(entry.getName());
                if (path == null) {
                    return false;
                }

                File file = new File(target, path).getCanonicalFile();
                String rootPath = target.getCanonicalPath() + File.separator;
                if (!file.getPath().startsWith(rootPath)) {
                    return false;
                }

                File parent = file.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    return false;
                }

                try (FileOutputStream output = new FileOutputStream(file)) {
                    byte[] buffer = new byte[16 * 1024];
                    int read;
                    int total = 0;
                    while ((read = zip.read(buffer)) != -1) {
                        total += read;
                        if (total > MAX_FILE_BYTES) {
                            return false;
                        }
                        output.write(buffer, 0, read);
                    }
                }
            }
            return entries > 0;
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "Unzip failed: " + e.getMessage());
            return false;
        }
    }

    private static String sanitizeEntryName(String raw) {
        if (raw == null) {
            return null;
        }
        String path = raw.replace('\\', '/');
        while (path.startsWith("/")) {
            path = path.substring(1);
        }
        if (path.isEmpty() || path.indexOf('\0') >= 0) {
            return null;
        }
        String[] segments = path.split("/");
        StringBuilder clean = new StringBuilder();
        for (String segment : segments) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                if ("..".equals(segment)) {
                    return null;
                }
                continue;
            }
            if (clean.length() > 0) {
                clean.append('/');
            }
            clean.append(segment);
        }
        return clean.length() == 0 ? null : clean.toString();
    }

    /** Zips often wrap everything in one folder; move its children up. */
    private static void flattenSingleFolder(File folder) {
        File[] children = folder.listFiles();
        if (children == null || children.length != 1 || !children[0].isDirectory()) {
            return;
        }
        if (findIndexForFolder(folder) != null) {
            return;
        }
        File child = children[0];
        File[] inner = child.listFiles();
        if (inner == null) {
            return;
        }
        for (File file : inner) {
            if (!file.renameTo(new File(folder, file.getName()))) {
                return;
            }
        }
        child.delete();
    }

    //endregion

    //region Settings

    /**
     * Returns {@code {settings: [...definitions], values: {...}}} for a counter.
     * Definitions come from the counter's {@code settings.json}, values from the
     * app's private storage.
     */
    public synchronized JsonObject settings(String name) {
        JsonObject result = new JsonObject();
        result.add("settings", readSettingsDefinitions(name));
        result.add("values", readSettingsValues(name));
        return result;
    }

    public synchronized JsonArray readSettingsDefinitions(String name) {
        File base = findBaseDir(name);
        if (base == null) {
            return new JsonArray();
        }
        File file = new File(base, "settings.json");
        if (!file.isFile() || file.length() > 1024 * 1024) {
            return new JsonArray();
        }
        try (FileInputStream input = new FileInputStream(file)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            JsonElement parsed = JsonParser.parseString(output.toString("UTF-8"));
            return parsed.isJsonArray() ? parsed.getAsJsonArray() : new JsonArray();
        } catch (Exception e) {
            Log.w(TAG, "Cannot read settings.json for " + name + ": " + e.getMessage());
            return new JsonArray();
        }
    }

    public synchronized JsonObject readSettingsValues(String name) {
        File file = new File(settingsDir(), safeFileName(name) + ".json");
        if (!file.isFile() || file.length() > 1024 * 1024) {
            return new JsonObject();
        }
        try (FileInputStream input = new FileInputStream(file)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            JsonElement parsed = JsonParser.parseString(output.toString("UTF-8"));
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
        } catch (Exception e) {
            return new JsonObject();
        }
    }

    /**
     * Saves a tosu payload ({@code [{uniqueID, value}, ...]}) for a counter.
     * Unknown ids are ignored, matching tosu. Returns null on success.
     */
    public synchronized String saveSettings(String name, JsonArray payload) {
        if (!isValidName(name)) {
            return "Invalid counter name";
        }
        if (payload == null) {
            return "Invalid payload";
        }

        JsonArray definitions = readSettingsDefinitions(name);
        JsonObject values = readSettingsValues(name);

        for (JsonElement item : payload) {
            if (!item.isJsonObject()) {
                continue;
            }
            JsonObject setting = item.getAsJsonObject();
            String uniqueId = normalizeUniqueId(optString(setting, "uniqueID"));
            if (uniqueId.isEmpty()) {
                continue;
            }

            JsonObject definition = null;
            for (JsonElement candidate : definitions) {
                if (candidate.isJsonObject()
                        && uniqueId.equals(normalizeUniqueId(optString(candidate.getAsJsonObject(), "uniqueID")))) {
                    definition = candidate.getAsJsonObject();
                    break;
                }
            }
            if (definition == null) {
                continue;
            }

            String type = optString(definition, "type").toLowerCase(Locale.US);
            JsonElement value = setting.get("value");

            switch (type) {
                case "number": {
                    double number = 0;
                    try {
                        if (value != null && value.isJsonPrimitive()) {
                            number = value.getAsDouble();
                        } else if (value != null) {
                            number = Double.parseDouble(value.toString());
                        }
                    } catch (Exception ignored) {
                    }
                    if (!Double.isFinite(number)) {
                        number = 0;
                    }
                    values.addProperty(uniqueId, number);
                    break;
                }
                case "checkbox": {
                    boolean checked = value != null && value.isJsonPrimitive()
                            ? ("true".equalsIgnoreCase(value.getAsString()) || value.getAsBoolean())
                            : false;
                    values.addProperty(uniqueId, checked);
                    break;
                }
                default:
                    if (value != null) {
                        values.add(uniqueId, value);
                    }
            }
        }

        try {
            File dir = settingsDir();
            if (!dir.exists() && !dir.mkdirs()) {
                return "Cannot create settings folder";
            }
            File file = new File(dir, safeFileName(name) + ".json");
            try (FileOutputStream output = new FileOutputStream(file)) {
                output.write(values.toString().getBytes(StandardCharsets.UTF_8));
            }
            return null;
        } catch (IOException e) {
            Log.e(TAG, "Cannot save settings for " + name, e);
            return "Cannot save settings";
        }
    }

    private File settingsDir() {
        return new File(context.getFilesDir(), SETTINGS_DIR);
    }

    //endregion

    //region Helpers

    public static boolean isValidName(String name) {
        if (name == null || name.isEmpty() || name.length() > 64) {
            return false;
        }
        if (".".equals(name) || "..".equals(name)) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean allowed = (c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == ' ' || c == '.' || c == '_' || c == '-';
            if (!allowed) {
                return false;
            }
        }
        return true;
    }

    private static String safeFileName(String name) {
        return name.replaceAll("[^A-Za-z0-9._ -]", "_");
    }

    private static String normalizeUniqueId(String value) {
        return value == null ? "" : value.replaceAll("[^A-Za-z0-9]", "");
    }

    private static String optString(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    private static File findIndexForFolder(File folder) {
        File index = new File(folder, "index.html");
        if (index.isFile()) {
            return index;
        }
        index = new File(new File(folder, "overlay"), "index.html");
        return index.isFile() ? index : null;
    }

    private static String readMetadataValue(File file, String key) {
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] data = new byte[(int) Math.min(file.length(), 64 * 1024)];
            int read = input.read(data);
            if (read <= 0) {
                return null;
            }
            String text = new String(data, 0, read, StandardCharsets.UTF_8);
            for (String line : text.split("\\r?\\n")) {
                int colon = line.indexOf(':');
                if (colon < 0) {
                    continue;
                }
                if (key.equalsIgnoreCase(line.substring(0, colon).trim())) {
                    return line.substring(colon + 1).replace("##", "").trim();
                }
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    private static boolean deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return true;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        return file.delete();
    }

    //endregion
}

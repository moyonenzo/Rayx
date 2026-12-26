package nzlz;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Only per-block preferences and display settings are persistent. */
public final class Preferences {
    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    public static final int[] PALETTE = {
        0x00E5FF, 0xB388FF, 0xFF598B, 0xFFD54F, 0x58F5A0, 0xFF874B,
        0x478CFF, 0xEE67FF, 0xFF4141, 0xC6FF44, 0x20BFA9, 0xFFFFFF
    };
    public record Entry(int color, boolean enabled) {
        public Entry enabled(boolean value) { return new Entry(color, value); }
        public Entry color(int value) { return new Entry(value & 0xFFFFFF, enabled); }
    }

    private final Map<String, Entry> blocks = new LinkedHashMap<>();
    private int range = 32, glow = 70;
    private double width = 2.0;

    public Map<String, Entry> blocks() { return Collections.unmodifiableMap(blocks); }
    public int range() { return range; }
    public int glow() { return glow; }
    public double width() { return width; }
    public void range(int value) { range = Math.clamp(value, 8, 64); }
    public void glow(int value) { glow = Math.clamp(value, 0, 100); }
    public void width(double value) { width = Double.isFinite(value) ? Math.clamp(value, 1, 6) : 2; }

    public static String hex(int color) { return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF); }
    public static OptionalInt parse(String raw) {
        return raw != null && HEX.matcher(raw).matches()
            ? OptionalInt.of(Integer.parseInt(raw.substring(1), 16)) : OptionalInt.empty();
    }
    public static String fold(String text) {
        return MARKS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }
    public boolean add(String id) {
        if (!ID.matcher(id).matches() || blocks.containsKey(id)) return false;
        blocks.put(id, new Entry(PALETTE[blocks.size() % PALETTE.length], true));
        return true;
    }
    public void update(String id, Entry entry) { blocks.replace(id, entry); }
    public void remove(String id) { blocks.remove(id); }
    public void all(boolean enabled) { blocks.replaceAll((id, old) -> old.enabled(enabled)); }

    private static JsonPrimitive field(JsonObject obj, String key) {
        JsonElement element = obj.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsJsonPrimitive() : new JsonPrimitive("");
    }
    private static double number(JsonObject obj, String key, double fallback) {
        JsonPrimitive p = field(obj, key);
        return p.isNumber() && Double.isFinite(p.getAsDouble()) ? p.getAsDouble() : fallback;
    }
    private static boolean bool(JsonObject obj) {
        JsonPrimitive p = field(obj, "enabled");
        return !p.isBoolean() || p.getAsBoolean();
    }

    public static Preferences load(Path file) throws IOException {
        Preferences result = new Preferences();
        if (!Files.exists(file)) return result;
        try (var reader = Files.newBufferedReader(file)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (!root.isJsonObject()) return result;
            JsonObject obj = root.getAsJsonObject();
            result.range((int) number(obj, "range", result.range));
            result.width(number(obj, "width", result.width));
            result.glow((int) number(obj, "glow", result.glow));
            if (obj.has("blocks") && obj.get("blocks").isJsonObject()) {
                obj.getAsJsonObject("blocks").entrySet().forEach(pair -> {
                    String id = pair.getKey();
                    if (!pair.getValue().isJsonObject() || !result.add(id)) return;
                    JsonObject data = pair.getValue().getAsJsonObject();
                    int color = parse(field(data, "color").getAsString()).orElse(result.blocks.get(id).color);
                    result.update(id, new Entry(color, bool(data)));
                });
            }
        } catch (JsonParseException | NumberFormatException badJson) {
            // Keep a copy before any future save replaces an unreadable file.
            Files.copy(file, file.resolveSibling(file.getFileName() + ".invalid-" + System.currentTimeMillis()));
        }
        return result;
    }

    public void save(Path file) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        JsonObject obj = new JsonObject();
        obj.addProperty("range", range);
        obj.addProperty("width", width);
        obj.addProperty("glow", glow);
        JsonObject entries = new JsonObject();
        blocks.forEach((id, entry) -> {
            JsonObject data = new JsonObject();
            data.addProperty("color", hex(entry.color));
            data.addProperty("enabled", entry.enabled);
            entries.add(id, data);
        });
        obj.add("blocks", entries);
        Path temp = Files.createTempFile(dir, "rayx-", ".tmp");
        try {
            Files.writeString(temp, JSON.toJson(obj) + "\n");
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}

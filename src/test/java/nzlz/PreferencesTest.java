package nzlz;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PreferencesTest {
    @TempDir Path temp;
    static final String ORE = "minecraft:diamond_ore";
    static final String DEEP = "minecraft:deepslate_diamond_ore";

    @Test void colors() {
        for (String invalid : new String[]{null, "", "#123", "00E5FF", "#FFAAX0", "#12345678", " #000000"}) {
            assertTrue(Preferences.parse(invalid).isEmpty());
        }
        assertEquals(0x00e5ff, Preferences.parse("#00e5Ff").orElseThrow());
        assertEquals("#000005", Preferences.hex(5));
        assertEquals("#FFFFFF", Preferences.hex(0xffffff));
    }
    @Test void duplicateDoesNotReplaceOrEnable() {
        var p = new Preferences();
        assertTrue(p.add(ORE));
        var saved = new Preferences.Entry(0x112233, false);
        p.update(ORE, saved);
        assertFalse(p.add(ORE));
        assertTrue(p.add(DEEP));
        assertEquals(saved, p.blocks().get(ORE));
        assertEquals(2, p.blocks().size());
        p.all(true);
        assertEquals(0x112233, p.blocks().get(ORE).color());
        p.remove(DEEP);
        assertFalse(p.blocks().containsKey(DEEP));
    }
    @Test void roundTripAndOverwrite() throws Exception {
        Path file = temp.resolve("config/rayx.json");
        var p = Preferences.load(file);
        assertEquals(32, p.range());
        assertEquals(2, p.width());
        assertTrue(p.blocks().isEmpty());
        p.add(ORE); p.add(DEEP);
        p.range(16); p.width(3.5); p.glow(0);
        p.update(DEEP, new Preferences.Entry(0xB388FF, false));
        p.save(file);
        var q = Preferences.load(file);
        assertEquals(p.blocks(), q.blocks());
        assertEquals(16, q.range());
        assertEquals(3.5, q.width());
        assertEquals(0, q.glow());
        q.remove(ORE);
        q.save(file);
        assertEquals(q.blocks(), Preferences.load(file).blocks());
    }
    @Test void recoverIndependentEntries() throws Exception {
        Path file = temp.resolve("rayx.json");
        Files.writeString(file, """
            {"range":900,"glow":-7,"width":"bad","blocks":{
             "missing:ore":{"color":"#0102ab","enabled":false},
             "bad id":{},"bad:type":[],"minecraft:diamond_ore":{"color":10},
             "minecraft:deepslate_diamond_ore":{"color":"#B388FF"}}}
            """);
        var p = Preferences.load(file);
        assertEquals(64,p.range()); assertEquals(0,p.glow()); assertEquals(2,p.width());
        assertEquals(3, p.blocks().size());
        assertEquals(new Preferences.Entry(0x0102AB,false), p.blocks().get("missing:ore"));
        assertEquals(0xB388FF, p.blocks().get(DEEP).color());
        p.save(file);
        assertEquals(p.blocks(), Preferences.load(file).blocks());
    }
    @Test void truncatedFile() throws Exception {
        Path file = temp.resolve("rayx.json");
        Files.writeString(file, "{\"blocks\":");
        assertTrue(Preferences.load(file).blocks().isEmpty());
        try (var files = Files.list(temp)) { assertEquals(2, files.count()); }
    }
    @Test void search() {
        assertTrue(Preferences.fold("Minerai de DIAMANT des abîmes").contains("diamant"));
        assertTrue(Preferences.fold("abîmes").contains("abimes"));
        assertTrue(Preferences.fold(ORE).contains("diamond_ore"));
        assertTrue(Preferences.fold(DEEP).contains("diamond_ore"));
    }
}

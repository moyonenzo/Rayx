package nzlz;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DistributionTest {
    private final ZipFile mod = new ZipFile(System.getProperty("rayx.jar"));
    private final String game = System.getProperty("rayx.game");

    DistributionTest() throws IOException {}

    @AfterEach void close() throws IOException { mod.close(); }

    private String read(String path) throws IOException {
        var entry = mod.getEntry(path);
        assertNotNull(entry, path);
        try (var in = mod.getInputStream(entry)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private JsonObject json(String path) throws IOException {
        String data = read(path);
        assertFalse(data.contains("${"), path);
        return JsonParser.parseString(data).getAsJsonObject();
    }

    @Test void onlyClientEntrypointsAndMixins() throws Exception {
        var manifest = json("fabric.mod.json");
        assertEquals("client", manifest.get("environment").getAsString());
        assertEquals("rayx", manifest.get("id").getAsString());
        assertEquals(System.getProperty("rayx.version"), manifest.get("version").getAsString());
        var entrypoints = manifest.getAsJsonObject("entrypoints");
        assertEquals(java.util.Set.of("client"), entrypoints.keySet());
        assertEquals("nzlz.RayxClient", entrypoints.getAsJsonArray("client").get(0).getAsString());
        var depends = manifest.getAsJsonObject("depends");
        assertEquals(">=" + System.getProperty("rayx.fabric"), depends.get("fabric-api").getAsString());
        assertTrue(net.fabricmc.loader.api.metadata.version.VersionPredicate
            .parse(depends.get("minecraft").getAsString())
            .test(net.fabricmc.loader.api.Version.parse(game)));
        var mixins = json(manifest.getAsJsonArray("mixins").get(0).getAsString());
        assertFalse(mixins.has("server") || mixins.has("mixins"));
        assertEquals("JAVA_25", mixins.get("compatibilityLevel").getAsString());
        assertEquals(2, mixins.getAsJsonArray("client").size());
        for (var name : mixins.getAsJsonArray("client")) {
            String type = mixins.get("package").getAsString() + "." + name.getAsString();
            assertNotNull(mod.getEntry(type.replace('.', '/') + ".class"));
        }
        assertNotNull(mod.getEntry(manifest.get("accessWidener").getAsString()));
        assertTrue(mod.stream().noneMatch(entry -> entry.getName().matches(".*(ExampleMixin|Test|datagen).*")));
    }

    @Test void translationsAndShaderDialect() throws IOException {
        String root = "assets/rayx/";
        var fr = json(root + "lang/fr_fr.json");
        assertTrue(fr.size() > 30);
        assertEquals(fr.keySet(), json(root + "lang/en_us.json").keySet());
        String vs = read(root + "shaders/core/neon.vsh");
        String fs = read(root + "shaders/core/neon.fsh");
        boolean legacy = game.startsWith("26.1") || game.equals("26.2");
        assertEquals(legacy, vs.contains("#moj_import"));
        assertEquals(!legacy, vs.contains("#include"));
        assertEquals(legacy, vs.contains("gl_VertexID"));
        assertEquals(!legacy, vs.contains("gl_VertexIndex"));
        assertEquals(!legacy, fs.contains("layout(location"));
        assertTrue(fs.contains("gl_FragDepth = coverage;"));
    }
}

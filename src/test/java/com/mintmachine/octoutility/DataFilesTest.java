package com.mintmachine.octoutility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mintmachine.octoutility.build.BuildState;

/** The resource files: they parse, and they agree with the ids and text keys the code uses. */
class DataFilesTest {
    private static JsonObject read(String path) throws IOException {
        InputStream in = DataFilesTest.class.getResourceAsStream("/" + path);
        assertNotNull(in, "missing " + path);
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @Test
    void everyTextKeyInTheCodeHasEnglishText() throws IOException {
        JsonObject lang = read("assets/octo_arms_utility/lang/en_us.json");
        Set<String> used = new TreeSet<>();
        Pattern key = Pattern.compile(
                "\"((?:item\\.|key\\.)?octo_arms_utility[a-z_.]*|key\\.categories\\.octo_arms_utility)\"");
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator) {
                Matcher m = key.matcher(Files.readString(p));
                while (m.find()) {
                    String k = m.group(1);
                    if (k.endsWith(".")) {
                        continue;
                    } // a prefix the code adds to
                    used.add(k);
                }
            }
        }
        for (BuildState s : BuildState.values()) {
            used.add(s.key());
        }
        used.remove("octo_arms_utility"); // the mod id itself
        Set<String> missing = new TreeSet<>(used);
        missing.removeIf(lang::has);
        assertTrue(missing.isEmpty(), "no English text for " + missing);
        assertTrue(used.size() > 20, "the key scan found too little: " + used);
    }

    @Test
    void theArmRecipeAndTheFittingRecipe() throws IOException {
        JsonObject arm = read("data/octo_arms_utility/recipe/schematic_arm.json");
        assertEquals(
                "octo_arms_utility:schematic_arm",
                arm.getAsJsonObject("result").get("id").getAsString());
        for (String row : new String[] {" S ", "PAP", " C "}) {
            assertTrue(arm.getAsJsonArray("pattern").toString().contains(row));
        }
        JsonObject fit = read("data/octo_arms_utility/recipe/fit_module.json");
        assertEquals("octo_arms_utility:fit_module", fit.get("type").getAsString());
    }

    @Test
    void backpacksAreOptionalTagEntries() throws IOException {
        JsonObject tag = read("data/octo_arms_utility/tags/item/backpacks.json");
        assertFalse(tag.get("replace").getAsBoolean());
        for (JsonElement e : tag.getAsJsonArray("values")) {
            assertFalse(
                    e.getAsJsonObject().get("required").getAsBoolean(),
                    "a missing backpack mod must not break the tag: " + e);
        }
    }

    @Test
    void otherModsFlightGearIsOptional() throws IOException {
        for (JsonElement e :
                read("data/octo_arms_utility/tags/item/flight_gear.json").getAsJsonArray("values")) {
            if (e.isJsonPrimitive()) {
                assertEquals("minecraft:elytra", e.getAsString());
            } else {
                assertFalse(
                        e.getAsJsonObject().get("required").getAsBoolean(),
                        "a missing mod must not break the tag: " + e);
            }
        }
    }

    @Test
    void theAccessTransformerIsDeclared() throws IOException {
        String toml = Files.readString(Path.of("src/main/templates/META-INF/neoforge.mods.toml"));
        assertTrue(toml.contains("file=\"META-INF/accesstransformer.cfg\""));
        String at = Files.readString(Path.of("src/main/resources/META-INF/accesstransformer.cfg"));
        assertTrue(at.contains(
                "public net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate palettes"));
    }

    @Test
    void theItemHasAModelAndATexture() throws IOException {
        JsonObject model = read("assets/octo_arms_utility/models/item/schematic_arm.json");
        assertEquals(
                "octo_arms_utility:item/schematic_arm",
                model.getAsJsonObject("textures").get("layer0").getAsString());
        assertNotNull(
                DataFilesTest.class.getResourceAsStream("/assets/octo_arms_utility/textures/item/schematic_arm.png"));
    }
}

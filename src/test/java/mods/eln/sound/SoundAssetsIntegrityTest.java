package mods.eln.sound;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integrity tests for {@code assets/eln/sounds.json}, {@code assets/eln/sounds/*.ogg},
 * {@link ElnSoundKey}, and {@link SoundRegistries}.
 */
class SoundAssetsIntegrityTest {

    private static final Path ASSETS_ELN = Path.of("src", "main", "resources", "assets", "eln");
    private static final Path SOUNDS_JSON = ASSETS_ELN.resolve("sounds.json");
    private static final Path SOUNDS_DIR = ASSETS_ELN.resolve("sounds");
    private static final Path SOUND_REGISTRIES_JAVA =
            Path.of("src", "main", "java", "mods", "eln", "sound", "SoundRegistries.java");
    private static final Path ELN_MOD_JAVA =
            Path.of("src", "main", "java", "mods", "eln", "ElnMod.java");

    private static final Pattern VALID_RESOURCE_PATH = Pattern.compile("^[a-z0-9_.-]+$");
    private static final Pattern REGISTER_SOUND_CALL =
            Pattern.compile("registerSound\\(\\s*ElnSoundKey\\.([A-Z0-9_]+)\\s*\\)");

    @Test
    void soundsJsonParsesAndReferencesValidLowercaseOggFiles() throws IOException {
        assertTrue(Files.isRegularFile(SOUNDS_JSON), "Missing sounds.json at " + SOUNDS_JSON);
        assertTrue(Files.isDirectory(SOUNDS_DIR), "Missing sounds directory at " + SOUNDS_DIR);

        JsonObject root = readJsonObject(SOUNDS_JSON);
        assertFalse(root.entrySet().isEmpty(), "sounds.json must not be empty");

        Set<String> referencedOggs = new HashSet<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String key = entry.getKey();
            assertTrue(VALID_RESOURCE_PATH.matcher(key).matches(),
                    "Sound event key must be strict lowercase [a-z0-9_.-]+: " + key);
            assertEquals(key.toLowerCase(Locale.ROOT), key,
                    "Sound event key must not contain uppercase characters: " + key);

            assertTrue(entry.getValue().isJsonObject(), "Sound entry must be JSON object: " + key);
            JsonObject soundDef = entry.getValue().getAsJsonObject();
            assertTrue(soundDef.has("sounds") && soundDef.get("sounds").isJsonArray(),
                    "Sound entry missing 'sounds' array: " + key);

            JsonArray soundsArray = soundDef.getAsJsonArray("sounds");
            assertFalse(soundsArray.isEmpty(), "Sound entry 'sounds' array must not be empty: " + key);

            for (JsonElement elem : soundsArray) {
                String name = elem.isJsonObject()
                        ? elem.getAsJsonObject().get("name").getAsString()
                        : elem.getAsString();
                assertNotNull(name, "Missing sound name in " + key);
                assertTrue(name.startsWith("eln:"),
                        "Sound resource must use 'eln:' namespace in " + key + ": " + name);

                String pathPart = name.substring("eln:".length());
                assertTrue(VALID_RESOURCE_PATH.matcher(pathPart).matches(),
                        "Sound file reference must be strict lowercase [a-z0-9_.-]+: " + name);

                Path oggPath = SOUNDS_DIR.resolve(pathPart + ".ogg");
                assertTrue(Files.isRegularFile(oggPath),
                        "Missing .ogg file referenced by '" + key + "': " + oggPath);
                assertTrue(Files.size(oggPath) > 0, "Empty .ogg file: " + oggPath);
                referencedOggs.add(pathPart + ".ogg");
            }
        }

        // Verify all .ogg files in sounds/ are strict lowercase and referenced in sounds.json
        Set<String> actualOggs = new HashSet<>();
        try (Stream<Path> files = Files.walk(SOUNDS_DIR)) {
            files.filter(Files::isRegularFile).forEach(path -> {
                String fileName = path.getFileName().toString();
                assertTrue(fileName.endsWith(".ogg"), "Unexpected non-.ogg file in sounds/: " + path);
                String stem = fileName.substring(0, fileName.length() - ".ogg".length());
                assertTrue(VALID_RESOURCE_PATH.matcher(stem).matches(),
                        "Sound filename must be strict lowercase [a-z0-9_.-]+: " + fileName);
                assertEquals(fileName.toLowerCase(Locale.ROOT), fileName,
                        "Sound filename must not contain uppercase letters: " + fileName);
                actualOggs.add(fileName);
            });
        }

        assertEquals(referencedOggs, actualOggs,
                "All .ogg files in sounds/ must match the files referenced in sounds.json");
    }

    @Test
    void fuelGeneratorSoundIsPreservedWithoutDuplicateInSoundRegistries() throws IOException {
        JsonObject root = readJsonObject(SOUNDS_JSON);
        assertTrue(root.has(ElnSoundKey.FUEL_GENERATOR.getKey()),
                "sounds.json must preserve 'fuel_generator' key");

        JsonObject fuelGen = root.getAsJsonObject(ElnSoundKey.FUEL_GENERATOR.getKey());
        assertEquals("subtitle.eln.fuel_generator", fuelGen.get("subtitle").getAsString());
        assertTrue(Files.isRegularFile(SOUNDS_DIR.resolve("fuel_generator.ogg")),
                "fuel_generator.ogg must exist");

        assertTrue(ElnSoundKey.FUEL_GENERATOR.isRegisteredInModRegistries());

        String soundRegistriesSource = Files.readString(SOUND_REGISTRIES_JAVA, StandardCharsets.UTF_8);
        Set<String> registeredEnums = extractRegisteredEnumNames(soundRegistriesSource);
        assertFalse(registeredEnums.contains(ElnSoundKey.FUEL_GENERATOR.name()),
                "SoundRegistries must NOT register FUEL_GENERATOR to avoid duplicate eln:fuel_generator");
        assertTrue(soundRegistriesSource.contains("ModRegistries.FUEL_GENERATOR_SOUND"),
                "SoundRegistries should expose a delegating getter for ModRegistries.FUEL_GENERATOR_SOUND");
    }

    @Test
    void soundRegistriesAndCatalogMatchAllEntriesInSoundsJson() throws IOException {
        JsonObject root = readJsonObject(SOUNDS_JSON);
        Set<String> jsonKeys = new HashSet<>(root.keySet());
        Set<String> catalogKeys = ElnSoundKey.allKeys();

        assertEquals(jsonKeys, catalogKeys,
                "ElnSoundKey catalog must exactly match keys in sounds.json");

        String soundRegistriesSource = Files.readString(SOUND_REGISTRIES_JAVA, StandardCharsets.UTF_8);
        Set<String> registeredEnumNames = extractRegisteredEnumNames(soundRegistriesSource);

        Set<String> expectedEnumNames = new HashSet<>();
        for (ElnSoundKey soundKey : ElnSoundKey.values()) {
            if (!soundKey.isRegisteredInModRegistries()) {
                expectedEnumNames.add(soundKey.name());
            }
        }

        assertEquals(expectedEnumNames, registeredEnumNames,
                "SoundRegistries must register every ElnSoundKey except those in ModRegistries");

        String elnModSource = Files.readString(ELN_MOD_JAVA, StandardCharsets.UTF_8);
        assertTrue(elnModSource.contains("SoundRegistries.register(modEventBus)"),
                "ElnMod must register SoundRegistries on modEventBus");
    }

    private static Set<String> extractRegisteredEnumNames(String source) {
        Set<String> names = new HashSet<>();
        Matcher matcher = REGISTER_SOUND_CALL.matcher(source);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    private static JsonObject readJsonObject(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}

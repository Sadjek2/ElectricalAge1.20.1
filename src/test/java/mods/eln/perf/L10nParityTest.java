package mods.eln.perf;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class L10nParityTest {
    private static final Gson GSON = new Gson();
    private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();

    @Test
    void enUsAndRuRuHaveFullKeyParityAndNonEmptyValues() throws Exception {
        Path enPath = Path.of("src/main/resources/assets/eln/lang/en_us.json");
        Path ruPath = Path.of("src/main/resources/assets/eln/lang/ru_ru.json");
        assertTrue(Files.exists(enPath), "en_us.json must exist");
        assertTrue(Files.exists(ruPath), "ru_ru.json must exist");

        Map<String, String> en = GSON.fromJson(Files.readString(enPath, StandardCharsets.UTF_8), MAP_TYPE);
        Map<String, String> ru = GSON.fromJson(Files.readString(ruPath, StandardCharsets.UTF_8), MAP_TYPE);
        assertNotNull(en);
        assertNotNull(ru);
        assertFalse(en.isEmpty());

        Set<String> missingInRu = new TreeSet<>(en.keySet());
        missingInRu.removeAll(ru.keySet());
        assertTrue(missingInRu.isEmpty(), "Keys missing in ru_ru.json: " + missingInRu);

        Set<String> missingInEn = new TreeSet<>(ru.keySet());
        missingInEn.removeAll(en.keySet());
        assertTrue(missingInEn.isEmpty(), "Keys missing in en_us.json: " + missingInEn);

        for (Map.Entry<String, String> e : en.entrySet()) {
            assertNotNull(e.getValue(), "Null value in en_us.json for " + e.getKey());
            assertFalse(e.getValue().isBlank(), "Blank value in en_us.json for " + e.getKey());
        }
        for (Map.Entry<String, String> e : ru.entrySet()) {
            assertNotNull(e.getValue(), "Null value in ru_ru.json for " + e.getKey());
            assertFalse(e.getValue().isBlank(), "Blank value in ru_ru.json for " + e.getKey());
        }
    }
}

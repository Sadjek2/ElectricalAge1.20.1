package mods.eln.sound;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mods.eln.core.ModRegistries;
import net.minecraft.SharedConstants;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Independent QA tests verifying asset parity, binary Ogg/Vorbis headers,
 * server/client bytecode isolation, attenuation edge cases, and looped sound lifecycle.
 */
class SoundSystemIndependentTest {

    private static final float EPS = 1e-6f;
    private static final Path SOUNDS_JSON = Path.of("src", "main", "resources", "assets", "eln", "sounds.json");
    private static final Path SOUNDS_DIR = Path.of("src", "main", "resources", "assets", "eln", "sounds");
    private static final Path REF_RESOURCES = Path.of("reference", "eln-1.7.10", "src", "main", "resources");

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void allOggAssetsHaveValidOggSAndVorbisHeadersAndMatch1710ReferenceByteForByte()
            throws IOException, NoSuchAlgorithmException {
        assertTrue(Files.isDirectory(SOUNDS_DIR), "Missing sounds directory");

        Map<String, Path> portByNormalizedName = new HashMap<>();
        try (Stream<Path> walk = Files.walk(SOUNDS_DIR)) {
            walk.filter(Files::isRegularFile).forEach(p -> {
                String fileName = p.getFileName().toString();
                assertTrue(fileName.endsWith(".ogg"), "Non-.ogg file in sounds directory: " + fileName);
                assertEquals(fileName.toLowerCase(Locale.ROOT), fileName,
                        "Sound file must be strictly lowercase: " + fileName);
                assertTrue(fileName.matches("^[a-z0-9_.-]+\\.ogg$"),
                        "Invalid ResourceLocation characters in sound filename: " + fileName);
                portByNormalizedName.put(normalizeOggStem(fileName), p);
            });
        }
        assertEquals(43, portByNormalizedName.size(), "Expected 43 ported .ogg assets");

        Map<String, Path> refByNormalizedName = new HashMap<>();
        boolean hasReference = Files.isDirectory(REF_RESOURCES);
        if (hasReference) {
            try (Stream<Path> walk = Files.walk(REF_RESOURCES)) {
                walk.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".ogg"))
                        .forEach(p -> {
                            String normalized = normalizeOggStem(p.getFileName().toString());
                            refByNormalizedName.put(normalized, p);
                        });
            }
            assertTrue(refByNormalizedName.keySet().containsAll(portByNormalizedName.keySet()),
                    "Every ported .ogg must exist in 1.7.10 reference resources");
        }

        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        for (Map.Entry<String, Path> entry : portByNormalizedName.entrySet()) {
            byte[] portBytes = Files.readAllBytes(entry.getValue());

            assertTrue(portBytes.length >= 36, "Ogg file too short: " + entry.getValue());
            assertEquals('O', (char) portBytes[0], "Missing OggS magic byte 0 in " + entry.getValue());
            assertEquals('g', (char) portBytes[1], "Missing OggS magic byte 1 in " + entry.getValue());
            assertEquals('g', (char) portBytes[2], "Missing OggS magic byte 2 in " + entry.getValue());
            assertEquals('S', (char) portBytes[3], "Missing OggS magic byte 3 in " + entry.getValue());
            assertTrue(containsVorbisIdentificationHeader(portBytes),
                    "Missing Vorbis identification header (0x01 + 'vorbis') in " + entry.getValue());

            if (hasReference) {
                byte[] refBytes = Files.readAllBytes(refByNormalizedName.get(entry.getKey()));
                byte[] portHash = sha256.digest(portBytes);
                byte[] refHash = sha256.digest(refBytes);
                assertArrayEquals(refHash, portHash,
                        "Byte-for-byte mismatch vs 1.7.10 reference for " + entry.getValue().getFileName());
            }
        }
    }

    @Test
    void soundsJsonCatalogAndRegistriesHaveCompleteParityWithoutDuplicateFuelGenerator() throws IOException {
        JsonObject root;
        try (Reader reader = Files.newBufferedReader(SOUNDS_JSON, StandardCharsets.UTF_8)) {
            root = JsonParser.parseReader(reader).getAsJsonObject();
        }

        assertEquals(43, root.size(), "sounds.json must declare all 43 sound events");
        assertEquals(root.keySet(), ElnSoundKey.allKeys());
        assertThrows(UnsupportedOperationException.class, () -> ElnSoundKey.allKeys().add("illegal"));

        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            JsonArray sounds = entry.getValue().getAsJsonObject().getAsJsonArray("sounds");
            assertEquals(1, sounds.size(), "Expected 1 sound entry for " + entry.getKey());
            JsonObject def = sounds.get(0).getAsJsonObject();
            assertEquals("eln:" + entry.getKey(), def.get("name").getAsString());
            assertFalse(def.get("stream").getAsBoolean(), "Expected non-streaming sound for " + entry.getKey());
        }

        Set<String> registeredKeys = SoundRegistries.getRegisteredKeys();
        assertEquals(42, registeredKeys.size(), "SoundRegistries must register 42 events (excluding fuel_generator)");
        assertFalse(registeredKeys.contains("fuel_generator"),
                "SoundRegistries must not duplicate eln:fuel_generator");
        assertThrows(UnsupportedOperationException.class, () -> registeredKeys.add("illegal"));

        assertSame(ModRegistries.FUEL_GENERATOR_SOUND, SoundRegistries.getFuelGeneratorSound());
        assertSame(ModRegistries.FUEL_GENERATOR_SOUND,
                SoundRegistries.findByKey("fuel_generator").orElseThrow());

        for (ElnSoundKey key : ElnSoundKey.values()) {
            assertTrue(SoundRegistries.findByKey(key.getKey()).isPresent(),
                    "Missing lookup for sound key: " + key.getKey());
        }
        assertTrue(SoundRegistries.findByKey(null).isEmpty());
        assertTrue(SoundRegistries.findByKey("").isEmpty());
        assertTrue(SoundRegistries.findByKey("non_existent_sound").isEmpty());
        assertTrue(SoundRegistries.findByKey("FUEL_GENERATOR").isEmpty());
    }

    @Test
    void serverCommonSoundClassesContainNoClientReferencesInSourceOrBytecode() throws IOException {
        List<Class<?>> serverSafeClasses = List.of(
                ElnSoundKey.class,
                SoundAttenuation.class,
                SoundAttenuation.RangePreset.class,
                SoundRegistries.class
        );
        List<String> forbiddenBytecodeDescriptors = List.of(
                "net/minecraft/client/",
                "net/minecraftforge/client/",
                "net/minecraftforge/api/distmarker/Dist"
        );

        for (Class<?> clazz : serverSafeClasses) {
            String resourceName = clazz.getName().replace('.', '/') + ".class";
            try (InputStream in = clazz.getClassLoader().getResourceAsStream(resourceName)) {
                assertTrue(in != null, "Missing class bytecode resource: " + resourceName);
                String bytecodeText = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
                for (String forbidden : forbiddenBytecodeDescriptors) {
                    assertFalse(bytecodeText.contains(forbidden),
                            clazz.getSimpleName() + " bytecode must not reference " + forbidden);
                }
            }
        }

        List<Path> serverSafeSources = List.of(
                Path.of("src", "main", "java", "mods", "eln", "sound", "ElnSoundKey.java"),
                Path.of("src", "main", "java", "mods", "eln", "sound", "SoundAttenuation.java"),
                Path.of("src", "main", "java", "mods", "eln", "sound", "SoundRegistries.java")
        );
        for (Path sourcePath : serverSafeSources) {
            String src = Files.readString(sourcePath, StandardCharsets.UTF_8);
            assertFalse(src.contains("net.minecraft.client"), sourcePath + " must not import client classes");
            assertFalse(src.contains("minecraftforge.client"), sourcePath + " must not import forge client classes");
            assertFalse(src.contains("Dist.CLIENT"), sourcePath + " must not reference Dist.CLIENT");
        }
    }

    @Test
    void soundAttenuationHandlesNegativeInfinityInvalidBoundsAndBoundaryValues() {
        // Negative zero vs negative finite vs -Infinity in distance factor and volume
        assertEquals(1.0f, SoundAttenuation.computeDistanceFactor(-0.0, 4.0f, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(-Double.MIN_VALUE, 4.0f, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(-Double.MAX_VALUE, 4.0f, 16.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(Double.NEGATIVE_INFINITY, 4.0f, 16.0f), EPS);

        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, -1e-12, 0.0f, 4.0f, 16.0f, 1.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, -Double.MAX_VALUE, 0.0f, 4.0f, 16.0f, 1.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, Double.NEGATIVE_INFINITY, 0.0f, 4.0f, 16.0f, 1.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(Float.NaN, 1.0, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(Float.POSITIVE_INFINITY, 1.0, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(Float.NEGATIVE_INFINITY, 1.0, 0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(1.0f, 1.0, 0.0f, null), EPS);

        // rangeNominal >= rangeMax and non-finite bounds
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(0.0, 4.0f, 4.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(0.0, 8.0f, 4.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(0.0, 0.0f, 0.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(0.0, 2.0f, Float.POSITIVE_INFINITY), EPS);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(0.0, Float.NEGATIVE_INFINITY, 16.0f), EPS);

        // Just below rangeMax remains > 0, at rangeMax becomes 0
        assertTrue(SoundAttenuation.computeDistanceFactor(Math.nextDown(16.0), 4.0f, 16.0f) > 0.0f);
        assertEquals(0.0f, SoundAttenuation.computeDistanceFactor(16.0, 4.0f, 16.0f), EPS);
        assertTrue(SoundAttenuation.isWithinRange(-0.0, 16.0f));
        assertTrue(SoundAttenuation.isWithinRange(Math.nextDown(16.0), 16.0f));
        assertFalse(SoundAttenuation.isWithinRange(-Double.MIN_VALUE, 16.0f));
        assertFalse(SoundAttenuation.isWithinRange(16.0, 16.0f));
        assertFalse(SoundAttenuation.isWithinRange(1.0, Float.POSITIVE_INFINITY));
        assertFalse(SoundAttenuation.isWithinRange(1.0, -1.0f));

        // Obstacle attenuation edge cases (overflow to infinity in denominator -> 0, not NaN)
        assertEquals(0.0f, SoundAttenuation.computeObstacleFactor(Float.NaN, 1.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeObstacleFactor(1.0f, Float.NaN), EPS);
        assertEquals(0.0f, SoundAttenuation.computeObstacleFactor(Float.POSITIVE_INFINITY, 1.0f), EPS);
        assertEquals(0.0f, SoundAttenuation.computeObstacleFactor(Float.MAX_VALUE, 10.0f), EPS);
        assertEquals(1.0f, SoundAttenuation.computeObstacleFactor(2.0f, -5.0f), EPS);

        // 3D coordinates overload with NaN / Infinity
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(
                1.0f, Double.POSITIVE_INFINITY, 0.0, 0.0, Double.POSITIVE_INFINITY, 0.0, 0.0,
                0.0f, SoundAttenuation.RangePreset.MID), EPS);
        assertEquals(0.0f, SoundAttenuation.computeAttenuatedVolume(
                1.0f, Double.NaN, 0.0, 0.0, 0.0, 0.0, 0.0,
                0.0f, SoundAttenuation.RangePreset.MID), EPS);
    }

    @Test
    void loopedSoundHandlesPreAndPostResolveVolumePitchNullGuardsAndTickDeactivation() {
        assertThrows(NullPointerException.class,
                () -> new ElnLoopedSound(null, SoundSource.BLOCKS, BlockPos.ZERO));
        assertThrows(NullPointerException.class,
                () -> new ElnLoopedSound(SoundEvents.LEVER_CLICK, null, BlockPos.ZERO));
        assertThrows(NullPointerException.class,
                () -> new ElnLoopedSound(SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, (BlockPos) null));
        assertThrows(NullPointerException.class,
                () -> new ElnLoopedSound(SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, BlockPos.ZERO, null));

        AtomicInteger tickCount = new AtomicInteger();
        ElnLoopedSound sound = new ElnLoopedSound(
                SoundEvents.LEVER_CLICK,
                SoundSource.BLOCKS,
                new BlockPos(3, 64, -2),
                SoundInstance.Attenuation.LINEAR) {
            @Override
            protected void onTick() {
                tickCount.incrementAndGet();
            }

            void injectResolvedSound(Sound resolved) {
                this.sound = resolved;
            }
        };

        assertEquals(3.5, sound.getX(), 1e-9);
        assertEquals(64.5, sound.getY(), 1e-9);
        assertEquals(-1.5, sound.getZ(), 1e-9);
        assertTrue(sound.isLooping());
        assertEquals(0, sound.getDelay());
        assertFalse(sound.canStartSilent());
        assertTrue(sound.isActive());

        // Pre-resolve (this.sound == null): must not throw NPE
        assertEquals(1.0f, sound.getVolume(), EPS);
        assertEquals(1.0f, sound.getPitch(), EPS);
        sound.setVolume(Float.POSITIVE_INFINITY);
        sound.setPitch(Float.NEGATIVE_INFINITY);
        assertEquals(0.0f, sound.getVolume(), EPS);
        assertEquals(0.0f, sound.getPitch(), EPS);
        sound.setVolume(0.6f);
        sound.setPitch(1.4f);
        assertEquals(0.6f, sound.getVolume(), EPS);
        assertEquals(1.4f, sound.getPitch(), EPS);

        // Post-resolve (this.sound != null): delegates to super.getVolume()/getPitch() when > 0
        Sound resolvedSound = new Sound(
                "eln:fuel_generator",
                ConstantFloat.of(0.5f),
                ConstantFloat.of(0.8f),
                1,
                Sound.Type.SOUND_EVENT,
                false,
                false,
                16
        );
        try {
            var method = sound.getClass().getDeclaredMethod("injectResolvedSound", Sound.class);
            method.invoke(sound, resolvedSound);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        assertEquals(0.3f, sound.getVolume(), EPS);
        assertEquals(1.12f, sound.getPitch(), EPS);
        sound.setVolume(-0.0f);
        sound.setPitch(-0.0f);
        assertEquals(0.0f, sound.getVolume(), EPS);
        assertEquals(0.0f, sound.getPitch(), EPS);

        sound.setPosition(10.25, 20.5, -5.75);
        assertEquals(10.25, sound.getX(), 1e-9);
        assertEquals(20.5, sound.getY(), 1e-9);
        assertEquals(-5.75, sound.getZ(), 1e-9);

        sound.tick();
        assertEquals(1, tickCount.get());
        sound.deactivate();
        assertFalse(sound.isActive());
        assertTrue(sound.isStopped());
        sound.tick();
        assertEquals(1, tickCount.get());
    }

    @Test
    void loopedSoundManagerConstructorBoundariesLifecycleAndDisposeAllWorkHeadless() {
        assertThrows(IllegalArgumentException.class, () -> new LoopedSoundManager(0.0f, 16.0));
        assertThrows(IllegalArgumentException.class, () -> new LoopedSoundManager(-0.5f, 16.0));
        assertThrows(IllegalArgumentException.class, () -> new LoopedSoundManager(Float.NaN, 16.0));
        assertThrows(IllegalArgumentException.class, () -> new LoopedSoundManager(Float.POSITIVE_INFINITY, 16.0));
        assertThrows(IllegalArgumentException.class, () -> new LoopedSoundManager(0.5f, -1.0));
        assertThrows(IllegalArgumentException.class, () -> new LoopedSoundManager(0.5f, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new LoopedSoundManager(0.5f, Double.POSITIVE_INFINITY));

        LoopedSoundManager manager = new LoopedSoundManager(0.25f, 10.0);
        assertEquals(0.25f, manager.getUpdateIntervalSeconds(), EPS);
        assertEquals(10.0, manager.getMaxSoundDistance(), 1e-9);

        assertThrows(IllegalArgumentException.class, () -> manager.setMaxSoundDistance(-0.01));
        assertThrows(IllegalArgumentException.class, () -> manager.setMaxSoundDistance(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> manager.setMaxSoundDistance(Double.NEGATIVE_INFINITY));

        // Zero max distance is allowed and stops/prevents all sounds even at distance 0
        manager.setMaxSoundDistance(0.0);
        assertFalse(manager.shouldPlay(0.0, 1.0f, 1.0f, false, true));
        assertTrue(manager.shouldStop(0.0, 1.0f, 1.0f, true));

        manager.setMaxSoundDistance(10.0);
        assertTrue(manager.shouldPlay(Math.nextDown(100.0), 1.0f, 1.0f, false, true));
        assertFalse(manager.shouldStop(Math.nextDown(100.0), 1.0f, 1.0f, true));
        assertFalse(manager.shouldPlay(100.0, 1.0f, 1.0f, false, true));
        assertTrue(manager.shouldStop(100.0, 1.0f, 1.0f, true));

        ElnLoopedSound active1 = new ElnLoopedSound(SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, BlockPos.ZERO);
        ElnLoopedSound active2 = new ElnLoopedSound(SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, new BlockPos(1, 2, 3));
        ElnLoopedSound inactive = new ElnLoopedSound(SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, BlockPos.ZERO);
        inactive.deactivate();

        manager.add(null);
        manager.add(inactive);
        assertEquals(0, manager.getTrackedCount());

        manager.add(active1);
        manager.add(active1); // deduplicated in Set
        manager.add(active2);
        assertEquals(2, manager.getTrackedCount());

        // Non-finite/negative deltaSeconds must safely no-op even with tracked loops
        assertDoesNotThrow(() -> manager.process(-0.1f));
        assertDoesNotThrow(() -> manager.process(Float.NaN));
        assertDoesNotThrow(() -> manager.process(Float.POSITIVE_INFINITY));
        assertDoesNotThrow(() -> manager.process(Float.NEGATIVE_INFINITY));

        manager.remove(null);
        manager.remove(active1);
        assertFalse(active1.isActive());
        assertEquals(1, manager.getTrackedCount());

        manager.disposeAll();
        assertFalse(active2.isActive());
        assertEquals(0, manager.getTrackedCount());

        // Empty manager process() should never access Minecraft client instance
        assertDoesNotThrow(() -> manager.process(0.5f));
        manager.dispose();
        assertEquals(0, manager.getTrackedCount());
    }

    private static String normalizeOggStem(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        String stem = lower.substring(0, lower.length() - ".ogg".length());
        return stem.replace("_", "");
    }

    private static boolean containsVorbisIdentificationHeader(byte[] bytes) {
        int limit = Math.min(bytes.length, 128);
        byte[] pattern = new byte[]{0x01, 'v', 'o', 'r', 'b', 'i', 's'};
        outer:
        for (int i = 0; i <= limit - pattern.length; i++) {
            for (int j = 0; j < pattern.length; j++) {
                if (bytes[i + j] != pattern[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}

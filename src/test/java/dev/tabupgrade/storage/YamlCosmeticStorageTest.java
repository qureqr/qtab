package dev.tabupgrade.storage;

import dev.tabupgrade.cosmetic.PlayerCosmeticSelection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YamlCosmeticStorageTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void persistsSelectionsByUuidAcrossStorageInstances() throws Exception {
        Path file = temporaryDirectory.resolve("players.yml");
        UUID first = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID second = UUID.fromString("22222222-2222-2222-2222-222222222222");
        PlayerCosmeticSelection firstSelection = new PlayerCosmeticSelection(
                "admin_red", "admin", "flame", false);
        PlayerCosmeticSelection secondSelection = new PlayerCosmeticSelection("green", "vip", "none");

        YamlCosmeticStorage writer = new YamlCosmeticStorage(file);
        writer.save(first, firstSelection);
        writer.save(second, secondSelection);

        YamlCosmeticStorage readerAfterRestart = new YamlCosmeticStorage(file);
        assertEquals(firstSelection, readerAfterRestart.load(first).orElseThrow());
        assertEquals(secondSelection, readerAfterRestart.load(second).orElseThrow());
        assertTrue(readerAfterRestart.load(UUID.randomUUID()).isEmpty());

        String yaml = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(yaml.contains(first.toString()));
        assertTrue(yaml.contains("animations: false"));
        assertFalse(yaml.toLowerCase().contains("player-name"));
    }

    @Test
    void updateAndDeleteDoNotDamageOtherUuidEntries() throws Exception {
        Path file = temporaryDirectory.resolve("nested").resolve("selections.yml");
        UUID first = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID second = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        YamlCosmeticStorage storage = new YamlCosmeticStorage(file);
        storage.save(first, PlayerCosmeticSelection.none());
        storage.save(second, new PlayerCosmeticSelection("blue", "vip", "star"));

        PlayerCosmeticSelection updated = new PlayerCosmeticSelection("admin_red", "crown", "flame");
        storage.save(first, updated);
        storage.delete(second);

        assertEquals(updated, storage.load(first).orElseThrow());
        assertTrue(storage.load(second).isEmpty());
        assertEquals(1, storage.loadAll().size());
    }

    @Test
    void oldFilesWithoutAnimationPreferenceDefaultToEnabled() throws Exception {
        Path file = temporaryDirectory.resolve("legacy.yml");
        UUID uuid = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
        Files.writeString(file, """
                players:
                  cccccccc-cccc-cccc-cccc-cccccccccccc:
                    background: "glitch_red"
                    prefix: "glitch"
                    suffix: "glitch_blue"
                """, StandardCharsets.UTF_8);

        PlayerCosmeticSelection loaded = new YamlCosmeticStorage(file).load(uuid).orElseThrow();
        assertTrue(loaded.animationsEnabled());
    }
}

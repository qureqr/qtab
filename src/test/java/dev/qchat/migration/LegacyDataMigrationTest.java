package dev.qchat.migration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class LegacyDataMigrationTest {
    @TempDir Path plugins;

    private Path legacy() throws IOException {
        Path legacy = Files.createDirectories(plugins.resolve("TABUpgrade"));
        Files.writeString(legacy.resolve("config.yml"), "chat:\n  enabled: false\n");
        Files.writeString(legacy.resolve("players.yml"), "players:\n");
        return legacy;
    }

    @Test void copiesDataAndLeavesOriginalsUntouched() throws Exception {
        Path source = legacy(), target = plugins.resolve("QChat");
        assertTrue(LegacyDataMigration.migrate(target));
        for (String file : new String[]{"config.yml", "players.yml"}) {
            assertEquals(Files.readString(source.resolve(file)), Files.readString(target.resolve(file)));
        }
        assertFalse(LegacyDataMigration.migrate(target));
    }

    @Test void existingQChatSettingsWin() throws Exception {
        legacy();
        Path target = Files.createDirectory(plugins.resolve("QChat"));
        Files.writeString(target.resolve("config.yml"), "custom settings");
        assertFalse(LegacyDataMigration.migrate(target));
        assertEquals("custom settings", Files.readString(target.resolve("config.yml")));
        assertFalse(Files.exists(target.resolve("players.yml")));
    }

    @Test void interruptedCopyCanResumeWithoutOverwritingCopiedFiles() throws Exception {
        legacy();
        Path target = Files.createDirectory(plugins.resolve("QChat"));
        Files.createFile(target.resolve(".migration-in-progress"));
        Files.writeString(target.resolve("config.yml"), "already copied");
        assertTrue(LegacyDataMigration.migrate(target));
        assertEquals("already copied", Files.readString(target.resolve("config.yml")));
        assertTrue(Files.exists(target.resolve("players.yml")));
        assertFalse(Files.exists(target.resolve(".migration-in-progress")));
    }

    @Test void ambiguousPartialDestinationIsNotMerged() throws Exception {
        legacy();
        Path target = Files.createDirectory(plugins.resolve("QChat"));
        Files.writeString(target.resolve("players.yml"), "existing players");
        assertThrows(IOException.class, () -> LegacyDataMigration.migrate(target));
        assertEquals("existing players", Files.readString(target.resolve("players.yml")));
    }
}

package dev.qchat.storage;

import dev.qchat.cosmetic.PlayerCosmeticSelection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AsyncCosmeticStorageTest {
    @TempDir Path directory;

    @Test
    void closeDrainsLatestSelectionAndOtherPlayersSurviveRestart() throws Exception {
        Path file = directory.resolve("players.yml");
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        var latest = new PlayerCosmeticSelection("white", "admin", "heart", false);
        try (var storage = AsyncCosmeticStorage.open(file, error -> fail(error))) {
            storage.save(first, PlayerCosmeticSelection.none());
            storage.save(second, latest);
            storage.save(first, latest);
            assertEquals(latest, storage.load(first).orElseThrow());
        }
        assertEquals(Map.of(first, latest, second, latest), new YamlCosmeticStorage(file).loadAll());
    }

    @Test
    void slowWriterDoesNotBlockSelectionsOrOverwriteNewerRevision() throws Exception {
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        AtomicReference<Map<UUID, PlayerCosmeticSelection>> disk = new AtomicReference<>();
        AtomicReference<String> thread = new AtomicReference<>();
        UUID player = UUID.randomUUID();
        try (var storage = new AsyncCosmeticStorage(Map.of(), snapshot -> {
            thread.set(Thread.currentThread().getName());
            started.countDown();
            try {
                if (!release.await(3, TimeUnit.SECONDS)) throw new IOException("Writer timed out");
            } catch (InterruptedException error) { throw new IOException(error); }
            disk.set(snapshot);
        }, error -> fail(error))) {
            storage.save(player, PlayerCosmeticSelection.none());
            assertTrue(started.await(3, TimeUnit.SECONDS));
            var latest = new PlayerCosmeticSelection("blue", "none", "heart");
            try {
                storage.save(player, latest);
                assertEquals(latest, storage.load(player).orElseThrow());
            } finally { release.countDown(); }
        }
        assertEquals("blue", disk.get().get(player).backgroundId());
        assertEquals("qchat-storage", thread.get());
    }

    @Test
    void failedWriteRetainsDirtyDataForRetry() throws Exception {
        AtomicInteger writes = new AtomicInteger(), errors = new AtomicInteger();
        CountDownLatch persisted = new CountDownLatch(1);
        try (var storage = new AsyncCosmeticStorage(Map.of(), snapshot -> {
            if (writes.incrementAndGet() == 1) throw new IOException("disk temporarily unavailable");
            persisted.countDown();
        }, error -> errors.incrementAndGet())) {
            storage.save(UUID.randomUUID(), PlayerCosmeticSelection.none());
            assertTrue(persisted.await(3, TimeUnit.SECONDS));
        }
        assertEquals(1, errors.get());
        assertEquals(2, writes.get());
    }

    @Test
    void malformedExistingFileIsNeverReplacedByDefaults() throws Exception {
        Path file = directory.resolve("players.yml");
        String broken = "players:\n  invalid: [\n";
        Files.writeString(file, broken);
        assertThrows(IOException.class, () -> AsyncCosmeticStorage.open(file, error -> fail(error)));
        assertEquals(broken, Files.readString(file));
    }

    @Test
    void permanentFailureIsReportedAtShutdownAndClosedStorageRejectsWrites() throws Exception {
        var storage = new AsyncCosmeticStorage(Map.of(), snapshot -> { throw new IOException("read only"); }, error -> { });
        storage.save(UUID.randomUUID(), PlayerCosmeticSelection.none());
        assertThrows(IOException.class, storage::close);
        assertThrows(IOException.class, () -> storage.save(UUID.randomUUID(), PlayerCosmeticSelection.none()));
    }
}

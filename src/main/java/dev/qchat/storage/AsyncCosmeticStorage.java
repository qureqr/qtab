package dev.qchat.storage;

import dev.qchat.cosmetic.PlayerCosmeticSelection;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** One startup read, in-memory selections and a single coalescing atomic file writer. */
public final class AsyncCosmeticStorage implements CosmeticStorage {
    private final Map<UUID, PlayerCosmeticSelection> selections;
    private final SnapshotWriter writer;
    private final Consumer<IOException> failures;
    private final ScheduledExecutorService executor;
    private long revision;
    private long persistedRevision;
    private IOException lastFailure;
    private boolean closed;

    public static AsyncCosmeticStorage open(Path file, Consumer<IOException> failures) throws IOException {
        YamlCosmeticStorage disk = new YamlCosmeticStorage(file);
        // A malformed existing file aborts startup; it must never be replaced with defaults.
        return new AsyncCosmeticStorage(disk.loadAll(), disk::saveAll, failures);
    }

    AsyncCosmeticStorage(Map<UUID, PlayerCosmeticSelection> initial, SnapshotWriter writer,
                         Consumer<IOException> failures) {
        this.selections = new HashMap<>(initial);
        this.writer = Objects.requireNonNull(writer);
        this.failures = Objects.requireNonNull(failures);
        this.executor = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "qchat-storage");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(this::flush, 250, 250, TimeUnit.MILLISECONDS);
    }

    @Override
    public synchronized Optional<PlayerCosmeticSelection> load(UUID uuid) throws IOException {
        requireOpen();
        return Optional.ofNullable(selections.get(Objects.requireNonNull(uuid)));
    }

    @Override
    public synchronized void save(UUID uuid, PlayerCosmeticSelection selection) throws IOException {
        requireOpen();
        Objects.requireNonNull(uuid);
        Objects.requireNonNull(selection);
        if (!selection.equals(selections.put(uuid, selection))) revision++;
    }

    @Override
    public synchronized void delete(UUID uuid) throws IOException {
        requireOpen();
        if (selections.remove(Objects.requireNonNull(uuid)) != null) revision++;
    }

    private void requireOpen() throws IOException {
        if (closed) throw new IOException("Хранилище QChat закрыто");
    }

    private void flush() {
        Map<UUID, PlayerCosmeticSelection> snapshot;
        long writingRevision;
        synchronized (this) {
            if (revision == persistedRevision) return;
            snapshot = Map.copyOf(selections);
            writingRevision = revision;
        }
        try {
            writer.write(snapshot);
            synchronized (this) {
                persistedRevision = writingRevision;
                lastFailure = null;
            }
        } catch (IOException | RuntimeException exception) {
            IOException failure = exception instanceof IOException io ? io
                    : new IOException("Ошибка записи players.yml", exception);
            boolean report;
            synchronized (this) {
                report = lastFailure == null;
                lastFailure = failure;
            }
            // Keep the dirty revision and retry; one log per failure episode avoids log floods.
            if (report) failures.accept(failure);
        }
    }

    @Override
    public void close() throws IOException {
        synchronized (this) {
            if (closed) return;
            closed = true;
        }
        executor.execute(this::flush);
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                throw new IOException("Запись players.yml не завершилась за 10 секунд");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Ожидание записи players.yml прервано", exception);
        }
        synchronized (this) {
            if (persistedRevision != revision) {
                throw new IOException("Не удалось сохранить последние изменения players.yml", lastFailure);
            }
        }
    }

    @FunctionalInterface
    interface SnapshotWriter {
        void write(Map<UUID, PlayerCosmeticSelection> snapshot) throws IOException;
    }
}

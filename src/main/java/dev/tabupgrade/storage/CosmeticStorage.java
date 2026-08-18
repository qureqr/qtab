package dev.tabupgrade.storage;

import dev.tabupgrade.cosmetic.PlayerCosmeticSelection;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

/** Persistent selection storage, keyed exclusively by stable player UUID. */
public interface CosmeticStorage extends AutoCloseable {
    Optional<PlayerCosmeticSelection> load(UUID uuid) throws IOException;

    void save(UUID uuid, PlayerCosmeticSelection selection) throws IOException;

    void delete(UUID uuid) throws IOException;

    @Override
    default void close() throws IOException {
        // Implementations without open resources need no cleanup.
    }
}

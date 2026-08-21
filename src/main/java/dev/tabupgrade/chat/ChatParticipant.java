package dev.tabupgrade.chat;

import java.util.Objects;
import java.util.UUID;

/** Main-thread position snapshot safe to read from AsyncChatEvent. */
public record ChatParticipant(UUID playerId, UUID worldId, double x, double y, double z) {
    public ChatParticipant {
        playerId = Objects.requireNonNull(playerId, "playerId");
        worldId = Objects.requireNonNull(worldId, "worldId");
    }
}

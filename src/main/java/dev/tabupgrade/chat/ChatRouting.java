package dev.tabupgrade.chat;

import java.util.Objects;
import java.util.Optional;

/** Pure parsing and distance policy, deliberately independent of Bukkit threads. */
public final class ChatRouting {
    private ChatRouting() {
    }

    /** Empty means that the global trigger was present but no message followed it. */
    public static Optional<ParsedChatMessage> parse(String raw, String globalTrigger) {
        Objects.requireNonNull(raw, "raw");
        Objects.requireNonNull(globalTrigger, "globalTrigger");
        if (!raw.startsWith(globalTrigger)) {
            return Optional.of(new ParsedChatMessage(ChatMode.LOCAL, raw));
        }
        String globalText = raw.substring(globalTrigger.length());
        if (globalText.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new ParsedChatMessage(ChatMode.GLOBAL, globalText));
    }

    public static boolean isLocalViewer(
            ChatParticipant source,
            ChatParticipant candidate,
            double radiusSquared
    ) {
        Objects.requireNonNull(source, "source");
        if (candidate == null || !source.worldId().equals(candidate.worldId())) {
            return false;
        }
        double dx = source.x() - candidate.x();
        double dy = source.y() - candidate.y();
        double dz = source.z() - candidate.z();
        return dx * dx + dy * dy + dz * dz <= radiusSquared;
    }
}

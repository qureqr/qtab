package dev.tabupgrade.chat;

import java.util.Objects;

public record ParsedChatMessage(ChatMode mode, String text) {
    public ParsedChatMessage {
        mode = Objects.requireNonNull(mode, "mode");
        text = Objects.requireNonNull(text, "text");
    }
}

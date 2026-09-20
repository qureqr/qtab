package dev.qchat.config;

import java.util.Objects;

/** Immutable configuration for QChat's own local/global Paper chat pipeline. */
public record ChatConfig(
        boolean enabled,
        Local local,
        Global global,
        String separator,
        String messageColor
) {
    public ChatConfig {
        local = Objects.requireNonNull(local, "local");
        global = Objects.requireNonNull(global, "global");
        separator = requireText(separator, "chat.separator");
        messageColor = requireText(messageColor, "chat.message-color");
        if (net.kyori.adventure.text.format.TextColor.fromHexString(messageColor) == null) {
            throw new IllegalArgumentException("chat.message-color должен быть цветом #RRGGBB");
        }
        validateFormat(separator, "chat.separator");
    }

    public record Local(boolean enabled, double radius, boolean showMarker, String marker) {
        public Local {
            if (!Double.isFinite(radius * radius) || radius <= 0) {
                throw new IllegalArgumentException("chat.local.radius должен быть положительным числом");
            }
            marker = requireText(marker, "chat.local.marker");
            validateFormat(marker, "chat.local.marker");
        }

        public double radiusSquared() {
            return radius * radius;
        }
    }

    public record Global(boolean enabled, String trigger, String marker) {
        public Global {
            trigger = requireText(trigger, "chat.global.trigger");
            marker = requireText(marker, "chat.global.marker");
            validateFormat(marker, "chat.global.marker");
        }
    }

    private static String requireText(String value, String path) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(path + " не должен быть пустым");
        }
        return value;
    }

    static void validateFormat(String value, String path) {
        try {
            net.kyori.adventure.text.minimessage.MiniMessage.builder().strict(true).build().deserialize(value);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Некорректный MiniMessage: " + path, exception);
        }
    }
}

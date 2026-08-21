package dev.tabupgrade.config;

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
    }

    public record Local(boolean enabled, double radius, boolean showMarker, String marker) {
        public Local {
            if (!Double.isFinite(radius) || radius <= 0) {
                throw new IllegalArgumentException("chat.local.radius должен быть положительным числом");
            }
            marker = requireText(marker, "chat.local.marker");
        }

        public double radiusSquared() {
            return radius * radius;
        }
    }

    public record Global(boolean enabled, String trigger, String marker) {
        public Global {
            trigger = requireText(trigger, "chat.global.trigger");
            marker = requireText(marker, "chat.global.marker");
        }
    }

    private static String requireText(String value, String path) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(path + " не должен быть пустым");
        }
        return value;
    }
}

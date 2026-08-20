package dev.tabupgrade.chat;

import net.kyori.adventure.text.Component;

import java.util.Objects;

/** Graphical and resource-pack-safe variants of one current display-name component. */
record ChatNameDecoration(Component graphical, Component fallback) {
    ChatNameDecoration {
        Objects.requireNonNull(graphical, "graphical");
        Objects.requireNonNull(fallback, "fallback");
    }
}

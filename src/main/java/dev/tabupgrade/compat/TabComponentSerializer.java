package dev.tabupgrade.compat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.Objects;

/** Converts an Adventure component into TAB's supported MiniMessage input. */
final class TabComponentSerializer {
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private TabComponentSerializer() {
    }

    static String serialize(Component component) {
        return MINI_MESSAGE.serialize(Objects.requireNonNull(component, "component"));
    }
}

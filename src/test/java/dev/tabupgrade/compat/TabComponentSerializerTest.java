package dev.tabupgrade.compat;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TabComponentSerializerTest {

    @Test
    void keepsQChatFontsGlyphsAndColorInTabMiniMessagePayload() {
        Component component = Component.empty()
                .append(Component.text("\uE100").font(Key.key("qchat:backgrounds")))
                .append(Component.text("\uE210").font(Key.key("qchat:spaces")))
                .append(Component.text("Kaufmoo").color(TextColor.color(0x123456)))
                .append(Component.text("\uE400").font(Key.key("qchat:models")));

        String serialized = TabComponentSerializer.serialize(component);

        assertTrue(serialized.contains("<font:qchat:backgrounds>"));
        assertTrue(serialized.contains("<font:qchat:spaces>"));
        assertTrue(serialized.contains("<font:qchat:models>"));
        assertTrue(serialized.contains("<#123456>"));
        assertTrue(serialized.contains("\uE100"));
        assertTrue(serialized.contains("\uE210"));
        assertTrue(serialized.contains("\uE400"));

        Component decoded = MiniMessage.miniMessage().deserialize(serialized);
        assertEquals("\uE100\uE210Kaufmoo\uE400", plainText(decoded));
    }

    private static String plainText(Component component) {
        StringBuilder result = new StringBuilder();
        collect(component, result);
        return result.toString();
    }

    private static void collect(Component component, StringBuilder result) {
        if (component instanceof TextComponent text) {
            result.append(text.content());
        }
        component.children().forEach(child -> collect(child, result));
    }
}

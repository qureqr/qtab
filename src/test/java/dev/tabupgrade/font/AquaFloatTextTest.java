package dev.tabupgrade.font;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AquaFloatTextTest {
    @Test
    void preservesDefaultFontGlyphsAndEncodesOneRigidPhasePerCodePoint() {
        String nickname = "Kaufmoo_1234567890";
        Component rendered = AquaFloatText.render(nickname);
        List<TextComponent> glyphs = nonEmptyTextNodes(rendered);

        assertEquals(nickname, PlainTextComponentSerializer.plainText().serialize(rendered));
        assertEquals(nickname.codePointCount(0, nickname.length()), glyphs.size());
        for (int index = 0; index < glyphs.size(); index++) {
            TextComponent glyph = glyphs.get(index);
            assertEquals(AquaFloatText.DEFAULT_FONT, glyph.style().font());
            assertEquals(AquaFloatText.markerColor(index), glyph.style().color());
            assertEquals(TextDecoration.State.FALSE, glyph.style().decoration(TextDecoration.BOLD));
            assertEquals(TextDecoration.State.FALSE, glyph.style().decoration(TextDecoration.ITALIC));
            assertEquals(TextDecoration.State.FALSE, glyph.style().decoration(TextDecoration.OBFUSCATED));
        }

        assertEquals(glyphs.get(0).style().color(), glyphs.get(16).style().color(),
                "The deterministic phase palette must wrap without changing text geometry");
    }

    @Test
    void markerPaletteMatchesVanillaQuarterScaleShadowBytes() {
        for (int phase = 0; phase < AquaFloatText.PHASE_COUNT; phase++) {
            TextColor marker = AquaFloatText.markerColor(phase);
            assertEquals(63, marker.red() / 4);
            assertEquals(62, marker.green() / 4);
            assertEquals(48 + phase, marker.blue() / 4);
        }
    }

    @Test
    void tabMiniMessageRoundTripPreservesEveryVertexMarkerAndDefaultFont() {
        Component source = AquaFloatText.render("Kaufmoo");
        MiniMessage miniMessage = MiniMessage.miniMessage();
        Component decoded = miniMessage.deserialize(miniMessage.serialize(source));
        List<TextComponent> glyphs = nonEmptyTextNodes(decoded);

        assertEquals(7, glyphs.size());
        for (int index = 0; index < glyphs.size(); index++) {
            assertEquals(AquaFloatText.DEFAULT_FONT, glyphs.get(index).style().font());
            assertEquals(AquaFloatText.markerColor(index), glyphs.get(index).style().color());
        }
    }

    private static List<TextComponent> nonEmptyTextNodes(Component component) {
        List<TextComponent> result = new ArrayList<>();
        collect(component, result);
        return result;
    }

    private static void collect(Component component, List<TextComponent> result) {
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            result.add(text);
        }
        component.children().forEach(child -> collect(child, result));
    }
}

package dev.qchat.font;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class SpaceBoundaryTest {
    private SpaceGlyphs spaces() {
        Map<Integer, String> positive = new HashMap<>(), negative = new HashMap<>();
        for (int width = 1; width <= 128; width <<= 1) {
            positive.put(width, "+" + width); negative.put(width, "-" + width);
        }
        return new SpaceGlyphs(Key.key("qchat:spaces"), positive, negative);
    }

    @Test void composes256AndLongNicknameAdvancesExactly() {
        var plain = PlainTextComponentSerializer.plainText();
        assertEquals("+128+128", plain.serialize(spaces().positiveSpace(256)));
        assertEquals("-128-128-1", plain.serialize(spaces().negativeSpace(257)));
        assertEquals("+128".repeat(32), plain.serialize(spaces().space(4096)));
    }

    @Test void invalidRangeAndMissingGlyphsFailAtBoundary() {
        assertThrows(IllegalArgumentException.class, () -> spaces().negativeSpace(Integer.MIN_VALUE));
        assertThrows(IllegalArgumentException.class, () -> spaces().space(4097));
        assertThrows(IllegalArgumentException.class, () -> new SpaceGlyphs(Key.key("qchat:spaces"), Map.of(), Map.of()));
    }
}

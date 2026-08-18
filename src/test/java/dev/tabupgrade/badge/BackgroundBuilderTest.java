package dev.tabupgrade.badge;

import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.font.SpaceGlyphs;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BackgroundBuilderTest {
    private final BadgeStyle style = new BadgeStyle(
            "x", Key.key("qchat:backgrounds"), "L",
            Map.of(1, "a", 2, "b", 4, "c", 8, "d", 16, "e", 32, "f", 64, "g"),
            "R", 3, 3, 5, 5, NamedTextColor.WHITE
    );

    @Test void producesEveryAcceptanceWidthExactly() {
        BackgroundBuilder builder = new BackgroundBuilder();
        for (int width : new int[]{17, 31, 47, 51, 53, 64, 79}) {
            assertEquals(width, builder.build(style, width).width());
        }
    }

    @Test void exposesBinaryDecomposition() {
        assertEquals(List.of(32, 8, 1), new BackgroundBuilder().build(style, 47).segments());
    }

    @Test void modernBackgroundProducesExactLogicalAcceptanceWidths() {
        BackgroundBuilder builder = new BackgroundBuilder(spaces());
        BackgroundCosmetic modern = modernStyle();
        Map<Integer, List<Integer>> expected = Map.of(
                17, List.of(8, 2, 1),
                31, List.of(16, 8, 1),
                47, List.of(32, 8, 1),
                51, List.of(32, 8, 4, 1),
                53, List.of(32, 8, 4, 2, 1),
                64, List.of(32, 16, 8, 2),
                79, List.of(64, 8, 1)
        );

        expected.forEach((width, decomposition) -> {
            BackgroundResult result = builder.build(modern, width);
            assertEquals(width, result.width());
            assertEquals(decomposition, result.segments());
        });
    }

    private static BackgroundCosmetic modernStyle() {
        LinkedHashMap<Integer, GlyphAsset> segments = new LinkedHashMap<>();
        int[] widths = {1, 2, 4, 8, 16, 32, 64};
        for (int index = 0; index < widths.length; index++) {
            int width = widths[index];
            segments.put(width, asset(0xE110 + index, width, width + 1));
        }
        return new BackgroundCosmetic(
                "orange", "Orange", "qchat.background.orange",
                asset(0xE100, 3, 4), 3, segments, asset(0xE101, 3, 4), 3,
                5, 5, "#FFFFFF", 0, 0, "ORANGE_DYE"
        );
    }

    private static GlyphAsset asset(int codePoint, int textureWidth, int advanceWidth) {
        return new GlyphAsset(
                "qchat:backgrounds", new String(Character.toChars(codePoint)),
                "qchat:font/test/" + Integer.toHexString(codePoint) + ".png",
                textureWidth, advanceWidth, 8, 10
        );
    }

    private static SpaceGlyphs spaces() {
        LinkedHashMap<Integer, String> positive = new LinkedHashMap<>();
        LinkedHashMap<Integer, String> negative = new LinkedHashMap<>();
        for (int bit = 1, index = 0; bit <= 128; bit <<= 1, index++) {
            positive.put(bit, new String(Character.toChars(0xE600 + index)));
            negative.put(bit, new String(Character.toChars(0xE610 + index)));
        }
        return new SpaceGlyphs(Key.key("qchat:spaces"), positive, negative);
    }
}

package dev.tabupgrade.cosmetic;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosmeticRegistryTest {
    @Test
    void exposesLogicalWidthsSeparatelyFromRawBitmapAdvance() {
        BackgroundCosmetic background = background("orange", 0xE100, Map.of(1, 3, 2, 4, 4, 6));
        CosmeticRegistry registry = new CosmeticRegistry(List.of(background), List.of());

        BackgroundCosmetic loaded = registry.requireBackground("orange");
        assertEquals(Map.of(1, glyph(0xE103), 2, glyph(0xE104), 4, glyph(0xE106)), loaded.segments());
        assertEquals(4, loaded.bodySegments().get(2).advanceWidth());
        assertEquals(2, loaded.bodySegments().keySet().stream().filter(width -> width <= 2).max(Integer::compare).orElseThrow());
    }

    @Test
    void rejectsDuplicateGlyphWithinOneFont() {
        ModelGlyph first = model("crown", CosmeticType.PREFIX, 0xE200, "qchat.prefix.crown");
        ModelGlyph second = model("admin", CosmeticType.PREFIX, 0xE200, "qchat.prefix.admin");

        CosmeticValidationException error = assertThrows(
                CosmeticValidationException.class,
                () -> new CosmeticRegistry(List.of(), List.of(first, second))
        );
        assertTrue(error.getMessage().contains("дублирует символ"));
    }

    @Test
    void rejectsMissingPowerOfTwoSegmentWidth() {
        BackgroundCosmetic incomplete = background("broken", 0xE300, Map.of(1, 2, 4, 5));

        CosmeticValidationException error = assertThrows(
                CosmeticValidationException.class,
                () -> new CosmeticRegistry(List.of(incomplete), List.of())
        );
        assertTrue(error.getMessage().contains("отсутствует сегмент шириной 2"));
    }

    @Test
    void rejectsInvalidPermissionAndMetrics() {
        ModelGlyph invalid = new ModelGlyph(
                "bad", CosmeticType.SUFFIX, "Bad", "Not A Permission",
                new GlyphAsset("Bad Font", glyph(0xE400), "../bad.png", 0, -1, 20, 10),
                -1, 0, "???", ""
        );

        CosmeticValidationException error = assertThrows(
                CosmeticValidationException.class,
                () -> new CosmeticRegistry(List.of(), List.of(invalid))
        );
        assertTrue(error.problems().size() >= 6);
    }

    @Test
    void requiresOneUniquePermissionForEveryRealCosmetic() {
        ModelGlyph missing = model("missing", CosmeticType.PREFIX, 0xE410, "");
        ModelGlyph first = model("first", CosmeticType.PREFIX, 0xE411, "qchat.shared.node");
        ModelGlyph second = model("second", CosmeticType.SUFFIX, 0xE412, "qchat.shared.node");

        CosmeticValidationException error = assertThrows(
                CosmeticValidationException.class,
                () -> new CosmeticRegistry(List.of(), List.of(missing, first, second))
        );

        assertTrue(error.getMessage().contains("не имеет отдельного права"));
        assertTrue(error.getMessage().contains("повторно использует право 'qchat.shared.node'"));
    }

    static BackgroundCosmetic background(String id, int firstCodePoint, Map<Integer, Integer> advances) {
        LinkedHashMap<Integer, GlyphAsset> segments = new LinkedHashMap<>();
        advances.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> segments.put(
                entry.getKey(),
                asset(firstCodePoint + 2 + entry.getKey(), entry.getKey() + 1, entry.getValue())
        ));
        return new BackgroundCosmetic(
                id,
                title(id),
                "qchat.background." + id,
                asset(firstCodePoint, 3, 4),
                3,
                segments,
                asset(firstCodePoint + 1, 3, 4),
                3,
                4,
                4,
                "#FFFFFF",
                0,
                0,
                "RED_DYE"
        );
    }

    static ModelGlyph model(String id, CosmeticType type, int codePoint, String permission) {
        return new ModelGlyph(
                id, type, title(id), permission,
                asset(codePoint, 12, 13), 2, 2, "NETHER_STAR", "[" + title(id) + "]"
        );
    }

    private static GlyphAsset asset(int codePoint, int textureWidth, int advanceWidth) {
        return new GlyphAsset(
                "qchat:tab", glyph(codePoint), "font/generated_" + Integer.toHexString(codePoint) + ".png",
                textureWidth, advanceWidth, 9, 11
        );
    }

    private static String glyph(int codePoint) {
        return new String(Character.toChars(codePoint));
    }

    private static String title(String id) {
        return Character.toUpperCase(id.charAt(0)) + id.substring(1).replace('_', ' ');
    }
}

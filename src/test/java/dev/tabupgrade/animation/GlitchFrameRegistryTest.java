package dev.tabupgrade.animation;

import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.cosmetic.ModelGlyph;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class GlitchFrameRegistryTest {
    @Test
    void mapsExactResourcePackCodePoints() {
        GlitchFrameRegistry registry = GlitchFrameRegistry.silent();

        assertEquals(0xE529, registry.modelAsset(
                model("glitch_red", CosmeticType.SUFFIX, 16), GlitchFrame.RECOVERY).codePoint());
        assertEquals(0xE533, registry.modelAsset(
                model("glitch_purple", CosmeticType.SUFFIX, 16), GlitchFrame.RECOVERY).codePoint());

        BackgroundCosmetic purple = background("glitch_purple");
        assertEquals(0xE65A, registry.backgroundAsset(
                purple, "left", purple.leftCap(), GlitchFrame.IDLE).codePoint());
        assertEquals(0xE686, registry.backgroundAsset(
                purple, "right", purple.rightCap(), GlitchFrame.RECOVERY).codePoint());

    }

    @Test
    void everyFramePreservesModelAndBackgroundAdvanceWidths() {
        GlitchFrameRegistry registry = GlitchFrameRegistry.silent();
        ModelGlyph suffix = model("glitch", CosmeticType.SUFFIX, 16);
        BackgroundCosmetic background = background("glitch_red");

        for (GlitchFrame frame : GlitchFrame.burstFrames()) {
            GlyphAsset animatedSuffix = registry.modelAsset(suffix, frame);
            assertEquals(suffix.advanceWidth(), animatedSuffix.advanceWidth(), frame.name());
            assertEquals(GlitchFrameRegistry.ANIMATION_FONT, animatedSuffix.font(), frame.name());

            assertPiece(registry, background, "left", background.leftCap(), frame);
            background.bodySegments().forEach((width, asset) ->
                    assertPiece(registry, background, Integer.toString(width), asset, frame));
            assertPiece(registry, background, "right", background.rightCap(), frame);
        }

    }

    @Test
    void incompatibleAdvanceFallsBackToStaticGlyphAndWarnsOnce() {
        List<String> warnings = new ArrayList<>();
        GlitchFrameRegistry registry = new GlitchFrameRegistry(warnings::add);
        ModelGlyph broken = model("glitch", CosmeticType.SUFFIX, 15);

        GlyphAsset first = registry.modelAsset(broken, GlitchFrame.TEAR);
        GlyphAsset second = registry.modelAsset(broken, GlitchFrame.ECHO);

        assertSame(broken.asset(), first);
        assertSame(broken.asset(), second);
        assertEquals(1, warnings.size());
    }

    private static void assertPiece(GlitchFrameRegistry registry, BackgroundCosmetic background,
                                    String piece, GlyphAsset idle, GlitchFrame frame) {
        GlyphAsset animated = registry.backgroundAsset(background, piece, idle, frame);
        assertEquals(idle.advanceWidth(), animated.advanceWidth(), frame + ":" + piece);
        assertEquals(GlitchFrameRegistry.ANIMATION_FONT, animated.font(), frame + ":" + piece);
    }

    private static ModelGlyph model(String id, CosmeticType type, int advance) {
        return new ModelGlyph(
                id, type, id, "qchat." + type.name().toLowerCase() + '.' + id,
                new GlyphAsset("qchat:models", "\uE300", "qchat:font/suffixes/" + id + ".png",
                        15, advance, 8, 10),
                0, 2, "PAPER", "~"
        );
    }

    private static BackgroundCosmetic background(String id) {
        LinkedHashMap<Integer, GlyphAsset> segments = new LinkedHashMap<>();
        for (int width : new int[]{1, 2, 4, 8, 16, 32, 64}) {
            segments.put(width, backgroundAsset(id, Integer.toString(width), width));
        }
        return new BackgroundCosmetic(
                id, id, "qchat.background." + id,
                backgroundAsset(id, "left", 3), 3, segments,
                backgroundAsset(id, "right", 3), 3,
                5, 5, "#FFFFFF", 0, 0, "PAPER"
        );
    }

    private static GlyphAsset backgroundAsset(String id, String piece, int width) {
        return new GlyphAsset(
                "qchat:backgrounds", "\uE100", "qchat:font/backgrounds/" + id + '/' + piece + ".png",
                width, width + 1, 8, 10
        );
    }
}

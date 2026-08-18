package dev.tabupgrade.animation;

import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.cosmetic.ModelGlyph;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlitchAnimationManagerTest {
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final GlitchAnimationManager.Timing FAST =
            new GlitchAnimationManager.Timing(10, 10, 10, 10, 10, 10, 1);

    @Test
    void followsStableIdleBurstRecoveryIdleSequence() {
        GlitchAnimationManager animations = new GlitchAnimationManager(7L, FAST);
        animations.sync(PLAYER, glitchStyle(), true, 0);

        assertEquals(GlitchFrame.IDLE, frame(animations, GlitchElement.PREFIX));
        assertTrue(animations.advance(9).isEmpty());
        assertEquals(Set.of(PLAYER), animations.advance(10));
        assertEquals(GlitchFrame.TEAR, frame(animations, GlitchElement.PREFIX));
        assertEquals(Set.of(PLAYER), animations.advance(11));
        assertEquals(GlitchFrame.ECHO, frame(animations, GlitchElement.PREFIX));
        assertEquals(Set.of(PLAYER), animations.advance(12));
        assertEquals(GlitchFrame.FRAGMENT, frame(animations, GlitchElement.PREFIX));
        assertEquals(Set.of(PLAYER), animations.advance(13));
        assertEquals(GlitchFrame.RECOVERY, frame(animations, GlitchElement.PREFIX));
        assertEquals(Set.of(PLAYER), animations.advance(14));
        assertEquals(GlitchFrame.IDLE, frame(animations, GlitchElement.PREFIX));
        assertTrue(animations.advance(15).isEmpty());
    }

    @Test
    void disablingAnimationsKeepsSelectionButReturnsStaticFrames() {
        ResolvedTabStyle selected = glitchStyle();
        GlitchAnimationManager animations = new GlitchAnimationManager(11L, FAST);
        animations.sync(PLAYER, selected, true, 0);
        assertTrue(animations.snapshot(PLAYER).animated());

        animations.sync(PLAYER, selected, false, 1);

        assertFalse(animations.snapshot(PLAYER).animated());
        assertTrue(animations.frames(PLAYER).active().isEmpty());
        assertEquals("glitch", selected.prefix().id());
        assertEquals("glitch_red", selected.suffix().id());
        assertEquals("glitch_blue", selected.background().id());
    }

    @Test
    void staticCosmeticsNeverEnterScheduler() {
        GlitchAnimationManager animations = new GlitchAnimationManager(13L, FAST);
        ResolvedTabStyle style = new ResolvedTabStyle(
                background("white"), model("crown", CosmeticType.PREFIX),
                model("heart", CosmeticType.SUFFIX)
        );

        animations.sync(PLAYER, style, true, 0);

        assertFalse(animations.snapshot(PLAYER).animated());
        assertTrue(animations.advance(100).isEmpty());
    }

    private static GlitchFrame frame(GlitchAnimationManager manager, GlitchElement element) {
        return manager.frames(PLAYER).frame(element).orElseThrow();
    }

    private static ResolvedTabStyle glitchStyle() {
        return new ResolvedTabStyle(
                background("glitch_blue"), model("glitch", CosmeticType.PREFIX),
                model("glitch_red", CosmeticType.SUFFIX)
        );
    }

    private static ModelGlyph model(String id, CosmeticType type) {
        return new ModelGlyph(
                id, type, id, "qchat." + type.name().toLowerCase() + '.' + id,
                new GlyphAsset("qchat:models", "\uE300", "qchat:font/test.png",
                        15, 16, 8, 10),
                0, 2, "PAPER", "~"
        );
    }

    private static BackgroundCosmetic background(String id) {
        LinkedHashMap<Integer, GlyphAsset> segments = new LinkedHashMap<>();
        for (int width : new int[]{1, 2, 4, 8, 16, 32, 64}) {
            segments.put(width, asset(width));
        }
        return new BackgroundCosmetic(
                id, id, "qchat.background." + id, asset(3), 3, segments, asset(3), 3,
                5, 5, "#FFFFFF", 0, 0, "PAPER"
        );
    }

    private static GlyphAsset asset(int width) {
        return new GlyphAsset(
                "qchat:backgrounds", "\uE100", "qchat:font/test.png",
                width, width + 1, 8, 10
        );
    }
}

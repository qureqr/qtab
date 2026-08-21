package dev.tabupgrade.cosmetic;

import dev.tabupgrade.animation.AnimationType;
import dev.tabupgrade.animation.CosmeticAnimationCatalog;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosmeticAnimationEffectTest {
    @Test
    void shaderIdsAndLoopPeriodsAreStableContracts() {
        Map<CosmeticAnimationEffect, Integer> ids = Map.ofEntries(
                Map.entry(CosmeticAnimationEffect.STATIC, 0),
                Map.entry(CosmeticAnimationEffect.AQUA_FLOAT, 1),
                Map.entry(CosmeticAnimationEffect.RAINBOW_FLOW, 2),
                Map.entry(CosmeticAnimationEffect.SLIME_FLOW, 3),
                Map.entry(CosmeticAnimationEffect.LAVA_FLOW, 4),
                Map.entry(CosmeticAnimationEffect.VOID_DRIFT, 5),
                Map.entry(CosmeticAnimationEffect.ICE_SHIMMER, 6),
                Map.entry(CosmeticAnimationEffect.TOXIC_BUBBLES, 7),
                Map.entry(CosmeticAnimationEffect.NEON_SCAN, 8),
                Map.entry(CosmeticAnimationEffect.GLITCH, 20),
                Map.entry(CosmeticAnimationEffect.GLITCH_RED, 21),
                Map.entry(CosmeticAnimationEffect.GLITCH_BLUE, 22),
                Map.entry(CosmeticAnimationEffect.GLITCH_PURPLE, 23)
        );
        Map<CosmeticAnimationEffect, Integer> periods = Map.ofEntries(
                Map.entry(CosmeticAnimationEffect.AQUA_FLOAT, 80),
                Map.entry(CosmeticAnimationEffect.RAINBOW_FLOW, 150),
                Map.entry(CosmeticAnimationEffect.SLIME_FLOW, 160),
                Map.entry(CosmeticAnimationEffect.LAVA_FLOW, 120),
                Map.entry(CosmeticAnimationEffect.VOID_DRIFT, 300),
                Map.entry(CosmeticAnimationEffect.ICE_SHIMMER, 100),
                Map.entry(CosmeticAnimationEffect.TOXIC_BUBBLES, 400),
                Map.entry(CosmeticAnimationEffect.NEON_SCAN, 120),
                Map.entry(CosmeticAnimationEffect.GLITCH, 80),
                Map.entry(CosmeticAnimationEffect.GLITCH_RED, 80),
                Map.entry(CosmeticAnimationEffect.GLITCH_BLUE, 80),
                Map.entry(CosmeticAnimationEffect.GLITCH_PURPLE, 80)
        );
        ids.forEach((effect, id) -> assertEquals(id.intValue(), effect.shaderId(), effect.name()));
        periods.forEach((effect, period) -> {
            assertEquals(period.intValue(), effect.periodTicks(), effect.name());
            assertEquals(0, 24_000 % period, effect.name());
        });
    }

    @Test
    void oldYamlIdsRemainCompatibleButExplicitEffectsDriveRuntime() {
        assertEquals(CosmeticAnimationEffect.AQUA_FLOAT,
                CosmeticAnimationEffect.legacyDefault(CosmeticType.BACKGROUND, "aqua_float"));
        assertEquals(CosmeticAnimationEffect.GLITCH_BLUE,
                CosmeticAnimationEffect.legacyDefault(CosmeticType.SUFFIX, "glitch_blue"));
        assertEquals(CosmeticAnimationEffect.STATIC,
                CosmeticAnimationEffect.legacyDefault(CosmeticType.PREFIX, "glitch_blue"));

        ModelGlyph explicit = new ModelGlyph("plain", CosmeticType.SUFFIX, "plain", "",
                GlyphAsset.none(), 0, 0, "PAPER", "", CosmeticAnimationEffect.GLITCH_RED);
        var spec = CosmeticAnimationCatalog.spec(explicit).orElseThrow();
        assertEquals(CosmeticAnimationEffect.GLITCH_RED, spec.effect());
        assertEquals(AnimationType.CLIENT, spec.type());
        assertFalse(spec.requiresServerFrames());
        assertTrue(explicit.animationEffect().animated());
        assertEquals(CosmeticAnimationEffect.STATIC,
                CosmeticAnimationEffect.parseOrStatic("FUTURE_UNKNOWN_EFFECT"));
    }
}

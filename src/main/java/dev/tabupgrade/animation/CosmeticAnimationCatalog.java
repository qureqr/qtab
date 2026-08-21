package dev.tabupgrade.animation;

import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.CosmeticAnimationEffect;
import dev.tabupgrade.cosmetic.CosmeticType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Adapter between explicit cosmetic metadata and renderer/GUI diagnostics. */
public final class CosmeticAnimationCatalog {
    /** Legacy public view retained for integrations compiled against QChat 2.1. */
    public static final Set<String> GLITCH_BACKGROUNDS = Set.of(
            "glitch_red", "glitch_blue", "glitch_purple"
    );
    /** Legacy public view retained for integrations compiled against QChat 2.1. */
    public static final Set<String> GLITCH_SUFFIXES = Set.of(
            "glitch", "glitch_red", "glitch_blue", "glitch_purple"
    );
    /** Legacy public view. Runtime code reads {@link Cosmetic#animationEffect()} instead. */
    public static final Map<String, AnimationSpec> CONTINUOUS_BACKGROUNDS = legacyContinuousBackgrounds();

    private CosmeticAnimationCatalog() {
    }

    public static Optional<AnimationSpec> spec(Cosmetic cosmetic) {
        if (cosmetic == null || !cosmetic.animationEffect().animated()) return Optional.empty();
        return Optional.of(AnimationSpec.client(cosmetic.animationEffect()));
    }

    /** Compatibility lookup for old callers; explicit YAML metadata is authoritative at runtime. */
    @Deprecated(forRemoval = false)
    public static Optional<AnimationSpec> spec(CosmeticType type, String id) {
        CosmeticAnimationEffect effect = CosmeticAnimationEffect.legacyDefault(type, id);
        return effect.animated() ? Optional.of(AnimationSpec.client(effect)) : Optional.empty();
    }

    public static boolean animated(Cosmetic cosmetic) {
        return spec(cosmetic).isPresent();
    }

    @Deprecated(forRemoval = false)
    public static boolean animated(CosmeticType type, String id) {
        return spec(type, id).isPresent();
    }

    private static Map<String, AnimationSpec> legacyContinuousBackgrounds() {
        LinkedHashMap<String, AnimationSpec> result = new LinkedHashMap<>();
        for (String id : CosmeticAnimationEffect.bundledAnimatedBackgroundIds()) {
            CosmeticAnimationEffect effect = CosmeticAnimationEffect.legacyDefault(CosmeticType.BACKGROUND, id);
            if (effect.mode() == CosmeticAnimationEffect.Mode.CONTINUOUS_PROCEDURAL) {
                result.put(id, AnimationSpec.client(effect));
            }
        }
        return Collections.unmodifiableMap(result);
    }

    public record AnimationSpec(CosmeticAnimationEffect effect, AnimationType type, int frameTicks) {
        public AnimationSpec {
            if (effect == null || !effect.animated()) {
                throw new IllegalArgumentException("Animated cosmetic requires a non-static effect");
            }
            if (type != AnimationType.CLIENT) {
                throw new IllegalArgumentException("QChat animations are evaluated client-side");
            }
            if (frameTicks < 1) throw new IllegalArgumentException("frameTicks must be positive");
        }

        public static AnimationSpec client(CosmeticAnimationEffect effect) {
            return new AnimationSpec(effect, AnimationType.CLIENT, effect.periodTicks());
        }

        /** Glitch bursts live in the client shader, so the old replacement-frame scheduler is dormant. */
        public boolean requiresServerFrames() {
            return false;
        }
    }
}

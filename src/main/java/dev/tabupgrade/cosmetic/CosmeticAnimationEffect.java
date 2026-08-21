package dev.tabupgrade.cosmetic;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Explicit visual animation assigned to a cosmetic definition.
 *
 * <p>The id is the stable shader/preview contract. It intentionally does not depend on a
 * texture's colour: an administrator can change an asset without accidentally changing how it
 * moves. {@link Mode} describes the visual behaviour, while transport remains client-side for
 * every non-static effect so already received chat components continue to animate.</p>
 */
public enum CosmeticAnimationEffect {
    STATIC(0, Mode.STATIC, 0),
    AQUA_FLOAT(1, Mode.CONTINUOUS_PROCEDURAL, 80),
    RAINBOW_FLOW(2, Mode.CONTINUOUS_PROCEDURAL, 150),
    SLIME_FLOW(3, Mode.CONTINUOUS_PROCEDURAL, 160),
    LAVA_FLOW(4, Mode.CONTINUOUS_PROCEDURAL, 120),
    VOID_DRIFT(5, Mode.CONTINUOUS_PROCEDURAL, 300),
    ICE_SHIMMER(6, Mode.CONTINUOUS_PROCEDURAL, 100),
    TOXIC_BUBBLES(7, Mode.CONTINUOUS_PROCEDURAL, 400),
    NEON_SCAN(8, Mode.CONTINUOUS_PROCEDURAL, 120),
    GLITCH(20, Mode.GLITCH_BURST, 80),
    GLITCH_RED(21, Mode.GLITCH_BURST, 80),
    GLITCH_BLUE(22, Mode.GLITCH_BURST, 80),
    GLITCH_PURPLE(23, Mode.GLITCH_BURST, 80);

    private static final Map<String, CosmeticAnimationEffect> LEGACY_BACKGROUNDS = Map.ofEntries(
            Map.entry("aqua_float", AQUA_FLOAT),
            Map.entry("rainbow_flow", RAINBOW_FLOW),
            Map.entry("slime_flow", SLIME_FLOW),
            Map.entry("lava_flow", LAVA_FLOW),
            Map.entry("void_drift", VOID_DRIFT),
            Map.entry("ice_shimmer", ICE_SHIMMER),
            Map.entry("toxic_bubbles", TOXIC_BUBBLES),
            Map.entry("neon_scan", NEON_SCAN),
            Map.entry("glitch_red", GLITCH_RED),
            Map.entry("glitch_blue", GLITCH_BLUE),
            Map.entry("glitch_purple", GLITCH_PURPLE)
    );
    private static final Map<String, CosmeticAnimationEffect> LEGACY_SUFFIXES = Map.of(
            "glitch", GLITCH,
            "glitch_red", GLITCH_RED,
            "glitch_blue", GLITCH_BLUE,
            "glitch_purple", GLITCH_PURPLE
    );

    private final int shaderId;
    private final Mode mode;
    private final int periodTicks;

    CosmeticAnimationEffect(int shaderId, Mode mode, int periodTicks) {
        this.shaderId = shaderId;
        this.mode = mode;
        this.periodTicks = periodTicks;
    }

    public int shaderId() {
        return shaderId;
    }

    public Mode mode() {
        return mode;
    }

    /** Nominal loop/preview period; glitch effects use it only as a diagnostic cadence. */
    public int periodTicks() {
        return periodTicks;
    }

    public boolean animated() {
        return mode != Mode.STATIC;
    }

    public static CosmeticAnimationEffect parse(String configured) {
        if (configured == null || configured.isBlank()) {
            throw new IllegalArgumentException("animation.type must not be blank");
        }
        try {
            return valueOf(configured.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unknown animation.type: " + configured, exception);
        }
    }

    /** Resource-pack/config forward compatibility: an unknown effect is rendered statically. */
    public static CosmeticAnimationEffect parseOrStatic(String configured) {
        try {
            return parse(configured);
        } catch (IllegalArgumentException ignored) {
            return STATIC;
        }
    }

    /** Compatibility for installations whose split YAML was created before animation metadata. */
    public static CosmeticAnimationEffect legacyDefault(CosmeticType type, String cosmeticId) {
        if (cosmeticId == null) return STATIC;
        String id = cosmeticId.trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case BACKGROUND -> LEGACY_BACKGROUNDS.getOrDefault(id, STATIC);
            case SUFFIX -> LEGACY_SUFFIXES.getOrDefault(id, STATIC);
            case PREFIX -> STATIC;
        };
    }

    /** Definitions that must be copied into older backgrounds.yml files on upgrade. */
    public static Set<String> bundledAnimatedBackgroundIds() {
        return LEGACY_BACKGROUNDS.keySet();
    }

    public enum Mode {
        STATIC,
        CONTINUOUS_PROCEDURAL,
        GLITCH_BURST
    }
}

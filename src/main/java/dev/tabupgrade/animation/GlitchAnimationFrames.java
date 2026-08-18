package dev.tabupgrade.animation;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** Immutable frame selection. Missing elements must use their original static glyph. */
public record GlitchAnimationFrames(Map<GlitchElement, GlitchFrame> active) {
    private static final GlitchAnimationFrames STATIC = new GlitchAnimationFrames(Map.of());

    public GlitchAnimationFrames {
        EnumMap<GlitchElement, GlitchFrame> copy = new EnumMap<>(GlitchElement.class);
        if (active != null) copy.putAll(active);
        active = Map.copyOf(copy);
    }

    public static GlitchAnimationFrames staticFrames() {
        return STATIC;
    }

    public Optional<GlitchFrame> frame(GlitchElement element) {
        return Optional.ofNullable(active.get(element));
    }
}

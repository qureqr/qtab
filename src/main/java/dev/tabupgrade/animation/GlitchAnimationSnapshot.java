package dev.tabupgrade.animation;

import java.util.EnumMap;
import java.util.Map;

/** Small debug snapshot; it never exposes mutable scheduler state. */
public record GlitchAnimationSnapshot(Map<GlitchElement, ElementState> elements) {
    public GlitchAnimationSnapshot {
        EnumMap<GlitchElement, ElementState> copy = new EnumMap<>(GlitchElement.class);
        if (elements != null) copy.putAll(elements);
        elements = Map.copyOf(copy);
    }

    public boolean animated() {
        return !elements.isEmpty();
    }

    public record ElementState(String cosmeticId, GlitchFrame frame, long nextTransitionTick) { }
}

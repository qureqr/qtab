package dev.tabupgrade.cosmetic;

import java.util.Objects;

/** Fully authorized concrete objects that are safe for the TAB renderer to consume. */
public record ResolvedTabStyle(
        BackgroundCosmetic background,
        ModelGlyph prefix,
        ModelGlyph suffix
) {
    public ResolvedTabStyle {
        Objects.requireNonNull(background, "background");
        Objects.requireNonNull(prefix, "prefix");
        Objects.requireNonNull(suffix, "suffix");
        if (prefix.type() != CosmeticType.PREFIX) {
            throw new IllegalArgumentException("prefix must have PREFIX type");
        }
        if (suffix.type() != CosmeticType.SUFFIX) {
            throw new IllegalArgumentException("suffix must have SUFFIX type");
        }
    }

    public PlayerCosmeticSelection selection() {
        return new PlayerCosmeticSelection(background.id(), prefix.id(), suffix.id());
    }
}

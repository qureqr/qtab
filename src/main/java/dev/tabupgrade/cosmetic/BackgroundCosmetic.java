package dev.tabupgrade.cosmetic;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Segmented nickname background.
 *
 * <p>The keys in {@link #bodySegments()} and {@link #segments()} are logical rendered widths.
 * They intentionally remain separate from each asset's raw bitmap/cursor advance.</p>
 */
public final class BackgroundCosmetic implements Cosmetic {
    private final String id;
    private final String displayName;
    private final String permission;
    private final GlyphAsset leftCap;
    private final int leftWidth;
    private final Map<Integer, GlyphAsset> bodySegments;
    private final Map<Integer, String> segments;
    private final GlyphAsset rightCap;
    private final int rightWidth;
    private final int paddingLeft;
    private final int paddingRight;
    private final String textColor;
    private final int gapBefore;
    private final int gapAfter;
    private final String guiMaterial;
    private final CosmeticAnimationEffect animationEffect;

    public BackgroundCosmetic(
            String id,
            String displayName,
            String permission,
            GlyphAsset leftCap,
            int leftWidth,
            Map<Integer, GlyphAsset> bodySegments,
            GlyphAsset rightCap,
            int rightWidth,
            int paddingLeft,
            int paddingRight,
            String textColor,
            int gapBefore,
            int gapAfter,
            String guiMaterial
    ) {
        this(id, displayName, permission, leftCap, leftWidth, bodySegments, rightCap, rightWidth,
                paddingLeft, paddingRight, textColor, gapBefore, gapAfter, guiMaterial,
                CosmeticAnimationEffect.legacyDefault(CosmeticType.BACKGROUND, id));
    }

    public BackgroundCosmetic(
            String id,
            String displayName,
            String permission,
            GlyphAsset leftCap,
            int leftWidth,
            Map<Integer, GlyphAsset> bodySegments,
            GlyphAsset rightCap,
            int rightWidth,
            int paddingLeft,
            int paddingRight,
            String textColor,
            int gapBefore,
            int gapAfter,
            String guiMaterial,
            CosmeticAnimationEffect animationEffect
    ) {
        this.id = clean(id).toLowerCase(Locale.ROOT);
        this.displayName = clean(displayName);
        this.permission = clean(permission);
        this.leftCap = leftCap == null ? GlyphAsset.none() : leftCap;
        this.leftWidth = leftWidth;
        this.bodySegments = immutableSorted(bodySegments);
        LinkedHashMap<Integer, String> glyphs = new LinkedHashMap<>();
        this.bodySegments.forEach((width, asset) -> glyphs.put(width, asset.glyph()));
        this.segments = Collections.unmodifiableMap(glyphs);
        this.rightCap = rightCap == null ? GlyphAsset.none() : rightCap;
        this.rightWidth = rightWidth;
        this.paddingLeft = paddingLeft;
        this.paddingRight = paddingRight;
        this.textColor = clean(textColor);
        this.gapBefore = gapBefore;
        this.gapAfter = gapAfter;
        this.guiMaterial = clean(guiMaterial);
        this.animationEffect = animationEffect == null
                ? CosmeticAnimationEffect.legacyDefault(CosmeticType.BACKGROUND, this.id)
                : animationEffect;
    }

    public static BackgroundCosmetic none() {
        return new BackgroundCosmetic(
                NONE_ID, "Без фона", "", GlyphAsset.none(), 0, Map.of(), GlyphAsset.none(), 0,
                0, 0, "#FFFFFF", 0, 0, "BARRIER"
        );
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public CosmeticType type() {
        return CosmeticType.BACKGROUND;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    @Override
    public String permission() {
        return permission;
    }

    public GlyphAsset leftCap() {
        return leftCap;
    }

    /** Logical cap width used by layout/decomposition code. */
    public int leftWidth() {
        return leftWidth;
    }

    public String leftGlyph() {
        return leftCap.glyph();
    }

    /** Rich per-segment metadata keyed by logical rendered width. */
    public Map<Integer, GlyphAsset> bodySegments() {
        return bodySegments;
    }

    /** Glyphs keyed by logical rendered width, directly consumable by the existing renderer. */
    public Map<Integer, String> segments() {
        return segments;
    }

    public GlyphAsset rightCap() {
        return rightCap;
    }

    /** Logical cap width used by layout/decomposition code. */
    public int rightWidth() {
        return rightWidth;
    }

    public String rightGlyph() {
        return rightCap.glyph();
    }

    public int paddingLeft() {
        return paddingLeft;
    }

    public int paddingRight() {
        return paddingRight;
    }

    public String textColor() {
        return textColor;
    }

    public int gapBefore() {
        return gapBefore;
    }

    public int gapAfter() {
        return gapAfter;
    }

    @Override
    public String guiMaterial() {
        return guiMaterial;
    }

    @Override
    public CosmeticAnimationEffect animationEffect() {
        return animationEffect;
    }

    /** All glyphs in one background are validated to use this font. */
    public String font() {
        if (!leftCap.font().isEmpty()) {
            return leftCap.font();
        }
        return bodySegments.values().stream().findFirst().map(GlyphAsset::font).orElse(rightCap.font());
    }

    public int ascent() {
        if (leftCap.height() > 0) {
            return leftCap.ascent();
        }
        return bodySegments.values().stream().findFirst().map(GlyphAsset::ascent).orElse(rightCap.ascent());
    }

    public int height() {
        if (leftCap.height() > 0) {
            return leftCap.height();
        }
        return bodySegments.values().stream().findFirst().map(GlyphAsset::height).orElse(rightCap.height());
    }

    private static Map<Integer, GlyphAsset> immutableSorted(Map<Integer, GlyphAsset> input) {
        if (input == null || input.isEmpty()) {
            return Map.of();
        }
        LinkedHashMap<Integer, GlyphAsset> result = new LinkedHashMap<>();
        input.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return Collections.unmodifiableMap(result);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof BackgroundCosmetic that)) {
            return false;
        }
        return leftWidth == that.leftWidth
                && rightWidth == that.rightWidth
                && paddingLeft == that.paddingLeft
                && paddingRight == that.paddingRight
                && gapBefore == that.gapBefore
                && gapAfter == that.gapAfter
                && id.equals(that.id)
                && displayName.equals(that.displayName)
                && permission.equals(that.permission)
                && leftCap.equals(that.leftCap)
                && bodySegments.equals(that.bodySegments)
                && rightCap.equals(that.rightCap)
                && textColor.equals(that.textColor)
                && guiMaterial.equals(that.guiMaterial)
                && animationEffect == that.animationEffect;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, displayName, permission, leftCap, leftWidth, bodySegments, rightCap,
                rightWidth, paddingLeft, paddingRight, textColor, gapBefore, gapAfter, guiMaterial,
                animationEffect);
    }

    @Override
    public String toString() {
        return "BackgroundCosmetic[id=" + id + ", displayName=" + displayName + "]";
    }
}

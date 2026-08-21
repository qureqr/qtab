package dev.tabupgrade.cosmetic;

import java.util.Locale;

/** A selectable prefix or suffix rendered by a custom bitmap-font glyph. */
public record ModelGlyph(
        String id,
        CosmeticType type,
        String displayName,
        String permission,
        GlyphAsset asset,
        int gapBefore,
        int gapAfter,
        String guiMaterial,
        String fallbackText,
        CosmeticAnimationEffect animationEffect
) implements Cosmetic {
    public ModelGlyph {
        id = normalizeId(id);
        displayName = clean(displayName);
        permission = clean(permission);
        asset = asset == null ? GlyphAsset.none() : asset;
        guiMaterial = clean(guiMaterial);
        fallbackText = fallbackText == null ? "" : fallbackText;
        animationEffect = animationEffect == null ? legacyAnimation(type, id) : animationEffect;
    }

    public ModelGlyph(
            String id, CosmeticType type, String displayName, String permission, GlyphAsset asset,
            int gapBefore, int gapAfter, String guiMaterial, String fallbackText
    ) {
        this(id, type, displayName, permission, asset, gapBefore, gapAfter, guiMaterial, fallbackText,
                legacyAnimation(type, id));
    }

    public ModelGlyph(
            String id,
            CosmeticType type,
            String displayName,
            String permission,
            String font,
            String glyph,
            String texturePath,
            int textureWidth,
            int advanceWidth,
            int ascent,
            int height,
            int gapBefore,
            int gapAfter,
            String guiMaterial,
            String fallbackText
    ) {
        this(id, type, displayName, permission,
                new GlyphAsset(font, glyph, texturePath, textureWidth, advanceWidth, ascent, height),
                gapBefore, gapAfter, guiMaterial, fallbackText);
    }

    public ModelGlyph(
            String id, CosmeticType type, String displayName, String permission, String font, String glyph,
            String texturePath, int textureWidth, int advanceWidth, int ascent, int height,
            int gapBefore, int gapAfter, String guiMaterial, String fallbackText,
            CosmeticAnimationEffect animationEffect
    ) {
        this(id, type, displayName, permission,
                new GlyphAsset(font, glyph, texturePath, textureWidth, advanceWidth, ascent, height),
                gapBefore, gapAfter, guiMaterial, fallbackText, animationEffect);
    }

    public static ModelGlyph none(CosmeticType type) {
        if (type == CosmeticType.BACKGROUND) {
            throw new IllegalArgumentException("A model glyph cannot be a background");
        }
        String displayName = type == CosmeticType.PREFIX ? "Без префикса" : "Без суффикса";
        return new ModelGlyph(NONE_ID, type, displayName, "", GlyphAsset.none(), 0, 0, "BARRIER", "");
    }

    public String font() {
        return asset.font();
    }

    public String glyph() {
        return asset.glyph();
    }

    public String texturePath() {
        return asset.texturePath();
    }

    public int textureWidth() {
        return asset.textureWidth();
    }

    public int advanceWidth() {
        return asset.advanceWidth();
    }

    /** Compatibility alias for renderer code that calls the cursor advance a width. */
    public int width() {
        return advanceWidth();
    }

    public int ascent() {
        return asset.ascent();
    }

    public int height() {
        return asset.height();
    }

    private static String normalizeId(String value) {
        return clean(value).toLowerCase(Locale.ROOT);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static CosmeticAnimationEffect legacyAnimation(CosmeticType type, String id) {
        return CosmeticAnimationEffect.legacyDefault(type, id);
    }
}

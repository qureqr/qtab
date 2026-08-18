package dev.tabupgrade.cosmetic;

/**
 * Resource-pack metadata for one bitmap font glyph.
 *
 * <p>{@code textureWidth} is the visible PNG width. {@code advanceWidth} is the amount by which
 * Minecraft moves its cursor; the two values deliberately are not assumed to be equal.</p>
 */
public record GlyphAsset(
        String font,
        String glyph,
        String texturePath,
        int textureWidth,
        int advanceWidth,
        int ascent,
        int height
) {
    public GlyphAsset {
        font = clean(font);
        glyph = glyph == null ? "" : glyph;
        texturePath = clean(texturePath);
    }

    public static GlyphAsset none() {
        return new GlyphAsset("", "", "", 0, 0, 0, 0);
    }

    public int codePoint() {
        if (glyph.codePointCount(0, glyph.length()) != 1) {
            throw new IllegalStateException("Glyph does not contain exactly one code point");
        }
        return glyph.codePointAt(0);
    }

    public boolean isEmpty() {
        return glyph.isEmpty();
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}

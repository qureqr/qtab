package dev.tabupgrade.badge;

import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.font.SpaceGlyphs;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BackgroundBuilder {
    private record CacheKey(String style, int width) { }

    private final Map<CacheKey, BackgroundResult> cache = new ConcurrentHashMap<>();
    private final SpaceGlyphs spaces;

    /** Compatibility constructor for the original pure decomposition tests. */
    public BackgroundBuilder() {
        this.spaces = null;
    }

    public BackgroundBuilder(SpaceGlyphs spaces) {
        this.spaces = spaces;
    }

    public BackgroundResult build(BackgroundCosmetic style, int requiredPixelWidth) {
        if (style.id().equals("none")) return new BackgroundResult(Component.empty(), 0);
        if (spaces == null) throw new IllegalStateException("SpaceGlyphs are required for bitmap advance correction");
        int target = Math.max(requiredPixelWidth, style.leftWidth() + style.rightWidth());
        return cache.computeIfAbsent(new CacheKey(style.id(), target), ignored -> create(style, target));
    }

    private BackgroundResult create(BackgroundCosmetic style, int targetWidth) {
        int remaining = targetWidth - style.leftWidth() - style.rightWidth();
        List<Integer> decomposition = decompose(remaining, style.bodySegments());
        Component result = corrected(style.leftCap(), style.leftWidth());
        for (int width : decomposition) {
            result = result.append(corrected(style.bodySegments().get(width), width));
        }
        result = result.append(corrected(style.rightCap(), style.rightWidth()));
        return new BackgroundResult(result, targetWidth, decomposition);
    }

    private Component corrected(GlyphAsset asset, int logicalWidth) {
        if (asset.isEmpty()) return Component.empty();
        Component component = Component.text(asset.glyph()).font(Key.key(asset.font()));
        int correction = logicalWidth - asset.advanceWidth();
        return correction == 0 ? component : component.append(spaces.space(correction));
    }

    private static List<Integer> decompose(int width, Map<Integer, GlyphAsset> segments) {
        int remaining = width;
        List<Integer> result = new ArrayList<>();
        for (int segment : segments.keySet().stream().sorted((a, b) -> Integer.compare(b, a)).toList()) {
            while (remaining >= segment) {
                result.add(segment);
                remaining -= segment;
            }
        }
        if (remaining != 0) throw new IllegalArgumentException("Cannot compose background body width " + width);
        return List.copyOf(result);
    }

    /** Original model overload retained for binary-decomposition compatibility. */
    public BackgroundResult build(BadgeStyle style, int requiredPixelWidth) {
        return cache.computeIfAbsent(new CacheKey(style.id(), requiredPixelWidth),
                ignored -> createLegacy(style, requiredPixelWidth));
    }

    private BackgroundResult createLegacy(BadgeStyle style, int required) {
        int remaining = Math.max(0, required - style.leftWidth() - style.rightWidth());
        StringBuilder glyphs = new StringBuilder(style.leftGlyph());
        List<Integer> decomposition = new ArrayList<>();
        for (int width : style.middleGlyphs().keySet().stream().sorted((a, b) -> Integer.compare(b, a)).toList()) {
            while (remaining >= width) {
                glyphs.append(style.middleGlyphs().get(width));
                decomposition.add(width);
                remaining -= width;
            }
        }
        if (remaining != 0) throw new IllegalArgumentException("Cannot compose width");
        glyphs.append(style.rightGlyph());
        return new BackgroundResult(Component.text(glyphs.toString()).font(style.font()), required, decomposition);
    }

    public void clear() {
        cache.clear();
    }
}

package dev.qchat.badge;

import dev.qchat.animation.GlitchFrame;
import dev.qchat.animation.GlitchFrameRegistry;
import dev.qchat.cosmetic.BackgroundCosmetic;
import dev.qchat.cosmetic.GlyphAsset;
import dev.qchat.font.SpaceGlyphs;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BackgroundBuilder {
    private record CacheKey(String style, int width, String variant) { }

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
        if (target > 512) return create(style, target, null, null);
        return cache.computeIfAbsent(new CacheKey(style.id(), target, "static"),
                ignored -> create(style, target, null, null));
    }

    public BackgroundResult build(BackgroundCosmetic style, int requiredPixelWidth,
                                  GlitchFrame frame, GlitchFrameRegistry animations) {
        if (style.id().equals("none")) return new BackgroundResult(Component.empty(), 0);
        if (spaces == null) throw new IllegalStateException("SpaceGlyphs are required for bitmap advance correction");
        int target = Math.max(requiredPixelWidth, style.leftWidth() + style.rightWidth());
        String variant = frame == null ? "static" : frame.id();
        if (target > 512) return create(style, target, frame, animations);
        return cache.computeIfAbsent(new CacheKey(style.id(), target, variant),
                ignored -> create(style, target, frame, animations));
    }

    private BackgroundResult create(BackgroundCosmetic style, int targetWidth,
                                    GlitchFrame frame, GlitchFrameRegistry animations) {
        int remaining = targetWidth - style.leftWidth() - style.rightWidth();
        List<Integer> decomposition = decompose(remaining, style.bodySegments());
        GlyphAsset left = animated(style, "left", style.leftCap(), frame, animations);
        Component result = corrected(left, style.leftWidth());
        for (int width : decomposition) {
            GlyphAsset body = style.bodySegments().get(width);
            result = result.append(corrected(
                    animated(style, Integer.toString(width), body, frame, animations), width
            ));
        }
        GlyphAsset right = animated(style, "right", style.rightCap(), frame, animations);
        result = result.append(corrected(right, style.rightWidth()));
        return new BackgroundResult(result, targetWidth, decomposition);
    }

    private static GlyphAsset animated(BackgroundCosmetic style, String piece, GlyphAsset idle,
                                       GlitchFrame frame, GlitchFrameRegistry animations) {
        return frame == null || animations == null
                ? idle
                : animations.backgroundAsset(style, piece, idle, frame);
    }

    private Component corrected(GlyphAsset asset, int logicalWidth) {
        if (asset.isEmpty()) return Component.empty();
        Component component = neutralGeometry(Component.text(asset.glyph()).font(Key.key(asset.font())));
        int correction = logicalWidth - asset.advanceWidth();
        return correction == 0 ? component : component.append(neutralGeometry(spaces.space(correction)));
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
        return cache.computeIfAbsent(new CacheKey(style.id(), requiredPixelWidth, "legacy"),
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

    private static Component neutralGeometry(Component component) {
        return component.color(NamedTextColor.WHITE)
                .decoration(TextDecoration.BOLD, false)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.UNDERLINED, false)
                .decoration(TextDecoration.STRIKETHROUGH, false)
                .decoration(TextDecoration.OBFUSCATED, false);
    }
}

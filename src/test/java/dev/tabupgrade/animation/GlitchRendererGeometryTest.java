package dev.tabupgrade.animation;

import dev.tabupgrade.badge.BackgroundBuilder;
import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.cosmetic.ModelGlyph;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import dev.tabupgrade.font.MinecraftFontMetrics;
import dev.tabupgrade.font.SpaceGlyphs;
import dev.tabupgrade.tab.RenderLayout;
import dev.tabupgrade.tab.TabRenderer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlitchRendererGeometryTest {
    private final MinecraftFontMetrics metrics = new MinecraftFontMetrics();
    private final Map<Integer, Integer> advances = new HashMap<>();

    @Test
    void cursorPositionIsIdenticalForIdleAndEveryBurstFrame() {
        SpaceGlyphs spaces = spaces();
        GlitchFrameRegistry registry = GlitchFrameRegistry.silent();
        TabRenderer renderer = new TabRenderer(
                metrics, new BackgroundBuilder(spaces), spaces, registry
        );
        BackgroundCosmetic background = background("glitch_blue");
        ModelGlyph prefix = ModelGlyph.none(CosmeticType.PREFIX);
        ModelGlyph suffix = model("glitch_red", CosmeticType.SUFFIX);
        ResolvedTabStyle style = new ResolvedTabStyle(background, prefix, suffix);
        registerAnimationAdvances();
        RenderLayout layout = renderer.layout("Kaufmoo", style);

        for (GlitchFrame frame : GlitchFrame.burstFrames()) {
            EnumMap<GlitchElement, GlitchFrame> current = new EnumMap<>(GlitchElement.class);
            current.put(GlitchElement.SUFFIX, frame);
            current.put(GlitchElement.BACKGROUND, frame);
            Component rendered = renderer.render("Kaufmoo", style, new GlitchAnimationFrames(current));

            assertEquals(layout.totalAdvance(), componentAdvance(rendered, null), frame.name());
        }
    }

    @Test
    void everyClientAnimatedConceptUsesItsStaticWidthStableGlyphs() {
        SpaceGlyphs spaces = spaces();
        GlitchFrameRegistry registry = GlitchFrameRegistry.silent();
        TabRenderer renderer = new TabRenderer(metrics, new BackgroundBuilder(spaces), spaces, registry);
        registerAnimationAdvances();
        for (String id : CosmeticAnimationCatalog.CONTINUOUS_BACKGROUNDS.keySet()) {
            ResolvedTabStyle style = new ResolvedTabStyle(
                    background(id), ModelGlyph.none(CosmeticType.PREFIX), ModelGlyph.none(CosmeticType.SUFFIX)
            );
            RenderLayout layout = renderer.layout("Player_123", style);
            Component rendered = renderer.render("Player_123", style, GlitchAnimationFrames.staticFrames());
            registerStaticBackgroundAdvances(style.background());
            assertEquals(layout.totalAdvance(), componentAdvance(rendered, null), id);
        }
    }

    private SpaceGlyphs spaces() {
        LinkedHashMap<Integer, String> positive = new LinkedHashMap<>();
        LinkedHashMap<Integer, String> negative = new LinkedHashMap<>();
        for (int bit = 1, index = 0; bit <= 128; bit <<= 1, index++) {
            int positiveCodePoint = 0xE200 + index;
            int negativeCodePoint = 0xE210 + index;
            positive.put(bit, glyph(positiveCodePoint));
            negative.put(bit, glyph(negativeCodePoint));
            advances.put(positiveCodePoint, bit);
            advances.put(negativeCodePoint, -bit);
        }
        return new SpaceGlyphs(Key.key("qchat:spaces"), positive, negative);
    }

    private void registerAnimationAdvances() {
        for (int codePoint = 0xE525; codePoint <= 0xE529; codePoint++) advances.put(codePoint, 16);
        int[] pieceAdvances = {4, 2, 3, 5, 9, 17, 33, 65, 4};
        int blueBase = 0xE62D;
        for (int state = 0; state < GlitchFrame.burstFrames().size(); state++) {
            for (int piece = 0; piece < pieceAdvances.length; piece++) {
                advances.put(blueBase + state * pieceAdvances.length + piece, pieceAdvances[piece]);
            }
        }
    }

    private void registerStaticBackgroundAdvances(BackgroundCosmetic background) {
        advances.put(background.leftCap().codePoint(), background.leftCap().advanceWidth());
        background.bodySegments().values().forEach(asset ->
                advances.put(asset.codePoint(), asset.advanceWidth()));
        advances.put(background.rightCap().codePoint(), background.rightCap().advanceWidth());
    }

    private static ModelGlyph model(String id, CosmeticType type) {
        return new ModelGlyph(
                id, type, id, "qchat." + type.name().toLowerCase() + '.' + id,
                new GlyphAsset("qchat:models", "\uE300", "qchat:font/"
                        + (type == CosmeticType.SUFFIX ? "suffixes/" : "prefixes/")
                        + id + ".png", 15, 16, 8, 10),
                type == CosmeticType.SUFFIX ? 2 : 0,
                type == CosmeticType.PREFIX ? 2 : 0,
                "PAPER", "~"
        );
    }

    private static BackgroundCosmetic background(String id) {
        LinkedHashMap<Integer, GlyphAsset> segments = new LinkedHashMap<>();
        for (int width : new int[]{1, 2, 4, 8, 16, 32, 64}) {
            segments.put(width, backgroundAsset(id, Integer.toString(width), width));
        }
        return new BackgroundCosmetic(
                id, id, "qchat.background." + id,
                backgroundAsset(id, "left", 3), 3, segments,
                backgroundAsset(id, "right", 3), 3,
                5, 5, "#FFFFFF", 0, 0, "PAPER"
        );
    }

    private static GlyphAsset backgroundAsset(String id, String piece, int width) {
        int codePoint = switch (piece) {
            case "left" -> 0xE100;
            case "1" -> 0xE101;
            case "2" -> 0xE102;
            case "4" -> 0xE103;
            case "8" -> 0xE104;
            case "16" -> 0xE105;
            case "32" -> 0xE106;
            case "64" -> 0xE107;
            case "right" -> 0xE108;
            default -> throw new IllegalArgumentException(piece);
        };
        return new GlyphAsset(
                "qchat:backgrounds", glyph(codePoint), "qchat:font/backgrounds/" + id + '/' + piece + ".png",
                width, width + 1, 8, 10
        );
    }

    private int componentAdvance(Component component, Key inheritedFont) {
        Key font = component.style().font() == null ? inheritedFont : component.style().font();
        int result = 0;
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            if (font == null || font.equals(Key.key("minecraft:default"))) {
                result += metrics.getWidth(text.content());
            } else {
                for (int offset = 0; offset < text.content().length();) {
                    int codePoint = text.content().codePointAt(offset);
                    Integer advance = advances.get(codePoint);
                    if (advance == null) throw new AssertionError("Missing advance for U+" + Integer.toHexString(codePoint));
                    result += advance;
                    offset += Character.charCount(codePoint);
                }
            }
        }
        for (Component child : component.children()) result += componentAdvance(child, font);
        return result;
    }

    private static String glyph(int codePoint) {
        return new String(Character.toChars(codePoint));
    }
}

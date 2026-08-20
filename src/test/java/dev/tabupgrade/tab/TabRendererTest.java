package dev.tabupgrade.tab;

import dev.tabupgrade.badge.BackgroundBuilder;
import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.cosmetic.ModelGlyph;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import dev.tabupgrade.font.MinecraftFontMetrics;
import dev.tabupgrade.font.SpaceGlyphs;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TabRendererTest {
    private static final Key BACKGROUND_FONT = Key.key("qchat:backgrounds");
    private static final Key MODEL_FONT = Key.key("qchat:models");
    private static final Key SPACE_FONT = Key.key("qchat:spaces");

    private final MinecraftFontMetrics metrics = new MinecraftFontMetrics();
    private final Map<Integer, Integer> customAdvances = new HashMap<>();
    private SpaceGlyphs spaces;
    private TabRenderer renderer;

    @BeforeEach
    void setUp() {
        LinkedHashMap<Integer, String> positive = new LinkedHashMap<>();
        LinkedHashMap<Integer, String> negative = new LinkedHashMap<>();
        for (int bit = 1, index = 0; bit <= 128; bit <<= 1, index++) {
            int positiveCodePoint = 0xE600 + index;
            int negativeCodePoint = 0xE610 + index;
            positive.put(bit, glyph(positiveCodePoint));
            negative.put(bit, glyph(negativeCodePoint));
            customAdvances.put(positiveCodePoint, bit);
            customAdvances.put(negativeCodePoint, -bit);
        }
        spaces = new SpaceGlyphs(SPACE_FONT, positive, negative);
        renderer = new TabRenderer(metrics, new BackgroundBuilder(spaces), spaces);
    }

    @Test
    void finalComponentCursorMatchesLayoutForPrefixBadgeNicknameAndSuffix() {
        BackgroundCosmetic adminRed = background("admin_red", "#FFFFFF", 0xE100);
        ModelGlyph prefix = model("admin", CosmeticType.PREFIX, 0xE300, 29, 30, 0, 3);
        ModelGlyph suffix = model("heart", CosmeticType.SUFFIX, 0xE400, 10, 11, 2, 0);
        register(adminRed);
        register(prefix);
        register(suffix);
        ResolvedTabStyle style = new ResolvedTabStyle(adminRed, prefix, suffix);

        RenderLayout layout = renderer.layout("The_Trap", style);
        Component rendered = renderer.render("The_Trap", style);

        assertEquals(48, layout.textWidth());
        assertEquals(58, layout.backgroundWidth());
        assertEquals(List.of(32, 16, 4), layout.backgroundSegments());
        assertEquals(5, layout.finalCorrection());
        assertEquals(104, layout.totalAdvance());
        assertEquals(layout.totalAdvance(), componentAdvance(rendered, null));
    }

    @Test
    void nicknamePaddingAndDecompositionReactToActualMinecraftWidths() {
        BackgroundCosmetic orange = background("orange", "#FFFFFF", 0xE100);
        ResolvedTabStyle style = new ResolvedTabStyle(
                orange, ModelGlyph.none(CosmeticType.PREFIX), ModelGlyph.none(CosmeticType.SUFFIX)
        );

        assertLayout(style, "Kaufmoo", 41, 51, List.of(32, 8, 4, 1));
        assertLayout(style, "The_Trap", 48, 58, List.of(32, 16, 4));
        assertLayout(style, "iiiiiiii", 16, 26, List.of(16, 4));
        assertLayout(style, "WWWWWWWW", 48, 58, List.of(32, 16, 4));
    }

    @Test
    void whiteUsesDarkNicknameAndAdminStaysWhite() {
        assertEquals(TextColor.color(0x202020), renderedNicknameColor(background("white", "#202020", 0xE100)));
        assertEquals(TextColor.color(0xFFFFFF), renderedNicknameColor(background("admin_red", "#FFFFFF", 0xE200)));
    }

    @Test
    void chatDisplayNameKeepsNicknameTextAndUsesItsPlainWidth() {
        BackgroundCosmetic background = background("orange", "#FFFFFF", 0xE100);
        ModelGlyph prefix = model("crown", CosmeticType.PREFIX, 0xE300, 13, 14, 0, 2);
        ModelGlyph suffix = model("heart", CosmeticType.SUFFIX, 0xE400, 10, 11, 2, 0);
        register(background);
        register(prefix);
        register(suffix);
        ResolvedTabStyle style = new ResolvedTabStyle(background, prefix, suffix);
        Component essentialsNickname = Component.text("~Kauf", NamedTextColor.AQUA)
                .append(Component.text("moo", NamedTextColor.RED));

        Component rendered = renderer.renderDisplayName(essentialsNickname, style);

        assertEquals(renderer.layout("~Kaufmoo", style).totalAdvance(), componentAdvance(rendered, null));
        assertEquals(TextColor.color(0xFFFFFF), textNodes(rendered).stream()
                .filter(node -> node.content().equals("~Kaufmoo"))
                .findFirst().orElseThrow().style().color());
    }

    @Test
    void chatFallbackPreservesEssentialsNicknameAndContainsNoCustomFontGlyphs() {
        ModelGlyph prefix = model("crown", CosmeticType.PREFIX, 0xE300, 13, 14, 0, 2);
        ModelGlyph suffix = model("heart", CosmeticType.SUFFIX, 0xE400, 10, 11, 2, 0);
        ResolvedTabStyle style = new ResolvedTabStyle(
                BackgroundCosmetic.none(), prefix, suffix
        );
        Component nickname = Component.text("~Kaufmoo", NamedTextColor.AQUA);

        Component fallback = renderer.fallbackDisplayName(nickname, style);

        assertEquals("[crown] ~Kaufmoo [heart]",
                PlainTextComponentSerializer.plainText().serialize(fallback));
        assertEquals(NamedTextColor.AQUA, textNodes(fallback).stream()
                .filter(node -> node.content().equals("~Kaufmoo"))
                .findFirst().orElseThrow().style().color());
    }

    @Test
    void chatWithoutBackgroundPreservesEssentialsNicknameFormatting() {
        ResolvedTabStyle style = new ResolvedTabStyle(
                BackgroundCosmetic.none(), ModelGlyph.none(CosmeticType.PREFIX),
                ModelGlyph.none(CosmeticType.SUFFIX)
        );
        Component nickname = Component.text("~Kaufmoo", NamedTextColor.AQUA)
                .decorate(TextDecoration.BOLD);

        Component rendered = renderer.renderDisplayName(nickname, style);
        TextComponent name = textNodes(rendered).stream()
                .filter(node -> node.content().equals("~Kaufmoo"))
                .findFirst().orElseThrow();

        assertEquals(NamedTextColor.AQUA, name.style().color());
        assertEquals(TextDecoration.State.TRUE, name.style().decoration(TextDecoration.BOLD));
    }

    @Test
    void customGeometryExplicitlyRejectsInheritedChatFormatting() {
        BackgroundCosmetic background = background("orange", "#FFFFFF", 0xE100);
        ModelGlyph prefix = model("crown", CosmeticType.PREFIX, 0xE300, 13, 14, 0, 2);
        ModelGlyph suffix = model("heart", CosmeticType.SUFFIX, 0xE400, 10, 11, 2, 0);
        register(background);
        register(prefix);
        register(suffix);
        Component rendered = renderer.renderDisplayName(
                Component.text("Kaufmoo", NamedTextColor.RED).decorate(TextDecoration.BOLD),
                new ResolvedTabStyle(background, prefix, suffix)
        );

        List<TextComponent> geometry = textNodes(rendered).stream()
                .filter(node -> node.style().font() != null
                        && !node.style().font().equals(Key.key("minecraft:default")))
                .toList();
        assertTrue(!geometry.isEmpty());
        for (TextComponent node : geometry) {
            assertEquals(NamedTextColor.WHITE, node.style().color());
            assertEquals(TextDecoration.State.FALSE, node.style().decoration(TextDecoration.BOLD));
            assertEquals(TextDecoration.State.FALSE, node.style().decoration(TextDecoration.ITALIC));
            assertEquals(TextDecoration.State.FALSE, node.style().decoration(TextDecoration.OBFUSCATED));
        }
    }

    private void assertLayout(
            ResolvedTabStyle style,
            String name,
            int expectedTextWidth,
            int expectedBackgroundWidth,
            List<Integer> expectedSegments
    ) {
        RenderLayout layout = renderer.layout(name, style);
        assertEquals(expectedTextWidth, layout.textWidth(), name);
        assertEquals(expectedBackgroundWidth, layout.backgroundWidth(), name);
        assertEquals(5, layout.paddingLeft(), name);
        assertEquals(5, layout.paddingRight(), name);
        assertEquals(expectedSegments, layout.backgroundSegments(), name);
        assertEquals(expectedBackgroundWidth, layout.totalAdvance(), name);
    }

    private TextColor renderedNicknameColor(BackgroundCosmetic background) {
        ResolvedTabStyle style = new ResolvedTabStyle(
                background, ModelGlyph.none(CosmeticType.PREFIX), ModelGlyph.none(CosmeticType.SUFFIX)
        );
        return textNodes(renderer.render("Kaufmoo", style)).stream()
                .filter(node -> node.content().equals("Kaufmoo"))
                .findFirst()
                .orElseThrow()
                .style()
                .color();
    }

    private BackgroundCosmetic background(String id, String color, int baseCodePoint) {
        LinkedHashMap<Integer, GlyphAsset> segments = new LinkedHashMap<>();
        int[] widths = {1, 2, 4, 8, 16, 32, 64};
        for (int index = 0; index < widths.length; index++) {
            int width = widths[index];
            segments.put(width, asset(BACKGROUND_FONT, baseCodePoint + index + 2, width, width + 1));
        }
        return new BackgroundCosmetic(
                id, id, "qchat.background." + id,
                asset(BACKGROUND_FONT, baseCodePoint, 3, 4), 3, segments,
                asset(BACKGROUND_FONT, baseCodePoint + 1, 3, 4), 3,
                5, 5, color, 0, 0, "PAPER"
        );
    }

    private ModelGlyph model(
            String id,
            CosmeticType type,
            int codePoint,
            int textureWidth,
            int advanceWidth,
            int gapBefore,
            int gapAfter
    ) {
        return new ModelGlyph(
                id, type, id, "qchat." + type.name().toLowerCase() + "." + id,
                asset(MODEL_FONT, codePoint, textureWidth, advanceWidth),
                gapBefore, gapAfter, "PAPER", "[" + id + "]"
        );
    }

    private GlyphAsset asset(Key font, int codePoint, int textureWidth, int advanceWidth) {
        return new GlyphAsset(
                font.asString(), glyph(codePoint), "qchat:font/test/" + Integer.toHexString(codePoint) + ".png",
                textureWidth, advanceWidth, 8, 10
        );
    }

    private void register(BackgroundCosmetic background) {
        register(background.leftCap());
        background.bodySegments().values().forEach(this::register);
        register(background.rightCap());
    }

    private void register(ModelGlyph model) {
        register(model.asset());
    }

    private void register(GlyphAsset asset) {
        customAdvances.put(asset.codePoint(), asset.advanceWidth());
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
                    Integer advance = customAdvances.get(codePoint);
                    if (advance == null) {
                        throw new AssertionError("No test advance for " + font + " U+" + Integer.toHexString(codePoint));
                    }
                    result += advance;
                    offset += Character.charCount(codePoint);
                }
            }
        }
        for (Component child : component.children()) {
            result += componentAdvance(child, font);
        }
        return result;
    }

    private static List<TextComponent> textNodes(Component component) {
        List<TextComponent> result = new ArrayList<>();
        collectText(component, result);
        return result;
    }

    private static void collectText(Component component, List<TextComponent> result) {
        if (component instanceof TextComponent text) {
            result.add(text);
        }
        component.children().forEach(child -> collectText(child, result));
    }

    private static String glyph(int codePoint) {
        return new String(Character.toChars(codePoint));
    }
}

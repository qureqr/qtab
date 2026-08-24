package dev.tabupgrade.animation;

import dev.tabupgrade.badge.BackgroundBuilder;
import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.CosmeticAnimationEffect;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.cosmetic.ModelGlyph;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import dev.tabupgrade.font.AquaFloatText;
import dev.tabupgrade.font.MinecraftFontMetrics;
import dev.tabupgrade.font.SpaceGlyphs;
import dev.tabupgrade.tab.TabRenderer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContinuousShaderAnimationTest {
    private static final List<String> IDS = List.of(
            "aqua_float", "rainbow_flow", "slime_flow", "lava_flow",
            "void_drift", "ice_shimmer", "toxic_bubbles", "neon_scan"
    );
    private static final List<String> PIECES = List.of("left", "1", "2", "4", "8", "16", "32", "64", "right");
    private static final Map<String, Integer> CONTINUOUS_PERIODS = Map.of(
            "QCHAT_AQUA_PERIOD_TICKS", 80,
            "QCHAT_RAINBOW_PERIOD_TICKS", 150,
            "QCHAT_SLIME_PERIOD_TICKS", 160,
            "QCHAT_LAVA_PERIOD_TICKS", 120,
            "QCHAT_VOID_PERIOD_TICKS", 300,
            "QCHAT_ICE_PERIOD_TICKS", 100,
            "QCHAT_TOXIC_PERIOD_TICKS", 400,
            "QCHAT_NEON_PERIOD_TICKS", 120
    );
    private static final List<String> EFFECT_FUNCTIONS = List.of(
            "qchat_aqua_float", "qchat_rainbow_flow", "qchat_slime_flow", "qchat_lava_flow",
            "qchat_void_drift", "qchat_ice_shimmer", "qchat_toxic_bubbles", "qchat_neon_scan"
    );
    private static final Map<String, Integer> SEMANTIC_EFFECT_IDS = Map.ofEntries(
            Map.entry("QCHAT_AQUA_FLOAT", 1),
            Map.entry("QCHAT_RAINBOW_FLOW", 2),
            Map.entry("QCHAT_SLIME_FLOW", 3),
            Map.entry("QCHAT_LAVA_FLOW", 4),
            Map.entry("QCHAT_VOID_DRIFT", 5),
            Map.entry("QCHAT_ICE_SHIMMER", 6),
            Map.entry("QCHAT_TOXIC_BUBBLES", 7),
            Map.entry("QCHAT_NEON_SCAN", 8),
            Map.entry("QCHAT_GLITCH", 20),
            Map.entry("QCHAT_GLITCH_RED", 21),
            Map.entry("QCHAT_GLITCH_BLUE", 22),
            Map.entry("QCHAT_GLITCH_PURPLE", 23)
    );

    @Test
    void everyContinuousBackgroundCarriesItsExclusiveShaderMarker() throws IOException {
        Path root = Path.of("resource-pack", "assets", "qchat", "textures", "font", "backgrounds");
        for (int mode = 0; mode < IDS.size(); mode++) {
            for (String piece : PIECES) {
                assertMarker(root.resolve(IDS.get(mode)).resolve(piece + ".png"), 240 + mode);
            }
        }
    }

    @Test
    void glitchBackgroundsSuffixesAndBurstFramesKeepPermanentClientMarkers() throws IOException {
        Path textures = Path.of("resource-pack", "assets", "qchat", "textures", "font");
        List<String> backgrounds = List.of("glitch_red", "glitch_blue", "glitch_purple");
        for (int index = 0; index < backgrounds.size(); index++) {
            String id = backgrounds.get(index);
            assertMarker(textures.resolve("backgrounds").resolve(id).resolve("8.png"), 232 + index);
            assertMarker(textures.resolve("frames/backgrounds").resolve(id).resolve("tear/8.png"), 232 + index);
        }
        List<String> suffixes = List.of("glitch", "glitch_red", "glitch_blue", "glitch_purple");
        for (int index = 0; index < suffixes.size(); index++) {
            String id = suffixes.get(index);
            assertMarker(textures.resolve("suffixes").resolve(id + ".png"), 235 + index);
            assertMarker(textures.resolve("frames/suffixes").resolve(id).resolve("echo.png"), 235 + index);
        }
    }

    @Test
    void allTextPipelinesUseTheGameTimeAnimationInclude() throws IOException {
        Path shaders = Path.of("resource-pack", "assets", "minecraft", "shaders");
        String include = Files.readString(shaders.resolve("include/qchat_animation.glsl"), StandardCharsets.UTF_8);
        assertTrue(include.contains("GameTime"));
        assertTrue(include.contains("qchat_phase"));
        assertTrue(include.contains("qchat_hsv_to_rgb"));

        for (String name : List.of(
                "rendertype_text.fsh", "rendertype_text_see_through.fsh",
                "rendertype_text_intensity.fsh", "rendertype_text_intensity_see_through.fsh"
        )) {
            String shader = Files.readString(shaders.resolve("core").resolve(name), StandardCharsets.UTF_8);
            assertTrue(shader.contains("<minecraft:qchat_animation.glsl>"), name);
            assertTrue(shader.contains("qchat_animate_text"), name);
            assertEquals(1, occurrences(shader, "qchat_animation_mode(texel)"), name);
            assertTrue(shader.contains("qchat_visual_pixel(Sampler0, texCoord0)"), name);
            assertTrue(shader.indexOf("qchat_visual_pixel(Sampler0, texCoord0)")
                    < shader.indexOf("qchat_animation_mode(texel)"),
                    name + " must evaluate UV derivatives outside the marker branch");
            assertTrue(shader.contains(
                    "qchat_animate_text(Sampler0, texCoord0, texel, qchat_mode, qchat_pixel)"), name);
        }
    }

    @Test
    void continuousEffectsUseDistinctGlobalProceduresAndLoopSafePeriods() throws IOException {
        String shader = shaderInclude();

        assertTrue(shader.contains("vec2 qchat_visual_pixel(sampler2D sampler, vec2 uv)"));
        assertTrue(shader.contains("fwidth(uv) * atlas_size"));
        assertTrue(shader.contains("gl_FragCoord.xy * source_texels_per_screen_pixel"));
        assertTrue(shader.contains("qchat_cycle_distance"));
        assertTrue(shader.contains("qchat_torus_delta"));
        for (String function : EFFECT_FUNCTIONS) {
            assertTrue(shader.contains("vec3 " + function + "("), function);
            assertEquals(2, occurrences(shader, function + "("),
                    function + " must have one definition and one call");
        }
        assertFalse(shader.contains("qchat_shape_shade"),
                "Local piece luma must not leak seams into continuous fields");

        // Aqua/Lava/Void/Ice/Neon preserve the authored pixel-art texel as their
        // dominant color, blending a traveling effect on top through a mask instead
        // of replacing the artwork with a purely procedural gradient (regression guard
        // for the bug where in-game rendering diverged from the resource-pack preview).
        // Rainbow/Slime/Toxic were deliberately kept fully procedural: their authored
        // idle texture already bakes a fixed rainbow/blob/ring layout at a fixed
        // position, so a second, independently-traveling BASE+EFFECT overlay produced
        // two mismatched patterns fighting each other and looked worse in-game.
        List<String> maskedEffects = List.of(
                "qchat_aqua_float", "qchat_lava_flow",
                "qchat_void_drift", "qchat_ice_shimmer", "qchat_neon_scan"
        );
        for (String function : maskedEffects) {
            assertTrue(shader.contains("vec3 " + function + "(vec2 pixel, out float mask)"),
                    function + " must expose its traveling effect as a mask, not the final color");
        }
        for (String function : List.of("qchat_rainbow_flow", "qchat_slime_flow", "qchat_toxic_bubbles")) {
            assertTrue(shader.contains("vec3 " + function + "(vec2 pixel)"),
                    function + " is deliberately fully procedural, not BASE+EFFECT");
        }
        assertTrue(shader.contains("vec3 base = texel.rgb;"),
                "qchat_animate_text must start the masked continuous effects from the real sampled pixel");
        for (String function : maskedEffects) {
            int call = shader.indexOf(function + "(pixel, mask)");
            assertTrue(call >= 0, function + " must be called with the shared mask out-parameter");
            int mixAfter = shader.indexOf("mix(base, effect, clamp(mask, 0.0, 1.0))", call);
            assertTrue(mixAfter >= 0 && mixAfter < call + 400,
                    function + " must blend its effect onto base right after computing the mask");
        }
        CONTINUOUS_PERIODS.forEach((constant, expected) -> {
            double actual = shaderConstant(shader, constant);
            assertEquals(expected, actual, 0.0, constant);
            assertEquals(0, 24000 % expected, constant + " must divide the GameTime cycle");
        });

        // These fractional temporal multipliers caused a visible discontinuity
        // whenever the old wrapped phase jumped from one back to zero.
        for (String unsafe : List.of(
                "phase * 1.35", "phase * 1.4", "phase * 0.7",
                "phase * 0.45", "phase * 1.2", "phase * 0.35",
                "phase * 1.7", "phase * 2.3"
        )) {
            assertFalse(shader.contains(unsafe), unsafe);
        }
    }

    @Test
    void glitchShaderIsStaticMostOfTheTimeAndKeepsFourPersonalities() throws IOException {
        String shader = shaderInclude();
        double slotTicks = shaderConstant(shader, "QCHAT_GLITCH_SLOT_TICKS");
        double startMin = shaderConstant(shader, "QCHAT_GLITCH_START_MIN");
        double startSpan = shaderConstant(shader, "QCHAT_GLITCH_START_SPAN");
        double lengthMin = shaderConstant(shader, "QCHAT_GLITCH_LENGTH_MIN");
        double lengthSpan = shaderConstant(shader, "QCHAT_GLITCH_LENGTH_SPAN");
        double gate = shaderConstant(shader, "QCHAT_GLITCH_GATE");

        assertEquals(80.0, slotTicks, 0.0, "Shader cadence must match GLITCH metadata");
        assertEquals(0.0, 24000.0 % slotTicks, 0.0);
        assertTrue(startMin + startSpan + lengthMin + lengthSpan < 1.0,
                "Every slot boundary must be reached while the glitch is idle");
        double averageBurstDuty = (lengthMin + lengthSpan * 0.5) * (1.0 - gate);
        assertTrue(averageBurstDuty < 0.10,
                "Glitch must be visually idle at least 90% of the time on average");

        assertTrue(shader.contains("vec4 qchat_glitch_burst("));
        assertTrue(shader.contains("if (activity <= 0.0)"));
        assertTrue(shader.indexOf("if (activity <= 0.0)") < shader.indexOf("vec4 sample_left = texture"),
                "Idle glitch fragments must return before shifted texture samples");
        assertTrue(shader.contains("// Red: one torn band"));
        assertTrue(shader.contains("// Blue: narrow scanline desynchronization"));
        assertTrue(shader.contains("// Purple: the softest variant"));
        assertTrue(shader.contains("// Generic: restrained RGB channel separation"));

        SEMANTIC_EFFECT_IDS.forEach((constant, expected) ->
                assertEquals(expected, shaderIntConstant(shader, constant), constant));

        // Marker ABI: existing generated PNGs must decode without regeneration.
        assertTrue(shader.contains("bytes.a >= 240 && bytes.a <= 247"));
        assertTrue(shader.contains("return bytes.a - 239"));
        assertTrue(shader.contains("bytes.a >= 232 && bytes.a <= 234"));
        assertTrue(shader.contains("return bytes.a - 211"));
        assertTrue(shader.contains("bytes.a == 235"));
        assertTrue(shader.contains("return QCHAT_GLITCH"));
        assertTrue(shader.contains("bytes.a >= 236 && bytes.a <= 238"));
        assertTrue(shader.contains("return bytes.a - 215"));
        assertTrue(shader.contains("bool suffix = qchat_is_glitch_suffix(texel)"));
        assertTrue(shader.contains("if (qchat_animation_mode(sample_left) == mode)"));
        assertTrue(shader.contains("if (qchat_animation_mode(sample_right) == mode)"));
        assertTrue(shader.contains("vec3 base = texel.rgb;"),
                "Idle and active glitch fragments must both start from the real sampled pixel, not an "
                        + "invented procedural color, or the authored pixel-art detail is discarded");
        assertTrue(shader.indexOf("vec3 base = texel.rgb;") < shader.indexOf("if (activity <= 0.0)"),
                "The real texel must back the idle return value");
        int suffixGuard = shader.indexOf("if (suffix) {");
        int neighborSample = shader.indexOf("vec4 sample_left = texture");
        assertTrue(suffixGuard >= 0 && suffixGuard < neighborSample,
                "Segmented backgrounds must never sample adjacent atlas texels");
    }

    @Test
    void allTextVertexPipelinesUseTheScopedAquaWave() throws IOException {
        Path shaders = Path.of("resource-pack", "assets", "minecraft", "shaders");
        String include = Files.readString(
                shaders.resolve("include/qchat_aqua_vertex.glsl"), StandardCharsets.UTF_8
        );
        assertTrue(include.contains("GameTime"));
        assertTrue(include.contains("QCHAT_AQUA_AMPLITUDE = 0.85"));
        assertTrue(include.contains("QCHAT_AQUA_VERTEX_PERIOD_TICKS = 80.0"));
        assertTrue(include.contains("sin(wave_phase)"));
        assertTrue(include.contains("logical_position.y +="));
        assertFalse(include.contains("logical_position.x"));
        assertFalse(include.contains("ScreenSize"));
        assertFalse(include.contains("round("));

        for (String name : List.of(
                "rendertype_text.vsh", "rendertype_text_see_through.vsh",
                "rendertype_text_intensity.vsh", "rendertype_text_intensity_see_through.vsh"
        )) {
            String shader = Files.readString(shaders.resolve("core").resolve(name), StandardCharsets.UTF_8);
            assertTrue(shader.contains("<minecraft:qchat_aqua_vertex.glsl>"), name);
            assertTrue(shader.contains("qchat_apply_aqua_vertex"), name);
            assertTrue(shader.contains("minecraft:globals.glsl"), name);
            assertTrue(shader.indexOf("qchat_apply_aqua_vertex")
                    < shader.indexOf("gl_Position = ProjMat * ModelViewMat * vec4(text_position"), name);
        }
    }

    @Test
    void explicitAquaEffectKeepsTheVanillaNicknameFontForAnyCosmeticId() {
        SpaceGlyphs spaces = spaces();
        TabRenderer renderer = new TabRenderer(
                new MinecraftFontMetrics(), new BackgroundBuilder(spaces), spaces
        );
        Component rendered = renderer.render("Kaufmoo", new ResolvedTabStyle(
                background("custom_aqua_wave", CosmeticAnimationEffect.AQUA_FLOAT),
                ModelGlyph.none(CosmeticType.PREFIX),
                ModelGlyph.none(CosmeticType.SUFFIX)
        ));

        assertTrue(hasFont(rendered, Key.key("minecraft:default")));
        assertFalse(hasFontPrefix(rendered, "nickname_"));
        assertFalse(Files.exists(Path.of("resource-pack", "assets", "qchat", "font", "nickname_normal.json")));

        List<TextComponent> nameGlyphs = textNodes(rendered).stream()
                .filter(node -> node.style().font() != null
                        && node.style().font().equals(AquaFloatText.DEFAULT_FONT)
                        && !node.content().isEmpty())
                .toList();
        assertEquals(7, nameGlyphs.size());
        for (int index = 0; index < nameGlyphs.size(); index++) {
            assertEquals(AquaFloatText.markerColor(index), nameGlyphs.get(index).style().color());
        }

        Component chatNameplate = renderer.renderDisplayName(
                Component.text("Kaufmoo"),
                new ResolvedTabStyle(
                        background("custom_aqua_wave", CosmeticAnimationEffect.AQUA_FLOAT),
                        ModelGlyph.none(CosmeticType.PREFIX),
                        ModelGlyph.none(CosmeticType.SUFFIX)
                )
        );
        List<TextComponent> chatGlyphs = textNodes(chatNameplate).stream()
                .filter(node -> node.style().font() != null
                        && node.style().font().equals(AquaFloatText.DEFAULT_FONT)
                        && !node.content().isEmpty())
                .toList();
        assertEquals(7, chatGlyphs.size(), "Chat history must retain the same client-side markers");
        for (int index = 0; index < chatGlyphs.size(); index++) {
            assertEquals(AquaFloatText.markerColor(index), chatGlyphs.get(index).style().color());
        }
    }

    @Test
    void nonAquaNicknameAndCosmeticGeometryNeverReceiveAquaMarkers() {
        SpaceGlyphs spaces = spaces();
        TabRenderer renderer = new TabRenderer(
                new MinecraftFontMetrics(), new BackgroundBuilder(spaces), spaces
        );
        for (BackgroundCosmetic background : List.of(
                background("rainbow_flow", CosmeticAnimationEffect.RAINBOW_FLOW),
                background("aqua_float", CosmeticAnimationEffect.STATIC)
        )) {
            Component rendered = renderer.render("Kaufmoo", new ResolvedTabStyle(
                    background, ModelGlyph.none(CosmeticType.PREFIX),
                    ModelGlyph.none(CosmeticType.SUFFIX)
            ));

            for (TextComponent node : textNodes(rendered)) {
                TextColor color = node.style().color();
                assertFalse(color != null && isAquaMarker(color),
                        background.id() + ":" + node.content());
            }
        }
    }

    private static boolean hasFont(Component component, Key wanted) {
        if (wanted.equals(component.style().font())) return true;
        return component.children().stream().anyMatch(child -> hasFont(child, wanted));
    }

    private static String shaderInclude() throws IOException {
        return Files.readString(
                Path.of("resource-pack", "assets", "minecraft", "shaders", "include", "qchat_animation.glsl"),
                StandardCharsets.UTF_8
        );
    }

    private static double shaderConstant(String shader, String name) {
        Pattern pattern = Pattern.compile("const\\s+float\\s+" + Pattern.quote(name)
                + "\\s*=\\s*([0-9]+(?:\\.[0-9]+)?)\\s*;");
        Matcher matcher = pattern.matcher(shader);
        assertTrue(matcher.find(), name);
        return Double.parseDouble(matcher.group(1));
    }

    private static int shaderIntConstant(String shader, String name) {
        Pattern pattern = Pattern.compile("const\\s+int\\s+" + Pattern.quote(name)
                + "\\s*=\\s*([0-9]+)\\s*;");
        Matcher matcher = pattern.matcher(shader);
        assertTrue(matcher.find(), name);
        return Integer.parseInt(matcher.group(1));
    }

    private static int occurrences(String value, String needle) {
        int result = 0;
        int cursor = 0;
        while ((cursor = value.indexOf(needle, cursor)) >= 0) {
            result++;
            cursor += needle.length();
        }
        return result;
    }

    private static boolean isAquaMarker(TextColor color) {
        if (color.red() != AquaFloatText.MARKER_RED
                || color.green() != AquaFloatText.MARKER_GREEN) {
            return false;
        }
        int delta = color.blue() - AquaFloatText.MARKER_BLUE_BASE;
        return delta >= 0 && delta <= 60 && delta % AquaFloatText.MARKER_BLUE_STEP == 0;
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

    private static void assertMarker(Path path, int markerAlpha) throws IOException {
        BufferedImage image = ImageIO.read(path.toFile());
        boolean foundInk = false;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                int alpha = argb >>> 24;
                if (alpha == 0) continue;
                foundInk = true;
                assertEquals(markerAlpha, alpha, path.toString());
                assertEquals(0x5, (argb >>> 16) & 0x0F, "red marker");
                assertEquals(0xA, (argb >>> 8) & 0x0F, "green marker");
                assertEquals(0x3, argb & 0x0F, "blue marker");
            }
        }
        assertTrue(foundInk, path.toString());
    }

    private static boolean hasFontPrefix(Component component, String prefix) {
        Key font = component.style().font();
        if (font != null && font.namespace().equals("qchat") && font.value().startsWith(prefix)) return true;
        return component.children().stream().anyMatch(child -> hasFontPrefix(child, prefix));
    }

    private static SpaceGlyphs spaces() {
        LinkedHashMap<Integer, String> positive = new LinkedHashMap<>();
        LinkedHashMap<Integer, String> negative = new LinkedHashMap<>();
        for (int bit = 1, index = 0; bit <= 128; bit <<= 1, index++) {
            positive.put(bit, glyph(0xE200 + index));
            negative.put(bit, glyph(0xE210 + index));
        }
        return new SpaceGlyphs(Key.key("qchat:spaces"), positive, negative);
    }

    private static BackgroundCosmetic background(String id) {
        return background(id, CosmeticAnimationEffect.legacyDefault(CosmeticType.BACKGROUND, id));
    }

    private static BackgroundCosmetic background(String id, CosmeticAnimationEffect animationEffect) {
        LinkedHashMap<Integer, GlyphAsset> segments = new LinkedHashMap<>();
        int codePoint = 0xE941;
        for (int width : new int[]{1, 2, 4, 8, 16, 32, 64}) {
            segments.put(width, asset(id, Integer.toString(width), width, codePoint++));
        }
        return new BackgroundCosmetic(
                id, id, "qchat.background." + id,
                asset(id, "left", 3, 0xE940), 3, segments,
                asset(id, "right", 3, 0xE948), 3,
                5, 5, "#FFFFFF", 0, 0, "PAPER", animationEffect
        );
    }

    private static GlyphAsset asset(String id, String piece, int width, int codePoint) {
        return new GlyphAsset(
                "qchat:backgrounds", glyph(codePoint),
                "qchat:font/backgrounds/" + id + '/' + piece + ".png",
                width, width + 1, 8, 10
        );
    }

    private static String glyph(int codePoint) {
        return new String(Character.toChars(codePoint));
    }
}

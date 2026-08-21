package dev.tabupgrade.font;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Marks default-font nickname glyphs for the client-side Aqua Float vertex shader.
 *
 * <p>The marker palette is deliberately carried by {@code TextColor}: a vanilla font
 * identifier does not reach the text shader, while every vertex of one glyph retains
 * its component colour. The shader restores canonical white (and vanilla's 25% shadow)
 * before rasterisation, so the marker never changes the visible font.</p>
 */
public final class AquaFloatText {
    public static final Key DEFAULT_FONT = Key.key("minecraft:default");
    public static final int PHASE_COUNT = 16;
    public static final int MARKER_RED = 252;
    public static final int MARKER_GREEN = 248;
    public static final int MARKER_BLUE_BASE = 192;
    public static final int MARKER_BLUE_STEP = 4;

    private AquaFloatText() {
    }

    public static Component render(String text) {
        Component result = Component.empty();
        int phase = 0;
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            result = result.append(character(codePoint, phase));
            offset += Character.charCount(codePoint);
            phase = (phase + 1) % PHASE_COUNT;
        }
        return result;
    }

    private static Component character(int codePoint, int phase) {
        return Component.text(new String(Character.toChars(codePoint)))
                .font(DEFAULT_FONT)
                .color(markerColor(phase))
                .decoration(TextDecoration.BOLD, false)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.UNDERLINED, false)
                .decoration(TextDecoration.STRIKETHROUGH, false)
                .decoration(TextDecoration.OBFUSCATED, false);
    }

    public static TextColor markerColor(int phase) {
        int normalized = Math.floorMod(phase, PHASE_COUNT);
        return TextColor.color(
                MARKER_RED,
                MARKER_GREEN,
                MARKER_BLUE_BASE + normalized * MARKER_BLUE_STEP
        );
    }
}

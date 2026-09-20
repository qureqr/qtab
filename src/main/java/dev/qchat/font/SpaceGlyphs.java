package dev.qchat.font;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/** Exact signed advances using the bundled 1..128 pixel space glyphs. */
public final class SpaceGlyphs {
    public static final int MAX_ADVANCE = 4096;
    private final Key font;
    private final Map<Integer, String> positive;
    private final Map<Integer, String> negative;
    private final Map<Integer, Component> cache = new ConcurrentHashMap<>();

    public SpaceGlyphs(Key font, Map<Integer, String> positive, Map<Integer, String> negative) {
        this.font = Objects.requireNonNull(font);
        this.positive = Map.copyOf(positive);
        this.negative = Map.copyOf(negative);
        validate(this.positive, "spaces.positive");
        validate(this.negative, "spaces.negative");
    }

    private static void validate(Map<Integer, String> glyphs, String path) {
        for (int width = 1; width <= 128; width <<= 1) {
            if (!glyphs.containsKey(width) || glyphs.get(width).isEmpty()) {
                throw new IllegalArgumentException("Отсутствует символ " + path + "." + width);
            }
        }
    }

    public Component positiveSpace(int pixels) {
        requireRange(pixels);
        return space(Math.abs(pixels));
    }

    public Component negativeSpace(int pixels) {
        requireRange(pixels);
        return space(-Math.abs(pixels));
    }

    public Component space(int pixels) {
        requireRange(pixels);
        return Math.abs(pixels) <= 256 ? cache.computeIfAbsent(pixels, this::build) : build(pixels);
    }

    private static void requireRange(int pixels) {
        if (pixels < -MAX_ADVANCE || pixels > MAX_ADVANCE) {
            throw new IllegalArgumentException("Сдвиг должен быть в диапазоне -4096..4096 пикселей");
        }
    }

    private Component build(int pixels) {
        Map<Integer, String> glyphs = pixels < 0 ? negative : positive;
        int remaining = Math.abs(pixels);
        StringBuilder text = new StringBuilder();
        for (int width = 128; width >= 1; width >>= 1) {
            while (remaining >= width) {
                text.append(glyphs.get(width));
                remaining -= width;
            }
        }
        return Component.text(text.toString()).font(font).color(NamedTextColor.WHITE)
                .decoration(TextDecoration.BOLD, false).decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.UNDERLINED, false).decoration(TextDecoration.STRIKETHROUGH, false)
                .decoration(TextDecoration.OBFUSCATED, false);
    }
}

package dev.tabupgrade.font;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Cursor advances of Minecraft's default 8px UI font. */
public final class MinecraftFontMetrics implements FontMetrics {
    private static final String WIDTH_1 = "!,:;i|.'";
    private static final String WIDTH_2 = "`l";
    private static final String WIDTH_3 = " I[]t(){}";
    private static final String WIDTH_4 = "fk<>\"*";
    private static final Map<Character, Integer> USERNAME_OVERRIDES = Map.of(
            'I', 3,
            'f', 4,
            'i', 1,
            'k', 4,
            'l', 2,
            't', 3
    );

    private final Map<String, Integer> cache = new ConcurrentHashMap<>();

    @Override
    public int getWidth(String text) {
        return cache.computeIfAbsent(text, this::calculate);
    }

    private int calculate(String text) {
        int advance = 0;
        for (int offset = 0; offset < text.length();) {
            int codePoint = text.codePointAt(offset);
            advance += inkWidth(codePoint) + 1;
            offset += Character.charCount(codePoint);
        }
        return advance;
    }

    private int inkWidth(int codePoint) {
        if (codePoint <= Character.MAX_VALUE) {
            char character = (char) codePoint;
            Integer usernameWidth = USERNAME_OVERRIDES.get(character);
            if (usernameWidth != null) return usernameWidth;
            if (WIDTH_1.indexOf(character) >= 0) return 1;
            if (WIDTH_2.indexOf(character) >= 0) return 2;
            if (WIDTH_3.indexOf(character) >= 0) return 3;
            if (WIDTH_4.indexOf(character) >= 0) return 4;
            if (character == '@' || character == '~') return 6;
        }
        return 5;
    }

    public void clear() {
        cache.clear();
    }
}

package dev.tabupgrade.tab;

import java.util.List;

public record RenderLayout(
        int prefixAdvance,
        int prefixGap,
        int backgroundWidth,
        int textWidth,
        int paddingLeft,
        int paddingRight,
        int suffixGap,
        int suffixAdvance,
        List<Integer> backgroundSegments
) {
    public RenderLayout { 
        backgroundSegments = List.copyOf(backgroundSegments);
        cursorMath(); // Enforce the same invariants used by rendering tests/debug output.
    }

    public CursorMath cursorMath() {
        return new CursorMath(prefixAdvance, prefixGap, backgroundWidth, textWidth,
                paddingLeft, paddingRight, suffixGap, suffixAdvance);
    }

    public int finalCorrection() { return cursorMath().finalCorrection(); }

    public int totalAdvance() { return cursorMath().totalAdvance(); }
}

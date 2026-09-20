package dev.qchat.tab;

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
        // Record fields are assigned only after the compact constructor returns.
        new CursorMath(prefixAdvance, prefixGap, backgroundWidth, textWidth,
                paddingLeft, paddingRight, suffixGap, suffixAdvance);
    }

    public CursorMath cursorMath() {
        return new CursorMath(prefixAdvance, prefixGap, backgroundWidth, textWidth,
                paddingLeft, paddingRight, suffixGap, suffixAdvance);
    }

    public int finalCorrection() { return cursorMath().finalCorrection(); }

    public int totalAdvance() { return cursorMath().totalAdvance(); }
}

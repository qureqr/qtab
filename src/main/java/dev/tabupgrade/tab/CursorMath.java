package dev.tabupgrade.tab;

/** Pure pixel layout math shared by rendering and tests. */
public record CursorMath(
        int prefixAdvance,
        int prefixGap,
        int backgroundWidth,
        int textWidth,
        int paddingLeft,
        int paddingRight,
        int suffixGap,
        int suffixAdvance
) {
    public CursorMath {
        if (prefixAdvance < 0 || prefixGap < 0 || backgroundWidth < 0 || textWidth < 0
                || paddingLeft < 0 || paddingRight < 0 || suffixGap < 0 || suffixAdvance < 0) {
            throw new IllegalArgumentException("Render dimensions cannot be negative");
        }
        if (backgroundWidth < textWidth + paddingLeft + paddingRight) {
            throw new IllegalArgumentException("Background is smaller than nickname plus padding");
        }
    }

    public int negativeShift() { return -backgroundWidth; }
    public int finalCorrection() { return backgroundWidth - paddingLeft - textWidth; }

    public int cursorAfterPrefix() { return prefixAdvance; }

    public int cursorAtBackgroundStart() {
        return prefixAdvance + (prefixAdvance == 0 ? 0 : prefixGap);
    }

    public int cursorAfterBackgroundDraw() { return cursorAtBackgroundStart() + backgroundWidth; }

    public int cursorAfterBackgroundRewind() { return cursorAfterBackgroundDraw() + negativeShift(); }

    public int cursorAtTextStart() { return cursorAfterBackgroundRewind() + paddingLeft; }

    public int cursorAfterText() { return cursorAtTextStart() + textWidth; }

    public int cursorAfterBadgeRestoration() { return cursorAfterText() + finalCorrection(); }

    public int cursorAtSuffixStart() {
        return cursorAfterBadgeRestoration() + (suffixAdvance == 0 ? 0 : suffixGap);
    }

    public int finalCursor() { return cursorAtSuffixStart() + suffixAdvance; }

    public int cursorAtBadgeEnd() {
        return backgroundWidth + negativeShift() + paddingLeft + textWidth + finalCorrection();
    }
    public int totalAdvance() {
        return finalCursor();
    }
}

package dev.tabupgrade.tab;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CursorMathTest {
    @Test void cursorEndsAfterBadgeAndModelsRemainIndependent() {
        CursorMath layout = new CursorMath(30, 3, 58, 48, 5, 5, 2, 11);
        assertEquals(-58, layout.negativeShift());
        assertEquals(5, layout.finalCorrection());
        assertEquals(30, layout.cursorAfterPrefix());
        assertEquals(33, layout.cursorAtBackgroundStart());
        assertEquals(91, layout.cursorAfterBackgroundDraw());
        assertEquals(33, layout.cursorAfterBackgroundRewind());
        assertEquals(38, layout.cursorAtTextStart());
        assertEquals(86, layout.cursorAfterText());
        assertEquals(91, layout.cursorAfterBadgeRestoration());
        assertEquals(93, layout.cursorAtSuffixStart());
        assertEquals(104, layout.finalCursor());
        assertEquals(58, layout.cursorAtBadgeEnd());
        assertEquals(layout.finalCursor(), layout.totalAdvance());
    }

    @Test void gapsAreIgnoredWhenTheirModelIsDisabled() {
        CursorMath noModels = new CursorMath(0, 99, 48, 48, 0, 0, 99, 0);

        assertEquals(0, noModels.cursorAtBackgroundStart());
        assertEquals(48, noModels.cursorAtSuffixStart());
        assertEquals(48, noModels.finalCursor());
    }
}

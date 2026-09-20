package dev.qchat.tab;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RenderLayoutValidationTest {
    @Test void validatesConstructorArgumentsBeforeRecordFieldsAreAssigned() {
        assertThrows(IllegalArgumentException.class, () -> new RenderLayout(0, 0, 1, 10, 2, 2, 0, 0, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new RenderLayout(-1, 0, 10, 10, 0, 0, 0, 0, List.of()));
        assertEquals(14, new RenderLayout(0, 0, 14, 10, 2, 2, 0, 0, List.of()).totalAdvance());
    }
}

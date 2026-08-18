package dev.tabupgrade.font;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MinecraftFontMetricsTest {
    private final MinecraftFontMetrics metrics = new MinecraftFontMetrics();

    @Test void exactUsernameAdvances() {
        assertEquals(41, metrics.getWidth("Kaufmoo"));
        assertEquals(48, metrics.getWidth("The_Trap"));
        assertEquals(72, metrics.getWidth("Tovarish_Teto"));
        assertEquals(16, metrics.getWidth("iiiiiiii"));
        assertEquals(48, metrics.getWidth("WWWWWWWW"));
        assertEquals(57, metrics.getWidth("Player_123"));
    }

    @Test void narrowAndWideNamesDifferRadically() {
        assertTrue(metrics.getWidth("WWWWWWWW") > metrics.getWidth("iiiiiiii") * 2);
    }
}

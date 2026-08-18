package dev.tabupgrade.config;

import dev.tabupgrade.cosmetic.CosmeticType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RussianDefaultsTest {
    @Test
    void translatesOnlyUntouchedLegacyDefaults() {
        assertEquals("Чистый белый",
                RussianDefaults.cosmeticName(CosmeticType.BACKGROUND, "white", "Pure White"));
        assertEquals("Чёрный",
                RussianDefaults.cosmeticName(CosmeticType.BACKGROUND, "black", "Obsidian Black"));
        assertEquals("Золотой",
                RussianDefaults.cosmeticName(CosmeticType.BACKGROUND, "gold", "Royal Gold"));
        assertEquals("[Корона]",
                RussianDefaults.fallbackText(CosmeticType.PREFIX, "crown", "[Crown]"));
        assertEquals("Премиум", RussianDefaults.privilegeName("premium", "Premium"));
        assertEquals("<yellow>Для правильного отображения TAB требуется ресурспак.</yellow>",
                RussianDefaults.resourcePackPrompt("This server uses custom TAB graphics."));

        assertEquals("Мой белый",
                RussianDefaults.cosmeticName(CosmeticType.BACKGROUND, "white", "Мой белый"));
        assertEquals("[My Crown]",
                RussianDefaults.fallbackText(CosmeticType.PREFIX, "crown", "[My Crown]"));
        assertEquals("<red>Мой текст</red>",
                RussianDefaults.resourcePackPrompt("<red>Мой текст</red>"));
    }
}

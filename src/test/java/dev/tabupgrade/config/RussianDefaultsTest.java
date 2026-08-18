package dev.tabupgrade.config;

import dev.tabupgrade.cosmetic.CosmeticType;
import org.junit.jupiter.api.Test;

import java.util.Set;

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

    @Test
    void configurationLoadMigratesOnlyKnownLegacyBackgroundColors() {
        for (String id : Set.of("white", "yellow", "lime", "toxic", "silver", "gold")) {
            assertEquals("#FFFFFF", RussianDefaults.backgroundTextColor(id, "#202020"), id);
            assertEquals("#123456", RussianDefaults.backgroundTextColor(id, "#123456"), id);
            assertEquals("#ffffff", RussianDefaults.backgroundTextColor(id, "#ffffff"), id);
        }

        assertEquals("#202020", RussianDefaults.backgroundTextColor("cyan", "#202020"));
        assertEquals("#202020", RussianDefaults.backgroundTextColor("ice", "#202020"));
        assertEquals("#FFFFFF", RussianDefaults.backgroundTextColor("white", "#FFFFFF"));
    }
}

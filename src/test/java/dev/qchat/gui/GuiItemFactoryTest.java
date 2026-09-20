package dev.qchat.gui;

import dev.qchat.cosmetic.CosmeticAnimationEffect;
import dev.qchat.cosmetic.CosmeticType;
import dev.qchat.cosmetic.GlyphAsset;
import dev.qchat.cosmetic.ModelGlyph;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuiItemFactoryTest {
    @Test
    void prefixHintUsesConfiguredDonationName() {
        assertEquals("Открывается с доната \"LTN\"", GuiItemFactory.unlockHint(model(
                CosmeticType.PREFIX, "ltn", "LTN"
        )));
        assertEquals("Открывается с доната \"CHAD\"", GuiItemFactory.unlockHint(model(
                CosmeticType.PREFIX, "chad", "CHAD"
        )));
    }

    @Test
    void backgroundsAndSuffixesUseWebsiteHint() {
        assertEquals("Покупается на сайте отдельно", GuiItemFactory.unlockHint(model(
                CosmeticType.BACKGROUND, "white", "Белый"
        )));
        assertEquals("Покупается на сайте отдельно", GuiItemFactory.unlockHint(model(
                CosmeticType.SUFFIX, "heart", "Сердце"
        )));
    }

    private static ModelGlyph model(CosmeticType type, String id, String displayName) {
        return new ModelGlyph(
                id,
                type,
                displayName,
                "qchat." + type.name().toLowerCase() + "." + id,
                GlyphAsset.none(),
                0,
                0,
                "PAPER",
                "",
                CosmeticAnimationEffect.STATIC
        );
    }
}

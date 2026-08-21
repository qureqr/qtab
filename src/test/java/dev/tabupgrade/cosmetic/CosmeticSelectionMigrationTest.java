package dev.tabupgrade.cosmetic;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CosmeticSelectionMigrationTest {
    private final CosmeticRegistry registry = new CosmeticRegistry(List.of(), List.of(
            model("admin", CosmeticType.PREFIX, 0xE300),
            model("pentagram", CosmeticType.SUFFIX, 0xE301),
            model("crown", CosmeticType.SUFFIX, 0xE302),
            model("heart", CosmeticType.SUFFIX, 0xE400)
    ));

    @Test
    void movesFormerPrefixIntoEmptySuffix() {
        PlayerCosmeticSelection migrated = CosmeticSelectionMigration.migrate(
                new PlayerCosmeticSelection("purple", "pentagram", "none", false), registry
        );

        assertEquals(new PlayerCosmeticSelection("purple", "none", "pentagram", false), migrated);
    }

    @Test
    void preservesExistingSuffixInsteadOfOverwritingIt() {
        PlayerCosmeticSelection migrated = CosmeticSelectionMigration.migrate(
                new PlayerCosmeticSelection("green", "crown", "heart"), registry
        );

        assertEquals(new PlayerCosmeticSelection("green", "none", "heart"), migrated);
    }

    @Test
    void keepsAdminPrefixUntouched() {
        PlayerCosmeticSelection selected = new PlayerCosmeticSelection("admin_red", "admin", "heart");

        assertEquals(selected, CosmeticSelectionMigration.migrate(selected, registry));
    }

    private static ModelGlyph model(String id, CosmeticType type, int codePoint) {
        return new ModelGlyph(
                id, type, id, "qchat." + type.name().toLowerCase() + '.' + id,
                new GlyphAsset("qchat:models", new String(Character.toChars(codePoint)),
                        "qchat:font/test/" + id + ".png", 10, 11, 8, 10),
                0, 0, "PAPER", '[' + id + ']'
        );
    }
}

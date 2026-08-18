package dev.tabupgrade.cosmetic;

import java.util.Locale;

/** UUID-associated player choice; authorization is deliberately checked elsewhere. */
public record PlayerCosmeticSelection(String backgroundId, String prefixId, String suffixId) {
    public PlayerCosmeticSelection {
        backgroundId = normalize(backgroundId);
        prefixId = normalize(prefixId);
        suffixId = normalize(suffixId);
    }

    public static PlayerCosmeticSelection none() {
        return new PlayerCosmeticSelection(Cosmetic.NONE_ID, Cosmetic.NONE_ID, Cosmetic.NONE_ID);
    }

    public String selected(CosmeticType type) {
        return switch (type) {
            case BACKGROUND -> backgroundId;
            case PREFIX -> prefixId;
            case SUFFIX -> suffixId;
        };
    }

    public PlayerCosmeticSelection with(CosmeticType type, String cosmeticId) {
        return switch (type) {
            case BACKGROUND -> new PlayerCosmeticSelection(cosmeticId, prefixId, suffixId);
            case PREFIX -> new PlayerCosmeticSelection(backgroundId, cosmeticId, suffixId);
            case SUFFIX -> new PlayerCosmeticSelection(backgroundId, prefixId, cosmeticId);
        };
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return Cosmetic.NONE_ID;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }
}

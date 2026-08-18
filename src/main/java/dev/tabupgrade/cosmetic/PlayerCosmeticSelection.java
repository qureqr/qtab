package dev.tabupgrade.cosmetic;

import java.util.Locale;

/** UUID-associated player choice; authorization is deliberately checked elsewhere. */
public record PlayerCosmeticSelection(
        String backgroundId,
        String prefixId,
        String suffixId,
        boolean animationsEnabled
) {
    public PlayerCosmeticSelection(String backgroundId, String prefixId, String suffixId) {
        this(backgroundId, prefixId, suffixId, true);
    }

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
            case BACKGROUND -> new PlayerCosmeticSelection(cosmeticId, prefixId, suffixId, animationsEnabled);
            case PREFIX -> new PlayerCosmeticSelection(backgroundId, cosmeticId, suffixId, animationsEnabled);
            case SUFFIX -> new PlayerCosmeticSelection(backgroundId, prefixId, cosmeticId, animationsEnabled);
        };
    }

    public PlayerCosmeticSelection withAnimationsEnabled(boolean enabled) {
        return new PlayerCosmeticSelection(backgroundId, prefixId, suffixId, enabled);
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return Cosmetic.NONE_ID;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }
}

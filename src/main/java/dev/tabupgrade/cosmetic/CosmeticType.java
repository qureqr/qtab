package dev.tabupgrade.cosmetic;

import java.util.Locale;

/** The three independently selectable parts of a TAB entry. */
public enum CosmeticType {
    BACKGROUND("backgrounds"),
    PREFIX("prefixes"),
    SUFFIX("suffixes");

    private final String configKey;

    CosmeticType(String configKey) {
        this.configKey = configKey;
    }

    public String configKey() {
        return configKey;
    }

    public static CosmeticType fromConfigKey(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Cosmetic type cannot be null");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        for (CosmeticType type : values()) {
            if (type.configKey.equals(normalized) || type.name().toLowerCase(Locale.ROOT).equals(normalized)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown cosmetic type: " + value);
    }
}

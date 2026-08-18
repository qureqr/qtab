package dev.tabupgrade.config;

public record RenderingConfig(
        int prefixGap,
        int suffixGap,
        int paddingLeft,
        int paddingRight
) {
    public RenderingConfig {
        if (prefixGap < 0 || suffixGap < 0 || paddingLeft < 0 || paddingRight < 0) {
            throw new IllegalArgumentException("Отступы отрисовки не могут быть отрицательными");
        }
    }
}

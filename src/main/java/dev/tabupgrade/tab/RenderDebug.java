package dev.tabupgrade.tab;

import dev.tabupgrade.animation.GlitchAnimationSnapshot;
import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.ModelGlyph;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;

public record RenderDebug(
        String player,
        String privilege,
        String resourcePackState,
        String playerListOutput,
        String chatOutput,
        ResolvedTabStyle style,
        RenderLayout layout,
        boolean animationsEnabled,
        GlitchAnimationSnapshot animation,
        long animationTick
) {
    public String describe() {
        ModelGlyph prefix = style.prefix();
        ModelGlyph suffix = style.suffix();
        return "Игрок: " + player + '\n'
                + "Определённая привилегия: " + privilege + "\n\n"
                + "Ресурспак:\n  " + resourcePackState + "\n\n"
                + "Способ вывода имени:\n  " + playerListOutput + "\n\n"
                + "Вывод имени в чате:\n  " + chatOutput + "\n\n"
                + model("Префикс", prefix)
                + "\nНик:\n  текст: " + player + "\n  ширина: " + layout.textWidth() + "px\n\n"
                + "Фон:\n  ID: " + style.background().id()
                + "\n  левый/правый отступ: " + layout.paddingLeft() + " + " + layout.paddingRight()
                + "\n  необходимая ширина содержимого: "
                + (layout.textWidth() + layout.paddingLeft() + layout.paddingRight()) + "px"
                + "\n  фактическая ширина: " + layout.backgroundWidth() + "px"
                + "\n  сегменты: " + layout.backgroundSegments()
                + "\n  отрицательный сдвиг: "
                + (style.background().id().equals("none") ? 0 : -layout.backgroundWidth()) + "px\n\n"
                + model("Суффикс", suffix)
                + "\nИтоговая расчётная ширина: " + layout.totalAdvance() + "px"
                + animationDescription();
    }

    private String animationDescription() {
        return "\n\nАнимации (клиентский GPU / всегда активны):"
                + effect("фон", style.background())
                + effect("префикс", style.prefix())
                + effect("суффикс", style.suffix())
                + "\n  серверное переключение кадров: отключено"
                + "\n  сохранённая legacy-настройка: " + (animationsEnabled ? "on" : "off");
    }

    private static String effect(String label, Cosmetic cosmetic) {
        var effect = cosmetic.animationEffect();
        return "\n  " + label + ": " + effect.name()
                + " / shader-id=" + effect.shaderId()
                + " / mode=" + effect.mode();
    }

    private static String model(String label, ModelGlyph model) {
        if (model.id().equals("none")) return label + ": нет\n";
        return label + ":\n  ID: " + model.id()
                + "\n  текстура: " + model.texturePath()
                + "\n  символ: U+" + String.format("%04X", model.asset().codePoint())
                + "\n  ширина текстуры: " + model.textureWidth() + "px"
                + "\n  ширина смещения: " + model.advanceWidth() + "px"
                + "\n  подъём/высота: " + model.ascent() + "/" + model.height() + "\n";
    }
}

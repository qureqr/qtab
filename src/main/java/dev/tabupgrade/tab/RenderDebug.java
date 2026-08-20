package dev.tabupgrade.tab;

import dev.tabupgrade.animation.GlitchAnimationSnapshot;
import dev.tabupgrade.animation.GlitchElement;
import dev.tabupgrade.cosmetic.ModelGlyph;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;

import java.util.StringJoiner;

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
        StringJoiner states = new StringJoiner("\n");
        for (GlitchElement element : GlitchElement.values()) {
            GlitchAnimationSnapshot.ElementState state = animation.elements().get(element);
            if (state == null) continue;
            long remaining = Math.max(0L, state.nextTransitionTick() - animationTick);
            states.add("  " + element.name().toLowerCase() + ": " + state.cosmeticId()
                    + " / " + state.frame().id() + " / следующий переход через " + remaining + " тиков");
        }
        String renderedStates = states.length() == 0 ? "  активных glitch-элементов нет" : states.toString();
        return "\n\nGlitch-анимации:\n  настройка игрока: "
                + (animationsEnabled ? "включены" : "выключены") + '\n' + renderedStates;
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

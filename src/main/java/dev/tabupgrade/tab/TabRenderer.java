package dev.tabupgrade.tab;

import dev.tabupgrade.badge.BackgroundBuilder;
import dev.tabupgrade.badge.BackgroundResult;
import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.ModelGlyph;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import dev.tabupgrade.font.FontMetrics;
import dev.tabupgrade.font.SpaceGlyphs;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import java.util.List;
import java.util.Objects;

public final class TabRenderer {
    private final FontMetrics metrics;
    private final BackgroundBuilder backgrounds;
    private final SpaceGlyphs spaces;

    public TabRenderer(FontMetrics metrics, BackgroundBuilder backgrounds, SpaceGlyphs spaces) {
        this.metrics = Objects.requireNonNull(metrics);
        this.backgrounds = Objects.requireNonNull(backgrounds);
        this.spaces = Objects.requireNonNull(spaces);
    }

    public Component render(String playerName, ResolvedTabStyle style) {
        RenderedBackground rendered = background(playerName, style.background());
        Component result = Component.empty();
        ModelGlyph prefix = style.prefix();
        if (!prefix.id().equals("none")) {
            result = result.append(model(prefix)).append(spaces.positiveSpace(prefix.gapAfter()));
        }

        if (style.background().id().equals("none")) {
            result = result.append(Component.text(playerName));
        } else {
            BackgroundCosmetic background = style.background();
            // Each bitmap piece was corrected to its logical width by BackgroundBuilder.
            // B -> 0 -> paddingLeft -> paddingLeft + text -> B.
            result = result.append(rendered.result().component())
                    .append(spaces.negativeSpace(rendered.result().width()))
                    .append(spaces.positiveSpace(background.paddingLeft()))
                    .append(Component.text(playerName).color(requireColor(background.textColor())))
                    .append(spaces.positiveSpace(
                            rendered.result().width() - background.paddingLeft() - rendered.textWidth()));
        }

        ModelGlyph suffix = style.suffix();
        if (!suffix.id().equals("none")) {
            result = result.append(spaces.positiveSpace(suffix.gapBefore()))
                    .append(model(suffix));
        }
        return result;
    }

    public Component fallback(String playerName, ResolvedTabStyle style) {
        Component result = Component.empty();
        if (!style.prefix().fallbackText().isBlank()) {
            result = result.append(Component.text(style.prefix().fallbackText())).append(Component.space());
        }
        result = result.append(Component.text(playerName));
        if (!style.suffix().fallbackText().isBlank()) {
            result = result.append(Component.space()).append(Component.text(style.suffix().fallbackText()));
        }
        return result;
    }

    public RenderLayout layout(String playerName, ResolvedTabStyle style) {
        RenderedBackground background = background(playerName, style.background());
        ModelGlyph prefix = style.prefix();
        ModelGlyph suffix = style.suffix();
        int prefixAdvance = prefix.id().equals("none") ? 0 : prefix.advanceWidth();
        int prefixGap = prefix.id().equals("none") ? 0 : prefix.gapAfter();
        int suffixAdvance = suffix.id().equals("none")
                ? 0
                : suffix.advanceWidth();
        int suffixGap = suffix.id().equals("none") ? 0 : suffix.gapBefore();
        BackgroundCosmetic cosmetic = style.background();
        int backgroundWidth = cosmetic.id().equals("none") ? background.textWidth() : background.result().width();
        return new RenderLayout(prefixAdvance, prefixGap, backgroundWidth, background.textWidth(),
                cosmetic.paddingLeft(), cosmetic.paddingRight(), suffixGap, suffixAdvance,
                cosmetic.id().equals("none") ? List.of() : background.result().segments());
    }

    private RenderedBackground background(String playerName, BackgroundCosmetic style) {
        int textWidth = metrics.getWidth(playerName);
        if (style.id().equals("none")) return new RenderedBackground(textWidth, new BackgroundResult(Component.empty(), 0));
        int required = textWidth + style.paddingLeft() + style.paddingRight();
        return new RenderedBackground(textWidth, backgrounds.build(style, required));
    }

    private static Component model(ModelGlyph model) {
        return Component.text(model.glyph()).font(Key.key(model.font()));
    }

    private static TextColor requireColor(String value) {
        TextColor color = TextColor.fromHexString(value);
        if (color == null) throw new IllegalArgumentException("Invalid text color: " + value);
        return color;
    }

    private record RenderedBackground(int textWidth, BackgroundResult result) { }
}

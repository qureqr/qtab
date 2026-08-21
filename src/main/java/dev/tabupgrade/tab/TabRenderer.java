package dev.tabupgrade.tab;

import dev.tabupgrade.animation.GlitchAnimationFrames;
import dev.tabupgrade.animation.GlitchElement;
import dev.tabupgrade.animation.GlitchFrame;
import dev.tabupgrade.animation.GlitchFrameRegistry;
import dev.tabupgrade.badge.BackgroundBuilder;
import dev.tabupgrade.badge.BackgroundResult;
import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.CosmeticAnimationEffect;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.cosmetic.ModelGlyph;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import dev.tabupgrade.font.AquaFloatText;
import dev.tabupgrade.font.FontMetrics;
import dev.tabupgrade.font.SpaceGlyphs;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.List;
import java.util.Objects;

public final class TabRenderer {
    private static final PlainTextComponentSerializer PLAIN_TEXT = PlainTextComponentSerializer.plainText();
    private static final Key DEFAULT_FONT = Key.key("minecraft:default");
    private final FontMetrics metrics;
    private final BackgroundBuilder backgrounds;
    private final SpaceGlyphs spaces;
    private final GlitchFrameRegistry animations;

    public TabRenderer(FontMetrics metrics, BackgroundBuilder backgrounds, SpaceGlyphs spaces) {
        this(metrics, backgrounds, spaces, GlitchFrameRegistry.silent());
    }

    public TabRenderer(FontMetrics metrics, BackgroundBuilder backgrounds, SpaceGlyphs spaces,
                       GlitchFrameRegistry animations) {
        this.metrics = Objects.requireNonNull(metrics);
        this.backgrounds = Objects.requireNonNull(backgrounds);
        this.spaces = Objects.requireNonNull(spaces);
        this.animations = Objects.requireNonNull(animations);
    }

    public Component render(String playerName, ResolvedTabStyle style) {
        return render(Component.text(playerName), playerName, style, GlitchAnimationFrames.staticFrames());
    }

    public Component render(String playerName, ResolvedTabStyle style, GlitchAnimationFrames frames) {
        return render(Component.text(playerName), playerName, style, frames);
    }

    /** Builds a static chat nameplate around the current Paper/Essentials display name. */
    public Component renderDisplayName(Component displayName, ResolvedTabStyle style) {
        return renderDisplayName(displayName, style, GlitchAnimationFrames.staticFrames());
    }

    public Component renderDisplayName(
            Component displayName,
            ResolvedTabStyle style,
            GlitchAnimationFrames frames
    ) {
        Objects.requireNonNull(displayName, "displayName");
        return render(displayName, PLAIN_TEXT.serialize(displayName), style, frames);
    }

    private Component render(
            Component displayName,
            String measuredName,
            ResolvedTabStyle style,
            GlitchAnimationFrames frames
    ) {
        Objects.requireNonNull(frames, "frames");
        GlitchFrame backgroundFrame = frames.frame(GlitchElement.BACKGROUND).orElse(null);
        RenderedBackground rendered = background(measuredName, style.background(), backgroundFrame);
        Component result = Component.empty();
        ModelGlyph prefix = style.prefix();
        if (!prefix.id().equals("none")) {
            result = result.append(model(prefix, frames.frame(GlitchElement.PREFIX).orElse(null)))
                    .append(spaces.positiveSpace(prefix.gapAfter()));
        }

        if (style.background().id().equals("none")) {
            result = result.append(displayName);
        } else {
            BackgroundCosmetic background = style.background();
            // Each bitmap piece was corrected to its logical width by BackgroundBuilder.
            // B -> 0 -> paddingLeft -> paddingLeft + text -> B.
            result = result.append(rendered.result().component())
                    .append(spaces.negativeSpace(rendered.result().width()))
                    .append(spaces.positiveSpace(background.paddingLeft()))
                    // A background requires deterministic default-font geometry. Essentials
                    // nickname colours/decorations cannot be allowed to alter its measured width.
                    .append(backgroundText(measuredName, background))
                    .append(spaces.positiveSpace(
                            rendered.result().width() - background.paddingLeft() - rendered.textWidth()));
        }

        ModelGlyph suffix = style.suffix();
        if (!suffix.id().equals("none")) {
            result = result.append(spaces.positiveSpace(suffix.gapBefore()))
                    .append(model(suffix, frames.frame(GlitchElement.SUFFIX).orElse(null)));
        }
        return result;
    }

    public Component fallback(String playerName, ResolvedTabStyle style) {
        return fallbackDisplayName(Component.text(playerName), style);
    }

    /** Text-only chat fallback that preserves an Essentials nickname component. */
    public Component fallbackDisplayName(Component displayName, ResolvedTabStyle style) {
        Objects.requireNonNull(displayName, "displayName");
        Component result = Component.empty();
        if (!style.prefix().fallbackText().isBlank()) {
            result = result.append(Component.text(style.prefix().fallbackText())).append(Component.space());
        }
        result = result.append(displayName);
        if (!style.suffix().fallbackText().isBlank()) {
            result = result.append(Component.space()).append(Component.text(style.suffix().fallbackText()));
        }
        return result;
    }

    public RenderLayout layout(String playerName, ResolvedTabStyle style) {
        RenderedBackground background = background(playerName, style.background(), null);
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

    private RenderedBackground background(String playerName, BackgroundCosmetic style, GlitchFrame frame) {
        int textWidth = metrics.getWidth(playerName);
        if (style.id().equals("none")) return new RenderedBackground(textWidth, new BackgroundResult(Component.empty(), 0));
        int required = textWidth + style.paddingLeft() + style.paddingRight();
        BackgroundResult result = frame == null
                ? backgrounds.build(style, required)
                : backgrounds.build(style, required, frame, animations);
        return new RenderedBackground(textWidth, result);
    }

    private Component model(ModelGlyph model, GlitchFrame frame) {
        GlyphAsset asset = frame == null ? model.asset() : animations.modelAsset(model, frame);
        return neutralGeometry(Component.text(asset.glyph()).font(Key.key(asset.font())));
    }

    private static TextColor requireColor(String value) {
        TextColor color = TextColor.fromHexString(value);
        if (color == null) throw new IllegalArgumentException("Invalid text color: " + value);
        return color;
    }

    private static Component backgroundText(String text, BackgroundCosmetic background) {
        if (background.animationEffect() == CosmeticAnimationEffect.AQUA_FLOAT) {
            return AquaFloatText.render(text);
        }
        TextColor color = requireColor(background.textColor());
        return Component.text(text)
                .font(DEFAULT_FONT)
                .color(color)
                .decoration(TextDecoration.BOLD, false)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.UNDERLINED, false)
                .decoration(TextDecoration.STRIKETHROUGH, false)
                .decoration(TextDecoration.OBFUSCATED, false);
    }

    private static Component neutralGeometry(Component component) {
        return component.color(NamedTextColor.WHITE)
                .decoration(TextDecoration.BOLD, false)
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.UNDERLINED, false)
                .decoration(TextDecoration.STRIKETHROUGH, false)
                .decoration(TextDecoration.OBFUSCATED, false);
    }

    private record RenderedBackground(int textWidth, BackgroundResult result) { }
}

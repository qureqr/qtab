package dev.tabupgrade.animation;

import dev.tabupgrade.cosmetic.BackgroundCosmetic;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.GlyphAsset;
import dev.tabupgrade.cosmetic.ModelGlyph;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Maps server-side frames to resource-pack glyphs and guards cursor geometry.
 * Invalid definitions fall back to the original static asset and warn only once.
 */
public final class GlitchFrameRegistry {
    public static final String ANIMATION_FONT = "qchat:animations";
    private static final String MODEL_FONT = "qchat:models";
    private static final String BACKGROUND_FONT = "qchat:backgrounds";
    private static final int MODEL_ADVANCE = 16;
    private static final int MODEL_TEXTURE_WIDTH = 15;
    private static final int SUFFIX_BASE = 0xE520;
    private static final int BACKGROUND_BASE = 0xE600;
    private static final int BURST_FRAME_COUNT = 5;
    private static final List<String> SUFFIX_IDS = List.of(
            "glitch", "glitch_red", "glitch_blue", "glitch_purple"
    );
    private static final List<String> BACKGROUND_IDS = List.of(
            "glitch_red", "glitch_blue", "glitch_purple"
    );
    private static final List<String> BACKGROUND_PIECES = List.of(
            "left", "1", "2", "4", "8", "16", "32", "64", "right"
    );

    private final Consumer<String> warning;
    private final Set<String> warned = ConcurrentHashMap.newKeySet();

    public GlitchFrameRegistry(Logger logger) {
        this(logger == null ? ignored -> { } : logger::warning);
    }

    GlitchFrameRegistry(Consumer<String> warning) {
        this.warning = warning == null ? ignored -> { } : warning;
    }

    public static GlitchFrameRegistry silent() {
        return new GlitchFrameRegistry((Consumer<String>) null);
    }

    public GlyphAsset modelAsset(ModelGlyph model, GlitchFrame frame) {
        int codePoint = modelCodePoint(model, frame);
        if (codePoint < 0) return model.asset();
        if (!validModel(model)) {
            warn("model:" + model.type() + ':' + model.id(),
                    "QChat: animated " + model.type().name().toLowerCase() + " '" + model.id()
                            + "' has incompatible width/font metadata; using its static idle glyph.");
            return model.asset();
        }
        return new GlyphAsset(
                ANIMATION_FONT, glyph(codePoint), model.asset().texturePath(),
                model.textureWidth(), model.advanceWidth(), model.ascent(), model.height()
        );
    }

    public GlyphAsset backgroundAsset(
            BackgroundCosmetic background, String piece, GlyphAsset idleAsset, GlitchFrame frame
    ) {
        int codePoint = backgroundCodePoint(background.id(), piece, frame);
        if (codePoint < 0) return idleAsset;
        int logicalWidth = logicalWidth(background, piece);
        if (!validBackgroundAsset(background.id(), piece, idleAsset, logicalWidth)) {
            warn("background:" + background.id() + ':' + piece,
                    "QChat: animated background '" + background.id() + "' piece '" + piece
                            + "' has incompatible advance width/font metadata; using its static idle glyph.");
            return idleAsset;
        }
        return new GlyphAsset(
                ANIMATION_FONT, glyph(codePoint), idleAsset.texturePath(),
                idleAsset.textureWidth(), idleAsset.advanceWidth(), idleAsset.ascent(), idleAsset.height()
        );
    }

    public boolean supports(ModelGlyph model) {
        return modelCodePoint(model, GlitchFrame.IDLE) >= 0;
    }

    public boolean supports(BackgroundCosmetic background) {
        return BACKGROUND_IDS.contains(background.id());
    }

    private static int modelCodePoint(ModelGlyph model, GlitchFrame frame) {
        if (model.type() != CosmeticType.SUFFIX || frame.type() != AnimationType.BURST) return -1;
        int id = SUFFIX_IDS.indexOf(model.id());
        return id < 0 ? -1 : SUFFIX_BASE + id * BURST_FRAME_COUNT + frame.ordinal();
    }

    private static int backgroundCodePoint(String id, String piece, GlitchFrame frame) {
        int pieceIndex = BACKGROUND_PIECES.indexOf(piece);
        if (pieceIndex < 0) return -1;
        if (frame.type() == AnimationType.BURST) {
            int style = BACKGROUND_IDS.indexOf(id);
            return style < 0 ? -1 : BACKGROUND_BASE
                    + ((style * BURST_FRAME_COUNT + frame.ordinal())
                    * BACKGROUND_PIECES.size() + pieceIndex);
        }
        return -1;
    }

    private static int logicalWidth(BackgroundCosmetic background, String piece) {
        return switch (piece) {
            case "left" -> background.leftWidth();
            case "right" -> background.rightWidth();
            default -> Integer.parseInt(piece);
        };
    }

    private static boolean validModel(ModelGlyph model) {
        return model.font().equals(MODEL_FONT)
                && model.texturePath().equals("qchat:font/suffixes/" + model.id() + ".png")
                && model.textureWidth() == MODEL_TEXTURE_WIDTH
                && model.advanceWidth() == MODEL_ADVANCE;
    }

    private static boolean validBackgroundAsset(
            String backgroundId,
            String piece,
            GlyphAsset asset,
            int logicalWidth
    ) {
        return asset.font().equals(BACKGROUND_FONT)
                && asset.texturePath().equals(
                        "qchat:font/backgrounds/" + backgroundId + '/' + piece + ".png")
                && asset.textureWidth() == logicalWidth
                && asset.advanceWidth() == logicalWidth + 1;
    }

    private static String glyph(int codePoint) {
        return new String(Character.toChars(codePoint));
    }

    private void warn(String key, String message) {
        if (warned.add(key)) warning.accept(message);
    }
}

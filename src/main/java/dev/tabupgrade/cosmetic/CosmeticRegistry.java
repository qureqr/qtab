package dev.tabupgrade.cosmetic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Immutable and fully validated collection of all configured cosmetics. */
public final class CosmeticRegistry {
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9_.-]*");
    private static final Pattern FONT = Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");
    private static final Pattern PERMISSION = Pattern.compile("[a-z0-9][a-z0-9_.-]*");
    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Pattern MATERIAL = Pattern.compile("[A-Z0-9_]+|[a-z0-9_.-]+:[a-z0-9/._-]+");
    private static final Pattern TEXTURE = Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9/._-]+(?:\\.png)?");

    private final Map<String, BackgroundCosmetic> backgrounds;
    private final Map<String, ModelGlyph> prefixes;
    private final Map<String, ModelGlyph> suffixes;

    public CosmeticRegistry(Collection<BackgroundCosmetic> backgrounds, Collection<ModelGlyph> models) {
        List<String> problems = new ArrayList<>();
        LinkedHashMap<String, BackgroundCosmetic> backgroundMap = new LinkedHashMap<>();
        LinkedHashMap<String, ModelGlyph> prefixMap = new LinkedHashMap<>();
        LinkedHashMap<String, ModelGlyph> suffixMap = new LinkedHashMap<>();

        if (backgrounds != null) {
            for (BackgroundCosmetic cosmetic : backgrounds) {
                if (cosmetic == null) {
                    problems.add("Определение фона равно null");
                    continue;
                }
                if (Cosmetic.NONE_ID.equals(cosmetic.id())) {
                    problems.add("ID фона 'none' зарезервирован");
                    continue;
                }
                if (backgroundMap.putIfAbsent(cosmetic.id(), cosmetic) != null) {
                    problems.add("Повторяющийся ID фона '" + cosmetic.id() + "'");
                }
            }
        }

        if (models != null) {
            for (ModelGlyph cosmetic : models) {
                if (cosmetic == null) {
                    problems.add("Определение модели равно null");
                    continue;
                }
                if (cosmetic.type() == CosmeticType.BACKGROUND || cosmetic.type() == null) {
                    problems.add("Модель '" + cosmetic.id() + "' должна иметь тип PREFIX или SUFFIX");
                    continue;
                }
                if (Cosmetic.NONE_ID.equals(cosmetic.id())) {
                    problems.add("ID 'none' зарезервирован для типа " + cosmetic.type());
                    continue;
                }
                Map<String, ModelGlyph> destination = cosmetic.type() == CosmeticType.PREFIX ? prefixMap : suffixMap;
                if (destination.putIfAbsent(cosmetic.id(), cosmetic) != null) {
                    problems.add("Повторяющийся ID типа " + cosmetic.type() + " '" + cosmetic.id() + "'");
                }
            }
        }

        Map<String, String> claimedGlyphs = new HashMap<>();
        Map<String, String> claimedPermissions = new HashMap<>();
        backgroundMap.values().forEach(cosmetic ->
                validateBackground(cosmetic, problems, claimedGlyphs, claimedPermissions));
        prefixMap.values().forEach(cosmetic ->
                validateModel(cosmetic, problems, claimedGlyphs, claimedPermissions));
        suffixMap.values().forEach(cosmetic ->
                validateModel(cosmetic, problems, claimedGlyphs, claimedPermissions));

        if (!problems.isEmpty()) {
            throw new CosmeticValidationException(problems);
        }

        LinkedHashMap<String, BackgroundCosmetic> backgroundsWithNone = new LinkedHashMap<>();
        backgroundsWithNone.put(Cosmetic.NONE_ID, BackgroundCosmetic.none());
        backgroundsWithNone.putAll(backgroundMap);
        LinkedHashMap<String, ModelGlyph> prefixesWithNone = new LinkedHashMap<>();
        prefixesWithNone.put(Cosmetic.NONE_ID, ModelGlyph.none(CosmeticType.PREFIX));
        prefixesWithNone.putAll(prefixMap);
        LinkedHashMap<String, ModelGlyph> suffixesWithNone = new LinkedHashMap<>();
        suffixesWithNone.put(Cosmetic.NONE_ID, ModelGlyph.none(CosmeticType.SUFFIX));
        suffixesWithNone.putAll(suffixMap);

        this.backgrounds = Collections.unmodifiableMap(backgroundsWithNone);
        this.prefixes = Collections.unmodifiableMap(prefixesWithNone);
        this.suffixes = Collections.unmodifiableMap(suffixesWithNone);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Optional<BackgroundCosmetic> findBackground(String id) {
        return Optional.ofNullable(backgrounds.get(normalizeId(id)));
    }

    public BackgroundCosmetic requireBackground(String id) {
        return findBackground(id).orElseThrow(() -> new IllegalArgumentException("Неизвестный фон: " + id));
    }

    public Optional<ModelGlyph> findModel(CosmeticType type, String id) {
        if (type == CosmeticType.BACKGROUND) {
            return Optional.empty();
        }
        return Optional.ofNullable(modelMap(type).get(normalizeId(id)));
    }

    public ModelGlyph requireModel(CosmeticType type, String id) {
        return findModel(type, id).orElseThrow(() ->
                new IllegalArgumentException("Неизвестная косметика типа " + type + ": " + id));
    }

    public Optional<? extends Cosmetic> find(CosmeticType type, String id) {
        if (type == null) {
            return Optional.empty();
        }
        return type == CosmeticType.BACKGROUND ? findBackground(id) : findModel(type, id);
    }

    public boolean contains(CosmeticType type, String id) {
        return find(type, id).isPresent();
    }

    public Collection<BackgroundCosmetic> backgrounds() {
        return backgrounds.values();
    }

    public Collection<ModelGlyph> prefixes() {
        return prefixes.values();
    }

    public Collection<ModelGlyph> suffixes() {
        return suffixes.values();
    }

    public Collection<? extends Cosmetic> all(CosmeticType type) {
        return switch (type) {
            case BACKGROUND -> backgrounds();
            case PREFIX -> prefixes();
            case SUFFIX -> suffixes();
        };
    }

    private Map<String, ModelGlyph> modelMap(CosmeticType type) {
        return switch (type) {
            case PREFIX -> prefixes;
            case SUFFIX -> suffixes;
            case BACKGROUND -> throw new IllegalArgumentException(
                    "BACKGROUND не является категорией моделей символов");
        };
    }

    private static void validateBackground(
            BackgroundCosmetic background,
            List<String> problems,
            Map<String, String> claimedGlyphs,
            Map<String, String> claimedPermissions
    ) {
        String context = "Фон '" + background.id() + "'";
        validateCommon(background, context, problems, claimedPermissions);
        if (background.leftWidth() <= 0) {
            problems.add(context + " имеет некорректную логическую ширину левой границы "
                    + background.leftWidth());
        }
        if (background.rightWidth() <= 0) {
            problems.add(context + " имеет некорректную логическую ширину правой границы "
                    + background.rightWidth());
        }
        if (background.paddingLeft() < 0 || background.paddingRight() < 0) {
            problems.add(context + " имеет отрицательный внутренний отступ");
        }
        if (background.gapBefore() < 0 || background.gapAfter() < 0) {
            problems.add(context + " имеет отрицательный внешний отступ");
        }
        if (!COLOR.matcher(background.textColor()).matches()) {
            problems.add(context + " имеет некорректный цвет текста '" + background.textColor() + "'");
        }
        if (background.bodySegments().isEmpty()) {
            problems.add(context + " не содержит сегментов основной части");
        }

        int maximum = 0;
        for (Integer width : background.bodySegments().keySet()) {
            if (width == null || width <= 0 || (width & (width - 1)) != 0) {
                problems.add(context + " имеет некорректную логическую ширину сегмента " + width
                        + " (ожидается степень двойки)");
            } else {
                maximum = Math.max(maximum, width);
            }
        }
        for (int width = 1; width > 0 && width <= maximum; width <<= 1) {
            if (!background.bodySegments().containsKey(width)) {
                problems.add(context + ": отсутствует сегмент шириной " + width);
            }
        }

        validateAsset(background.leftCap(), context + ", левая граница", problems, claimedGlyphs);
        validateAsset(background.rightCap(), context + ", правая граница", problems, claimedGlyphs);
        background.bodySegments().forEach((width, asset) ->
                validateAsset(asset, context + ", сегмент " + width, problems, claimedGlyphs));

        String font = background.font();
        if (!font.isEmpty()) {
            if (!font.equals(background.leftCap().font()) || !font.equals(background.rightCap().font())) {
                problems.add(context + " использует разные шрифты для левой и правой границ");
            }
            background.bodySegments().forEach((width, asset) -> {
                if (!font.equals(asset.font())) {
                    problems.add(context + ": сегмент " + width + " использует другой шрифт");
                }
            });
        }
    }

    private static void validateModel(
            ModelGlyph model,
            List<String> problems,
            Map<String, String> claimedGlyphs,
            Map<String, String> claimedPermissions
    ) {
        String context = typeName(model.type()) + " '" + model.id() + "'";
        validateCommon(model, context, problems, claimedPermissions);
        if (model.gapBefore() < 0 || model.gapAfter() < 0) {
            problems.add(context + " имеет отрицательный внешний отступ");
        }
        validateAsset(model.asset(), context, problems, claimedGlyphs);
    }

    private static void validateCommon(
            Cosmetic cosmetic,
            String context,
            List<String> problems,
            Map<String, String> claimedPermissions
    ) {
        if (!ID.matcher(cosmetic.id()).matches()) {
            problems.add(context + " имеет некорректный ID '" + cosmetic.id() + "'");
        }
        if (cosmetic.displayName().isBlank()) {
            problems.add(context + " имеет пустое отображаемое имя");
        }
        if (cosmetic.permission().isEmpty()) {
            problems.add(context + " не имеет отдельного права");
        } else if (!PERMISSION.matcher(cosmetic.permission()).matches()) {
            problems.add(context + " имеет некорректное право '" + cosmetic.permission() + "'");
        } else {
            String previous = claimedPermissions.putIfAbsent(cosmetic.permission(), context);
            if (previous != null) {
                problems.add(context + " повторно использует право '" + cosmetic.permission()
                        + "', уже назначенное для " + previous);
            }
        }
        if (!MATERIAL.matcher(cosmetic.guiMaterial()).matches()) {
            problems.add(context + " имеет некорректный материал GUI '" + cosmetic.guiMaterial() + "'");
        }
    }

    private static void validateAsset(
            GlyphAsset asset,
            String context,
            List<String> problems,
            Map<String, String> claimedGlyphs
    ) {
        if (asset == null) {
            problems.add(context + " не содержит метаданных символа");
            return;
        }
        if (!FONT.matcher(asset.font()).matches()) {
            problems.add(context + " имеет некорректный ключ шрифта '" + asset.font() + "'");
        }
        if (asset.glyph().codePointCount(0, asset.glyph().length()) != 1) {
            problems.add(context + ": символ должен содержать ровно одну кодовую точку Unicode");
        } else {
            String glyphKey = asset.font() + '\u0000' + asset.glyph();
            String previous = claimedGlyphs.putIfAbsent(glyphKey, context);
            if (previous != null) {
                problems.add(context + " дублирует символ " + printableGlyph(asset.glyph())
                        + ", уже используемый для " + previous);
            }
        }
        if (asset.texturePath().isEmpty()
                || !TEXTURE.matcher(asset.texturePath()).matches()
                || asset.texturePath().contains("..")
                || asset.texturePath().startsWith("/")) {
            problems.add(context + " имеет некорректный путь к текстуре '" + asset.texturePath() + "'");
        }
        if (asset.textureWidth() <= 0) {
            problems.add(context + " имеет некорректную ширину текстуры " + asset.textureWidth());
        }
        if (asset.advanceWidth() <= 0) {
            problems.add(context + " имеет некорректную ширину смещения " + asset.advanceWidth());
        }
        if (asset.height() <= 0) {
            problems.add(context + " имеет некорректную высоту " + asset.height());
        }
        if (asset.ascent() < 0 || asset.ascent() > asset.height()) {
            problems.add(context + " имеет подъём " + asset.ascent() + " вне диапазона 0..height");
        }
    }

    private static String printableGlyph(String glyph) {
        return glyph.isEmpty() ? "<пусто>" : String.format("U+%04X", glyph.codePointAt(0));
    }

    private static String typeName(CosmeticType type) {
        return switch (type) {
            case BACKGROUND -> "Фон";
            case PREFIX -> "Префикс";
            case SUFFIX -> "Суффикс";
        };
    }

    private static String normalizeId(String id) {
        return id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
    }

    public static final class Builder {
        private final List<BackgroundCosmetic> backgrounds = new ArrayList<>();
        private final List<ModelGlyph> models = new ArrayList<>();

        public Builder addBackground(BackgroundCosmetic background) {
            backgrounds.add(background);
            return this;
        }

        public Builder addModel(ModelGlyph model) {
            models.add(model);
            return this;
        }

        public Builder addPrefix(ModelGlyph prefix) {
            if (prefix != null && prefix.type() != CosmeticType.PREFIX) {
                throw new IllegalArgumentException("Ожидалась модель PREFIX, получено: " + prefix.type());
            }
            return addModel(prefix);
        }

        public Builder addSuffix(ModelGlyph suffix) {
            if (suffix != null && suffix.type() != CosmeticType.SUFFIX) {
                throw new IllegalArgumentException("Ожидалась модель SUFFIX, получено: " + suffix.type());
            }
            return addModel(suffix);
        }

        public CosmeticRegistry build() {
            return new CosmeticRegistry(backgrounds, models);
        }
    }
}

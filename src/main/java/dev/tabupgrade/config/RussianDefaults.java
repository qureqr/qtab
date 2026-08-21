package dev.tabupgrade.config;

import dev.tabupgrade.cosmetic.CosmeticSelectionMigration;
import dev.tabupgrade.cosmetic.CosmeticType;

import java.util.Map;
import java.util.Set;

/** Мягко локализует только неизменённые английские значения из старых стандартных YAML. */
final class RussianDefaults {
    private static final Set<String> LEGACY_DARK_TEXT_BACKGROUNDS = Set.of(
            "white", "yellow", "lime", "toxic", "silver", "gold"
    );

    private static final Map<String, Translation> BACKGROUNDS = Map.ofEntries(
            entry("admin_red", "Admin Red", "Админский красный"),
            entry("white", "Pure White", "Чистый белый"),
            entry("black", "Black", "Чёрный"),
            entry("gray", "Gray", "Серый"),
            entry("orange", "Orange", "Оранжевый"),
            entry("yellow", "Yellow", "Жёлтый"),
            entry("green", "Green", "Зелёный"),
            entry("lime", "Lime", "Лаймовый"),
            entry("cyan", "Cyan", "Бирюзовый"),
            entry("blue", "Blue", "Синий"),
            entry("dark_blue", "Dark Blue", "Тёмно-синий"),
            entry("purple", "Purple", "Фиолетовый"),
            entry("pink", "Pink", "Розовый"),
            entry("crimson", "Crimson", "Багровый"),
            entry("void", "Void", "Пустота"),
            entry("glitch_red", "Red Glitch", "Красный глитч"),
            entry("glitch_blue", "Blue Glitch", "Синий глитч"),
            entry("glitch_purple", "Purple Glitch", "Фиолетовый глитч"),
            entry("silver", "Silver", "Серебряный"),
            entry("gold", "Gold", "Золотой"),
            entry("ice", "Ice", "Ледяной"),
            entry("toxic", "Toxic", "Токсичный"),
            entry("aqua_float", "Aqua Float", "Аква-флоат"),
            entry("rainbow_flow", "Rainbow Flow", "Радужный поток"),
            entry("slime_flow", "Slime Flow", "Поток слизи"),
            entry("lava_flow", "Lava Flow", "Поток лавы"),
            entry("void_drift", "Void Drift", "Дрейф пустоты"),
            entry("ice_shimmer", "Ice Shimmer", "Ледяное мерцание"),
            entry("toxic_bubbles", "Toxic Bubbles", "Токсичные пузыри"),
            entry("neon_scan", "Neon Scan", "Неоновый сканер")
    );

    /** Названия из ранней версии генератора превью, встречавшиеся в готовых конфигурациях. */
    private static final Map<String, Translation> LEGACY_BACKGROUND_ALIASES = Map.ofEntries(
            entry("black", "Obsidian Black", "Чёрный"),
            entry("gray", "Steel Gray", "Серый"),
            entry("orange", "Ember Orange", "Оранжевый"),
            entry("yellow", "Sun Yellow", "Жёлтый"),
            entry("green", "Forest Green", "Зелёный"),
            entry("lime", "Slime Lime", "Лаймовый"),
            entry("cyan", "Aqua Circuit", "Бирюзовый"),
            entry("blue", "Royal Blue", "Синий"),
            entry("dark_blue", "Midnight Blue", "Тёмно-синий"),
            entry("purple", "Arcane Purple", "Фиолетовый"),
            entry("pink", "Rose Pink", "Розовый"),
            entry("gold", "Royal Gold", "Золотой"),
            entry("ice", "Glacial Ice", "Ледяной")
    );

    private static final Map<String, Translation> PREFIXES = Map.ofEntries(
            entry("admin", "Admin", "Админ"),
            entry("crown", "Crown", "Корона"),
            entry("pentagram", "Pentagram", "Пентаграмма"),
            entry("star", "Star", "Звезда"),
            entry("diamond", "Diamond", "Алмаз"),
            entry("wing", "Wing", "Крыло"),
            entry("skull", "Skull", "Череп"),
            entry("eye", "Eye", "Глаз"),
            entry("lightning", "Lightning", "Молния"),
            entry("flame", "Flame", "Пламя"),
            entry("glitch", "Digital Glitch", "Цифровой глитч"),
            entry("void", "Void", "Пустота")
    );

    private static final Map<String, Translation> SUFFIXES = Map.ofEntries(
            entry("heart", "Heart", "Сердце"),
            entry("flame", "Flame", "Пламя"),
            entry("spark", "Spark", "Искра"),
            entry("star", "Star", "Звезда"),
            entry("diamond", "Diamond", "Алмаз"),
            entry("cross", "Cross", "Крест"),
            entry("glitch", "Glitch", "Глитч"),
            entry("glitch_red", "Red Glitch", "Красный глитч"),
            entry("glitch_blue", "Blue Glitch", "Синий глитч"),
            entry("glitch_purple", "Purple Glitch", "Фиолетовый глитч"),
            entry("eye", "Eye", "Глаз"),
            entry("moon", "Moon", "Луна"),
            entry("void", "Void", "Пустота"),
            entry("lightning", "Lightning", "Молния"),
            entry("pixel_wing", "Pixel Wing", "Пиксельное крыло"),
            entry("crown", "Crown", "Корона"),
            entry("pentagram", "Pentagram", "Пентаграмма"),
            entry("wing", "Wing", "Крыло"),
            entry("skull", "Skull", "Череп")
    );

    private static final Map<String, Translation> PRIVILEGES = Map.of(
            "default", new Translation("Default", "Обычный"),
            "vip", new Translation("VIP", "VIP"),
            "premium", new Translation("Premium", "Премиум"),
            "admin", new Translation("Admin", "Администратор")
    );

    private static final Map<String, Translation> PREFIX_FALLBACKS = Map.ofEntries(
            entry("admin", "[Admin]", "[Админ]"),
            entry("crown", "[Crown]", "[Корона]"),
            entry("pentagram", "[Pentagram]", "[Пентаграмма]"),
            entry("star", "[Star]", "[Звезда]"),
            entry("diamond", "[Diamond]", "[Алмаз]"),
            entry("wing", "[Wing]", "[Крыло]"),
            entry("skull", "[Skull]", "[Череп]"),
            entry("eye", "[Eye]", "[Глаз]"),
            entry("lightning", "[Lightning]", "[Молния]"),
            entry("flame", "[Flame]", "[Пламя]"),
            entry("glitch", "[Glitch]", "[Глитч]"),
            entry("void", "[Void]", "[Пустота]")
    );

    private RussianDefaults() {
    }

    static String cosmeticName(CosmeticType type, String id, String configured) {
        Map<String, Translation> translations = switch (type) {
            case BACKGROUND -> BACKGROUNDS;
            case PREFIX -> PREFIXES;
            case SUFFIX -> SUFFIXES;
        };
        String translated = translate(translations.get(id), configured);
        if (type == CosmeticType.BACKGROUND && java.util.Objects.equals(translated, configured)) {
            return translate(LEGACY_BACKGROUND_ALIASES.get(id), configured);
        }
        return translated;
    }

    static String privilegeName(String id, String configured) {
        return translate(PRIVILEGES.get(id), configured);
    }

    static String fallbackText(CosmeticType type, String id, String configured) {
        if (type == CosmeticType.PREFIX
                || type == CosmeticType.SUFFIX && CosmeticSelectionMigration.isMovedPrefix(id)) {
            return translate(PREFIX_FALLBACKS.get(id), configured);
        }
        return configured;
    }

    static String resourcePackPrompt(String configured) {
        if ("This server uses custom TAB graphics.".equals(configured)) {
            return "<yellow>Для правильного отображения TAB требуется ресурспак.</yellow>";
        }
        return configured;
    }

    /**
     * Migrates the exact dark nickname color shipped for these presets in older split YAML files.
     * Any other background id or configured color is preserved verbatim.
     */
    static String backgroundTextColor(String id, String configured) {
        if ("#202020".equals(configured) && LEGACY_DARK_TEXT_BACKGROUNDS.contains(id)) {
            return "#FFFFFF";
        }
        return configured;
    }

    private static String translate(Translation translation, String configured) {
        if (translation == null || configured == null) {
            return configured;
        }
        return configured.equals(translation.english()) ? translation.russian() : configured;
    }

    private static Map.Entry<String, Translation> entry(String id, String english, String russian) {
        return Map.entry(id, new Translation(english, russian));
    }

    private record Translation(String english, String russian) {
    }
}

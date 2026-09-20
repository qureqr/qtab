package dev.qchat.config;

import dev.qchat.cosmetic.BackgroundCosmetic;
import dev.qchat.cosmetic.CosmeticRegistry;
import dev.qchat.cosmetic.CosmeticSelectionMigration;
import dev.qchat.cosmetic.CosmeticAnimationEffect;
import dev.qchat.cosmetic.CosmeticType;
import dev.qchat.cosmetic.GlyphAsset;
import dev.qchat.cosmetic.ModelGlyph;
import dev.qchat.cosmetic.PlayerCosmeticSelection;
import dev.qchat.font.SpaceGlyphs;
import dev.qchat.privilege.PrivilegeDefinition;
import dev.qchat.privilege.PrivilegeRegistry;
import net.kyori.adventure.key.Key;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Loads and validates all split QChat configuration files before services are started. */
public final class ConfigManager {
    private static final List<String> SPLIT_FILES = List.of(
            "backgrounds.yml", "prefixes.yml", "suffixes.yml", "privileges.yml"
    );

    private final CosmeticRegistry cosmetics;
    private final PrivilegeRegistry privileges;
    private final SpaceGlyphs spaces;
    private final RenderingConfig rendering;
    private final GuiConfig gui;
    private final ChatConfig chat;
    private final ResourcePackConfig resourcePack;
    private final long updatePeriod;

    public ConfigManager(JavaPlugin plugin) {
        Objects.requireNonNull(plugin, "plugin");
        plugin.saveDefaultConfig();
        for (String resource : SPLIT_FILES) {
            File target = new File(plugin.getDataFolder(), resource);
            if (!target.exists()) plugin.saveResource(resource, false);
        }

        YamlConfiguration root = ConfigFiles.load(plugin.getDataFolder().toPath().resolve("config.yml"));
        ConfigFiles.validateRoot(root, (YamlConfiguration) bundled(plugin, "config.yml"));
        this.rendering = new RenderingConfig(
                root.getInt("rendering.prefix-gap", 2),
                root.getInt("rendering.suffix-gap", 2),
                root.getInt("rendering.nickname-padding.left", 5),
                root.getInt("rendering.nickname-padding.right", 5)
        );
        this.gui = new GuiConfig(root.getBoolean("gui.show-locked-cosmetics", true));
        this.chat = new ChatConfig(
                root.getBoolean("chat.enabled", true),
                new ChatConfig.Local(
                        root.getBoolean("chat.local.enabled", true),
                        root.getDouble("chat.local.radius", 100.0),
                        root.getBoolean("chat.local.show-marker", false),
                        root.getString("chat.local.marker", "<gray>[L]</gray>")
                ),
                new ChatConfig.Global(
                        root.getBoolean("chat.global.enabled", true),
                        root.getString("chat.global.trigger", "!"),
                        root.getString("chat.global.marker", "<aqua>[G]</aqua>")
                ),
                root.getString("chat.separator", "<gray> » </gray>"),
                root.getString("chat.message-color", "#AAAAAA")
        );
        this.updatePeriod = Math.max(10L, root.getLong("update-period-ticks", 20));
        ConfigurationSection pack = required(root, "resource-pack");
        this.resourcePack = new ResourcePackConfig(
                pack.getBoolean("enabled"),
                resourcePackId(pack.getString("id", "6b3f10f2-4348-40c1-9f72-946668f7e7e1")),
                pack.getString("url", ""),
                pack.getString("sha1", ""), pack.getBoolean("required", true),
                RussianDefaults.resourcePackPrompt(pack.getString(
                        "prompt", "<yellow>Для отображения TAB требуется ресурспак.</yellow>"))
        );

        ConfigurationSection space = required(root, "spaces");
        this.spaces = new SpaceGlyphs(
                Key.key(Objects.requireNonNull(space.getString("font"))),
                glyphMap(required(root, "spaces.positive")),
                glyphMap(required(root, "spaces.negative"))
        );

        CosmeticRegistry.Builder registry = CosmeticRegistry.builder();
        FileConfiguration backgroundYaml = load(plugin, "backgrounds.yml");
        mergeMissingConceptBackgrounds(backgroundYaml, bundled(plugin, "backgrounds.yml"));
        loadBackgrounds(backgroundYaml, registry);
        FileConfiguration prefixYaml = load(plugin, "prefixes.yml");
        FileConfiguration suffixYaml = load(plugin, "suffixes.yml");
        loadModels(prefixYaml, "prefixes", CosmeticType.PREFIX, registry);
        loadModels(suffixYaml, "suffixes", CosmeticType.SUFFIX, registry);
        loadLegacyMovedPrefixes(prefixYaml, suffixYaml, registry);
        this.cosmetics = registry.build();
        this.privileges = loadPrivileges(load(plugin, "privileges.yml"), cosmetics);
    }

    /** Makes newly bundled concepts available without overwriting an administrator's split YAML. */
    private static void mergeMissingConceptBackgrounds(
            FileConfiguration configured,
            FileConfiguration bundled
    ) {
        ConfigurationSection target = required(configured, "backgrounds");
        ConfigurationSection defaults = required(bundled, "backgrounds");
        for (String id : CosmeticAnimationEffect.bundledAnimatedBackgroundIds()) {
            if (target.isConfigurationSection(id)) continue;
            ConfigurationSection source = required(defaults, id);
            copySection(source, target.createSection(id));
        }
    }

    private static void copySection(ConfigurationSection source, ConfigurationSection target) {
        for (String key : source.getKeys(false)) {
            ConfigurationSection child = source.getConfigurationSection(key);
            if (child != null) {
                copySection(child, target.createSection(key));
            } else {
                target.set(key, source.get(key));
            }
        }
    }

    private void loadBackgrounds(FileConfiguration yaml, CosmeticRegistry.Builder registry) {
        ConfigurationSection all = required(yaml, "backgrounds");
        for (String id : all.getKeys(false)) {
            ConfigurationSection section = required(all, id);
            String font = requiredString(section, "font");
            String textureRoot = requiredString(section, "texture-root");
            int ascent = section.getInt("ascent", 8);
            int height = section.getInt("height", 10);
            int leftWidth = section.getInt("left-width");
            int rightWidth = section.getInt("right-width");
            GlyphAsset left = asset(font, unicode(requiredString(section, "left")),
                    textureRoot + "/left.png", leftWidth, leftWidth + 1, ascent, height);
            Map<Integer, GlyphAsset> segments = new HashMap<>();
            ConfigurationSection configuredSegments = required(section, "segments");
            for (String key : configuredSegments.getKeys(false)) {
                int width = Integer.parseInt(key);
                segments.put(width, asset(font, unicode(requiredString(configuredSegments, key)),
                        textureRoot + "/" + width + ".png", width, width + 1, ascent, height));
            }
            GlyphAsset right = asset(font, unicode(requiredString(section, "right")),
                    textureRoot + "/right.png", rightWidth, rightWidth + 1, ascent, height);
            registry.addBackground(new BackgroundCosmetic(
                    id,
                    RussianDefaults.cosmeticName(CosmeticType.BACKGROUND, id,
                            section.getString("display-name", id)),
                    requiredString(section, "permission"),
                    left, leftWidth, segments, right, rightWidth,
                    section.getInt("padding.left", rendering.paddingLeft()),
                    section.getInt("padding.right", rendering.paddingRight()),
                    RussianDefaults.backgroundTextColor(
                            id, section.getString("text-color", "#FFFFFF")),
                    section.getInt("gap-before", 0), section.getInt("gap-after", 0),
                    section.getString("gui-material", "PAPER"),
                    animation(section, CosmeticType.BACKGROUND, id)
            ));
        }
    }

    private void loadModels(
            FileConfiguration yaml,
            String root,
            CosmeticType type,
            CosmeticRegistry.Builder registry
    ) {
        ConfigurationSection all = required(yaml, root);
        for (String id : all.getKeys(false)) {
            if (type == CosmeticType.PREFIX && CosmeticSelectionMigration.isMovedPrefix(id)) {
                continue;
            }
            ConfigurationSection section = required(all, id);
            registry.addModel(model(id, type, section, null, null));
        }
    }

    /** Adds moved models for servers that still have the pre-migration split YAML files. */
    private void loadLegacyMovedPrefixes(
            FileConfiguration prefixYaml,
            FileConfiguration suffixYaml,
            CosmeticRegistry.Builder registry
    ) {
        ConfigurationSection prefixes = required(prefixYaml, "prefixes");
        ConfigurationSection suffixes = required(suffixYaml, "suffixes");
        for (String id : CosmeticSelectionMigration.MOVED_PREFIX_IDS) {
            ConfigurationSection source = prefixes.getConfigurationSection(id);
            if (source == null || suffixes.isConfigurationSection(id)) {
                continue;
            }
            registry.addModel(model(
                    id,
                    CosmeticType.SUFFIX,
                    source,
                    "qchat.suffix." + id,
                    "qchat:font/suffixes/" + id + ".png"
            ));
        }
    }

    private ModelGlyph model(
            String id,
            CosmeticType type,
            ConfigurationSection section,
            String permissionOverride,
            String textureOverride
    ) {
        int gapBefore = section.contains("gap-before") && type == CosmeticType.SUFFIX
                ? section.getInt("gap-before")
                : type == CosmeticType.SUFFIX ? rendering.suffixGap() : 0;
        int gapAfter = section.contains("gap-after") && type == CosmeticType.PREFIX
                ? section.getInt("gap-after")
                : type == CosmeticType.PREFIX ? rendering.prefixGap() : 0;
        return new ModelGlyph(
                id, type,
                RussianDefaults.cosmeticName(type, id, section.getString("display-name", id)),
                permissionOverride == null ? requiredString(section, "permission") : permissionOverride,
                requiredString(section, "font"), unicode(requiredString(section, "glyph")),
                textureOverride == null ? requiredString(section, "texture") : textureOverride,
                section.getInt("texture-width"), section.getInt("advance-width"),
                section.getInt("ascent", 8), section.getInt("height", 10),
                gapBefore, gapAfter, section.getString("gui-material", "PAPER"),
                RussianDefaults.fallbackText(type, id, section.getString("fallback-text", "")),
                animation(section, type, id)
        );
    }

    private static CosmeticAnimationEffect animation(
            ConfigurationSection section, CosmeticType type, String id
    ) {
        String configured = section.getString("animation.type");
        return configured == null || configured.isBlank()
                ? CosmeticAnimationEffect.legacyDefault(type, id)
                : CosmeticAnimationEffect.parseOrStatic(configured);
    }

    private static PrivilegeRegistry loadPrivileges(FileConfiguration yaml, CosmeticRegistry cosmetics) {
        ConfigurationSection all = required(yaml, "privileges");
        List<PrivilegeDefinition> definitions = new ArrayList<>();
        for (String id : all.getKeys(false)) {
            ConfigurationSection section = required(all, id);
            LinkedHashSet<String> prefixes = new LinkedHashSet<>(
                    section.getStringList("unlocks.prefixes"));
            LinkedHashSet<String> suffixes = new LinkedHashSet<>(
                    section.getStringList("unlocks.suffixes"));
            for (String moved : CosmeticSelectionMigration.MOVED_PREFIX_IDS) {
                if (prefixes.remove(moved)) suffixes.add(moved);
            }
            PlayerCosmeticSelection defaults = CosmeticSelectionMigration.migrate(
                    new PlayerCosmeticSelection(
                            section.getString("defaults.background", "none"),
                            section.getString("defaults.prefix", "none"),
                            section.getString("defaults.suffix", "none")
                    ),
                    cosmetics
            );
            definitions.add(new PrivilegeDefinition(
                    id,
                    RussianDefaults.privilegeName(id, section.getString("display-name", id)),
                    section.getInt("priority"),
                    Set.copyOf(section.getStringList("luckperms-groups")),
                    Set.copyOf(section.getStringList("unlocks.backgrounds")),
                    Set.copyOf(prefixes),
                    Set.copyOf(suffixes),
                    defaults
            ));
        }
        return new PrivilegeRegistry(definitions, cosmetics);
    }

    private static GlyphAsset asset(String font, String glyph, String path, int textureWidth,
                                    int advanceWidth, int ascent, int height) {
        return new GlyphAsset(font, glyph, path, textureWidth, advanceWidth, ascent, height);
    }

    private static UUID resourcePackId(String value) {
        try {
            return UUID.fromString(Objects.requireNonNull(value, "resource-pack.id"));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "resource-pack.id должен содержать корректный UUID: " + value, exception);
        }
    }

    private static FileConfiguration load(JavaPlugin plugin, String name) {
        return ConfigFiles.load(plugin.getDataFolder().toPath().resolve(name));
    }

    private static FileConfiguration bundled(JavaPlugin plugin, String name) {
        InputStream input = plugin.getResource(name);
        if (input == null) {
            throw new IllegalArgumentException("Отсутствует встроенный ресурс конфигурации: " + name);
        }
        try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return ConfigFiles.load(reader, name);
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Не удалось прочитать встроенный ресурс: " + name, exception);
        }
    }

    private static Map<Integer, String> glyphMap(ConfigurationSection section) {
        Map<Integer, String> result = new HashMap<>();
        for (String key : section.getKeys(false)) {
            result.put(Integer.parseInt(key), unicode(requiredString(section, key)));
        }
        return result;
    }

    private static ConfigurationSection required(ConfigurationSection parent, String path) {
        ConfigurationSection section = parent.getConfigurationSection(path);
        if (section == null) {
            throw new IllegalArgumentException("Отсутствует раздел конфигурации: " + path);
        }
        return section;
    }

    private static String requiredString(ConfigurationSection section, String path) {
        String value = section.getString(path);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Отсутствует значение конфигурации: " + section.getCurrentPath() + "." + path);
        }
        return value;
    }

    public static String unicode(String value) {
        if (value.matches("\\\\u[0-9a-fA-F]{4}")) {
            return String.valueOf((char) Integer.parseInt(value.substring(2), 16));
        }
        return value;
    }

    public CosmeticRegistry cosmetics() { return cosmetics; }
    public PrivilegeRegistry privileges() { return privileges; }
    public SpaceGlyphs spaces() { return spaces; }
    public RenderingConfig rendering() { return rendering; }
    public GuiConfig gui() { return gui; }
    public ChatConfig chat() { return chat; }
    public ResourcePackConfig resourcePack() { return resourcePack; }
    public long updatePeriod() { return updatePeriod; }
}

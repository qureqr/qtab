package dev.qchat.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Strict YAML loading: Bukkit's convenience loadConfiguration silently returns an empty file on errors. */
public final class ConfigFiles {
    private ConfigFiles() { }

    public static YamlConfiguration load(Path file) {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return load(reader, file.getFileName().toString());
        } catch (IOException exception) {
            throw new IllegalArgumentException("Не удалось прочитать " + file.getFileName(), exception);
        }
    }

    public static YamlConfiguration load(Reader reader, String name) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(reader);
            return yaml;
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalArgumentException("Некорректный YAML в " + name + ": " + exception.getMessage(), exception);
        }
    }

    public static void validateRoot(YamlConfiguration root, YamlConfiguration defaults) {
        int version = root.getInt("config-version", 0);
        if (version < 0 || version > 1) {
            throw new IllegalArgumentException("Неподдерживаемая config-version: " + version);
        }
        for (String path : defaults.getKeys(true)) {
            if (!root.contains(path, true)) continue;
            Object expected = defaults.get(path);
            Object actual = root.get(path);
            boolean valid = expected instanceof org.bukkit.configuration.ConfigurationSection
                    ? actual instanceof org.bukkit.configuration.ConfigurationSection
                    : path.equals("chat.local.radius") ? actual instanceof Number
                    : expected instanceof Integer || expected instanceof Long
                    ? actual instanceof Integer || actual instanceof Long
                    : expected instanceof Number ? actual instanceof Number
                    : expected instanceof Boolean ? actual instanceof Boolean
                    : expected instanceof String ? actual instanceof String : true;
            if (!valid) throw new IllegalArgumentException("config.yml: неверный тип значения " + path);
        }
        root.setDefaults(defaults);
    }
}

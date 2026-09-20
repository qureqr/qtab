package dev.qchat.migration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;

/** The only legacy branding retained: locating and copying existing server data. */
public final class LegacyDataMigration {
    private static final String LEGACY_DIRECTORY = "TABUpgrade";
    private static final List<String> FILES = List.of(
            "config.yml", "backgrounds.yml", "prefixes.yml", "suffixes.yml", "privileges.yml", "players.yml"
    );
    private static final String MARKER = ".migration-in-progress";

    private LegacyDataMigration() { }

    public static void requireSinglePlugin(org.bukkit.plugin.PluginManager plugins) {
        if (plugins.getPlugin(LEGACY_DIRECTORY) != null) {
            throw new IllegalStateException("Удалите предыдущий JAR плагина из plugins перед запуском QChat");
        }
    }

    public static boolean migrate(Path destination) throws IOException {
        destination = destination.toAbsolutePath().normalize();
        Path source = destination.resolveSibling(LEGACY_DIRECTORY);
        Path marker = destination.resolve(MARKER);
        if (!Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) return false;
        // A completed QChat installation always wins, including intentionally missing optional files.
        if (Files.exists(destination.resolve("config.yml")) && !Files.exists(marker)) return false;
        // Refuse an ambiguous merge into an independently created QChat installation.
        if (Files.isDirectory(destination) && !Files.exists(marker)) {
            try (var entries = Files.list(destination)) {
                if (entries.findAny().isPresent()) {
                    throw new IOException("Каталог QChat уже содержит данные; автоматическое объединение отклонено");
                }
            }
        }
        Files.createDirectories(destination);
        if (!Files.exists(marker)) Files.createFile(marker);
        for (String name : FILES) {
            Path original = source.resolve(name);
            Path target = destination.resolve(name);
            if (Files.isSymbolicLink(original) || Files.isSymbolicLink(target)) {
                throw new IOException("Миграция не поддерживает символические ссылки: " + name);
            }
            if (Files.isRegularFile(original) && !Files.exists(target)) {
                Path temporary = Files.createTempFile(destination, ".migration-", ".tmp");
                try {
                    Files.copy(original, temporary, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    Files.move(temporary, target);
                } finally {
                    Files.deleteIfExists(temporary);
                }
            }
        }
        Files.delete(marker);
        return true;
    }
}

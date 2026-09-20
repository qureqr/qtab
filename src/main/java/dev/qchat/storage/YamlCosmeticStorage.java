package dev.qchat.storage;

import dev.qchat.cosmetic.PlayerCosmeticSelection;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dependency-free storage using a deliberately small, human-readable YAML subset.
 *
 * <p>Each mutation rewrites the complete UUID map through a temporary file and an atomic rename
 * when the filesystem supports it. The class is thread-safe within a plugin instance.</p>
 */
public final class YamlCosmeticStorage implements CosmeticStorage {
    private static final Pattern PLAYER = Pattern.compile("^\\s{2}([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}):\\s*$");
    private static final Pattern FIELD = Pattern.compile(
            "^\\s{4}(background|prefix|suffix|animations):\\s*(.*?)\\s*$");

    private final Path file;
    private final Object lock = new Object();

    public YamlCosmeticStorage(Path file) {
        Objects.requireNonNull(file, "file");
        this.file = file.toAbsolutePath().normalize();
    }

    public Path file() {
        return file;
    }

    @Override
    public Optional<PlayerCosmeticSelection> load(UUID uuid) throws IOException {
        Objects.requireNonNull(uuid, "uuid");
        synchronized (lock) {
            return Optional.ofNullable(readAll().get(uuid));
        }
    }

    /** Useful for migration and administrative inspection without exposing a mutable cache. */
    public Map<UUID, PlayerCosmeticSelection> loadAll() throws IOException {
        synchronized (lock) {
            return Map.copyOf(readAll());
        }
    }

    /** Writes one complete snapshot; the asynchronous owner serializes all mutations. */
    public void saveAll(Map<UUID, PlayerCosmeticSelection> selections) throws IOException {
        Map<UUID, PlayerCosmeticSelection> snapshot = Map.copyOf(selections);
        synchronized (lock) {
            writeAtomically(snapshot);
        }
    }

    @Override
    public void save(UUID uuid, PlayerCosmeticSelection selection) throws IOException {
        Objects.requireNonNull(uuid, "uuid");
        Objects.requireNonNull(selection, "selection");
        synchronized (lock) {
            Map<UUID, PlayerCosmeticSelection> selections = readAll();
            selections.put(uuid, selection);
            writeAtomically(selections);
        }
    }

    @Override
    public void delete(UUID uuid) throws IOException {
        Objects.requireNonNull(uuid, "uuid");
        synchronized (lock) {
            Map<UUID, PlayerCosmeticSelection> selections = readAll();
            if (selections.remove(uuid) != null) {
                writeAtomically(selections);
            }
        }
    }

    private Map<UUID, PlayerCosmeticSelection> readAll() throws IOException {
        LinkedHashMap<UUID, MutableSelection> parsed = new LinkedHashMap<>();
        if (!Files.exists(file)) {
            return new LinkedHashMap<>();
        }

        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        UUID current = null;
        boolean rootSeen = false;
        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index);
            if (index == 0 && line.startsWith("\uFEFF")) {
                line = line.substring(1);
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            if ("players:".equals(trimmed)) {
                if (rootSeen) {
                    throw malformed(index, "корневой раздел players указан повторно");
                }
                rootSeen = true;
                current = null;
                continue;
            }
            if (!rootSeen) {
                throw malformed(index, "ожидался корневой раздел players");
            }

            Matcher playerMatcher = PLAYER.matcher(line);
            if (playerMatcher.matches()) {
                UUID uuid;
                try {
                    uuid = UUID.fromString(playerMatcher.group(1));
                } catch (IllegalArgumentException exception) {
                    throw malformed(index, "некорректный UUID", exception);
                }
                if (parsed.containsKey(uuid)) {
                    throw malformed(index, "повторяющийся UUID " + uuid);
                }
                parsed.put(uuid, new MutableSelection());
                current = uuid;
                continue;
            }

            Matcher fieldMatcher = FIELD.matcher(line);
            if (fieldMatcher.matches()) {
                if (current == null) {
                    throw malformed(index, "поле выбора находится вне раздела UUID");
                }
                String value = decodeScalar(fieldMatcher.group(2), index);
                parsed.get(current).set(fieldMatcher.group(1), value, index);
                continue;
            }
            throw malformed(index, "неподдерживаемая структура YAML");
        }

        LinkedHashMap<UUID, PlayerCosmeticSelection> result = new LinkedHashMap<>();
        parsed.forEach((uuid, value) -> result.put(uuid, value.toSelection()));
        return result;
    }

    private void writeAtomically(Map<UUID, PlayerCosmeticSelection> selections) throws IOException {
        Path parent = file.getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "." + file.getFileName(), ".tmp");
        boolean moved = false;
        try {
            Files.writeString(
                    temporary,
                    encode(selections),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE
            );
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                channel.force(true);
            }
            try {
                Files.move(temporary, file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            moved = true;
        } finally {
            if (!moved) {
                Files.deleteIfExists(temporary);
            }
        }
    }

    private static String encode(Map<UUID, PlayerCosmeticSelection> selections) {
        StringBuilder yaml = new StringBuilder(128 + selections.size() * 160);
        yaml.append("# Выбранная косметика QChat. Ники игроков намеренно не сохраняются.\n");
        yaml.append("players:\n");
        selections.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(UUID::toString)))
                .forEach(entry -> {
                    PlayerCosmeticSelection selection = entry.getValue();
                    yaml.append("  ").append(entry.getKey()).append(":\n");
                    yaml.append("    background: \"").append(escape(selection.backgroundId())).append("\"\n");
                    yaml.append("    prefix: \"").append(escape(selection.prefixId())).append("\"\n");
                    yaml.append("    suffix: \"").append(escape(selection.suffixId())).append("\"\n");
                    yaml.append("    animations: ").append(selection.animationsEnabled()).append("\n");
                });
        return yaml.toString();
    }

    private static String decodeScalar(String raw, int lineIndex) throws IOException {
        String value = raw.trim();
        if (!value.startsWith("\"")) {
            int comment = value.indexOf(" #");
            return (comment >= 0 ? value.substring(0, comment) : value).trim();
        }
        if (value.length() < 2 || !value.endsWith("\"")) {
            throw malformed(lineIndex, "незакрытое значение в кавычках");
        }
        StringBuilder result = new StringBuilder(value.length() - 2);
        boolean escaped = false;
        for (int index = 1; index < value.length() - 1; index++) {
            char character = value.charAt(index);
            if (escaped) {
                result.append(switch (character) {
                    case '\\' -> '\\';
                    case '"' -> '"';
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    default -> throw malformed(
                            lineIndex, "неподдерживаемая экранированная последовательность '\\" + character + "'");
                });
                escaped = false;
            } else if (character == '\\') {
                escaped = true;
            } else {
                result.append(character);
            }
        }
        if (escaped) {
            throw malformed(lineIndex, "незавершённая экранированная последовательность");
        }
        return result.toString();
    }

    private static String escape(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private static IOException malformed(int zeroBasedLine, String reason) {
        return new IOException(
                "Некорректное хранилище косметики, строка " + (zeroBasedLine + 1) + ": " + reason);
    }

    private static IOException malformed(int zeroBasedLine, String reason, Exception cause) {
        return new IOException(
                "Некорректное хранилище косметики, строка " + (zeroBasedLine + 1) + ": " + reason,
                cause
        );
    }

    private static final class MutableSelection {
        private String background;
        private String prefix;
        private String suffix;
        private boolean hasBackground;
        private boolean hasPrefix;
        private boolean hasSuffix;
        private boolean animations = true;
        private boolean hasAnimations;

        private void set(String field, String value, int lineIndex) throws IOException {
            switch (field) {
                case "background" -> {
                    if (hasBackground) {
                        throw malformed(lineIndex, "поле background указано повторно");
                    }
                    background = value;
                    hasBackground = true;
                }
                case "prefix" -> {
                    if (hasPrefix) {
                        throw malformed(lineIndex, "поле prefix указано повторно");
                    }
                    prefix = value;
                    hasPrefix = true;
                }
                case "suffix" -> {
                    if (hasSuffix) {
                        throw malformed(lineIndex, "поле suffix указано повторно");
                    }
                    suffix = value;
                    hasSuffix = true;
                }
                case "animations" -> {
                    if (hasAnimations) {
                        throw malformed(lineIndex, "поле animations указано повторно");
                    }
                    if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                        throw malformed(lineIndex, "поле animations должно содержать true или false");
                    }
                    animations = Boolean.parseBoolean(value);
                    hasAnimations = true;
                }
                default -> throw malformed(lineIndex, "неизвестное поле " + field);
            }
        }

        private PlayerCosmeticSelection toSelection() {
            return new PlayerCosmeticSelection(background, prefix, suffix, animations);
        }
    }
}

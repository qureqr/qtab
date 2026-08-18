package dev.tabupgrade.privilege;

import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.CosmeticRegistry;
import dev.tabupgrade.cosmetic.CosmeticType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Immutable privilege registry with cross-reference validation against cosmetics. */
public final class PrivilegeRegistry {
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9_.-]*");
    private static final Pattern GROUP = Pattern.compile("[a-z0-9][a-z0-9_.-]*");

    /** Highest priority first; ties are resolved by lexical ID order. */
    public static final Comparator<PrivilegeDefinition> HIGHEST_FIRST =
            Comparator.comparingInt(PrivilegeDefinition::priority).reversed()
                    .thenComparing(PrivilegeDefinition::id);

    private final Map<String, PrivilegeDefinition> definitions;
    private final List<PrivilegeDefinition> byPriority;

    public PrivilegeRegistry(Collection<PrivilegeDefinition> definitions, CosmeticRegistry cosmetics) {
        if (cosmetics == null) {
            throw new IllegalArgumentException("Требуется реестр косметики");
        }
        List<String> problems = new ArrayList<>();
        LinkedHashMap<String, PrivilegeDefinition> indexed = new LinkedHashMap<>();
        if (definitions != null) {
            for (PrivilegeDefinition definition : definitions) {
                if (definition == null) {
                    problems.add("Определение привилегии равно null");
                    continue;
                }
                if (indexed.putIfAbsent(definition.id(), definition) != null) {
                    problems.add("Повторяющийся ID привилегии '" + definition.id() + "'");
                }
            }
        }

        for (PrivilegeDefinition definition : indexed.values()) {
            validate(definition, cosmetics, problems);
        }
        if (!problems.isEmpty()) {
            throw new PrivilegeValidationException(problems);
        }

        this.definitions = Collections.unmodifiableMap(indexed);
        this.byPriority = indexed.values().stream().sorted(HIGHEST_FIRST).toList();
    }

    public Optional<PrivilegeDefinition> find(String id) {
        return Optional.ofNullable(definitions.get(normalize(id)));
    }

    public PrivilegeDefinition require(String id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Неизвестная привилегия: " + id));
    }

    public Collection<PrivilegeDefinition> definitions() {
        return definitions.values();
    }

    public List<PrivilegeDefinition> byPriority() {
        return byPriority;
    }

    /** Returns every matching privilege in deterministic highest-first order. */
    public List<PrivilegeDefinition> matching(Set<String> effectiveGroups) {
        return byPriority.stream().filter(definition -> definition.matchesAnyGroup(effectiveGroups)).toList();
    }

    private static void validate(
            PrivilegeDefinition definition,
            CosmeticRegistry cosmetics,
            List<String> problems
    ) {
        String context = "Привилегия '" + definition.id() + "'";
        if (!ID.matcher(definition.id()).matches()) {
            problems.add(context + " имеет некорректный ID");
        }
        if (definition.displayName().isBlank()) {
            problems.add(context + " имеет пустое отображаемое имя");
        }
        for (String group : definition.luckPermsGroups()) {
            if (!GROUP.matcher(group).matches()) {
                problems.add(context + " содержит некорректную группу LuckPerms '" + group + "'");
            }
        }
        for (CosmeticType type : CosmeticType.values()) {
            for (String cosmeticId : definition.unlocks(type)) {
                if (!cosmetics.contains(type, cosmeticId)) {
                    problems.add(context + " ссылается на неизвестный " + typeName(type)
                            + " в unlocks: '" + cosmeticId + "'");
                }
            }
            String defaultId = definition.defaultId(type);
            if (!Cosmetic.NONE_ID.equals(defaultId) && !cosmetics.contains(type, defaultId)) {
                problems.add(context + " содержит неизвестный " + typeName(type)
                        + " по умолчанию: '" + defaultId + "'");
            }
        }
    }

    private static String typeName(CosmeticType type) {
        return switch (type) {
            case BACKGROUND -> "фон";
            case PREFIX -> "префикс";
            case SUFFIX -> "суффикс";
        };
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}

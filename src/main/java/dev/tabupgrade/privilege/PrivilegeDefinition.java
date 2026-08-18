package dev.tabupgrade.privilege;

import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.PlayerCosmeticSelection;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/** Configured role-to-cosmetic mapping. */
public record PrivilegeDefinition(
        String id,
        String displayName,
        int priority,
        Set<String> luckPermsGroups,
        Set<String> unlockedBackgrounds,
        Set<String> unlockedPrefixes,
        Set<String> unlockedSuffixes,
        PlayerCosmeticSelection defaults
) {
    public PrivilegeDefinition {
        id = normalize(id);
        displayName = displayName == null ? "" : displayName.trim();
        luckPermsGroups = normalizedSet(luckPermsGroups);
        unlockedBackgrounds = normalizedSet(unlockedBackgrounds);
        unlockedPrefixes = normalizedSet(unlockedPrefixes);
        unlockedSuffixes = normalizedSet(unlockedSuffixes);
        defaults = defaults == null ? PlayerCosmeticSelection.none() : defaults;
    }

    public Set<String> unlocks(CosmeticType type) {
        return switch (type) {
            case BACKGROUND -> unlockedBackgrounds;
            case PREFIX -> unlockedPrefixes;
            case SUFFIX -> unlockedSuffixes;
        };
    }

    public String defaultId(CosmeticType type) {
        return defaults.selected(type);
    }

    public boolean matchesAnyGroup(Collection<String> effectiveGroups) {
        if (effectiveGroups == null || effectiveGroups.isEmpty()) {
            return false;
        }
        for (String group : effectiveGroups) {
            if (group != null && luckPermsGroups.contains(normalize(group))) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> normalizedSet(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String value : values) {
            String normalized = normalize(value);
            if (!normalized.isEmpty()) {
                result.add(normalized);
            }
        }
        return Set.copyOf(result);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}

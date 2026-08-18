package dev.tabupgrade.privilege;

import java.util.Set;

/**
 * Platform-neutral view of effective authorization data.
 * Implementations backed by LuckPerms should expose inherited/effective groups and permissions.
 */
public interface EntitlementSubject {
    Set<String> effectiveGroups();

    boolean hasPermission(String permission);

    /** Явный обход всех ограничений, используемый только для Bukkit OP. */
    default boolean hasAllCosmetics() {
        return false;
    }
}

package dev.tabupgrade.luckperms;

import dev.tabupgrade.privilege.EntitlementSubject;
import net.luckperms.api.cacheddata.CachedPermissionData;

import java.util.Objects;
import java.util.Set;

final class LuckPermsEntitlementSubject implements EntitlementSubject {
    private final Set<String> effectiveGroups;
    private final CachedPermissionData permissionData;

    LuckPermsEntitlementSubject(
            Set<String> effectiveGroups,
            CachedPermissionData permissionData
    ) {
        this.effectiveGroups = Set.copyOf(effectiveGroups);
        this.permissionData = Objects.requireNonNull(permissionData, "permissionData");
    }

    @Override
    public Set<String> effectiveGroups() {
        return this.effectiveGroups;
    }

    @Override
    public boolean hasPermission(String permission) {
        if (permission == null || permission.isBlank()) {
            return false;
        }
        return this.permissionData.checkPermission(permission).asBoolean();
    }
}

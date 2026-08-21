package dev.tabupgrade.cosmetic;

import dev.tabupgrade.luckperms.LuckPermsHook;
import dev.tabupgrade.privilege.EntitlementSubject;
import dev.tabupgrade.privilege.PlayerEntitlements;
import dev.tabupgrade.privilege.PrivilegeResolver;
import dev.tabupgrade.storage.CosmeticStorage;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/** Main-thread coordinator for untrusted stored choices and effective entitlements. */
public final class CosmeticService implements AutoCloseable {
    private final Plugin plugin;
    private final CosmeticRegistry registry;
    private final PrivilegeResolver resolver;
    private final CosmeticStorage storage;
    private final LuckPermsHook luckPerms;
    private final Map<UUID, PlayerCosmeticSelection> selections = new HashMap<>();
    private final Map<UUID, PlayerEntitlements> entitlements = new HashMap<>();
    private final Map<UUID, Boolean> operatorStates = new HashMap<>();
    private final Map<UUID, ResolvedTabStyle> debugStyles = new HashMap<>();

    public CosmeticService(Plugin plugin, CosmeticRegistry registry, PrivilegeResolver resolver,
                           CosmeticStorage storage, LuckPermsHook luckPerms) {
        this.plugin = plugin;
        this.registry = registry;
        this.resolver = resolver;
        this.storage = storage;
        this.luckPerms = luckPerms;
    }

    public void load(Player player) {
        try {
            Optional<PlayerCosmeticSelection> stored = storage.load(player.getUniqueId());
            Optional<PlayerCosmeticSelection> migrated = stored.map(
                    selection -> CosmeticSelectionMigration.migrate(selection, registry)
            );
            PlayerEntitlements available = resolver.resolve(subject(player));
            PlayerCosmeticSelection validated = resolver.resolveSelection(migrated, available);
            entitlements.put(player.getUniqueId(), available);
            operatorStates.put(player.getUniqueId(), player.isOp());
            selections.put(player.getUniqueId(), validated);
            if (stored.isEmpty() || !stored.get().equals(validated)) storage.save(player.getUniqueId(), validated);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE,
                    "Не удалось загрузить оформление QChat для " + player.getUniqueId(), exception);
            PlayerEntitlements available = resolver.resolve(subject(player));
            entitlements.put(player.getUniqueId(), available);
            operatorStates.put(player.getUniqueId(), player.isOp());
            selections.put(player.getUniqueId(), resolver.defaultSelection(available));
        }
    }

    public boolean refreshEntitlements(Player player) {
        if (!selections.containsKey(player.getUniqueId())) load(player);
        PlayerEntitlements available = resolver.resolve(subject(player));
        return applyEntitlements(player, available, true);
    }

    public boolean select(Player player, CosmeticType type, String id) {
        // The click is an authorization boundary. Re-read effective data even
        // when no LuckPerms event exists (for example Bukkit PermissionAttachment changes).
        refreshEntitlements(player);
        PlayerEntitlements available = entitlements(player);
        if (!registry.contains(type, id) || !available.isUnlocked(type, id)) return false;
        PlayerCosmeticSelection updated = selection(player).with(type, id);
        updated = resolver.validateSelection(updated, available);
        selections.put(player.getUniqueId(), updated);
        debugStyles.remove(player.getUniqueId());
        save(player, updated);
        return true;
    }

    public boolean setAnimationsEnabled(Player player, boolean enabled) {
        PlayerCosmeticSelection current = selection(player);
        if (current.animationsEnabled() == enabled) return false;
        PlayerCosmeticSelection updated = current.withAnimationsEnabled(enabled);
        selections.put(player.getUniqueId(), updated);
        save(player, updated);
        return true;
    }

    /** Admin-only caller validation is deliberately performed by the command layer. */
    public void setDebugStyle(Player player, String background, String prefix, String suffix) {
        debugStyles.put(player.getUniqueId(), new ResolvedTabStyle(
                registry.requireBackground(background),
                registry.requireModel(CosmeticType.PREFIX, prefix),
                registry.requireModel(CosmeticType.SUFFIX, suffix)
        ));
    }

    public void clearDebugStyle(Player player) { debugStyles.remove(player.getUniqueId()); }

    public ResolvedTabStyle style(Player player) {
        // This also detects an online /op or /deop transition. A downgrade
        // clears any temporary debug override before it can be rendered again.
        PlayerEntitlements available = entitlements(player);
        ResolvedTabStyle override = debugStyles.get(player.getUniqueId());
        if (override != null) return override;
        return resolver.resolveStyle(selection(player), available);
    }

    public PlayerCosmeticSelection selection(Player player) {
        if (!selections.containsKey(player.getUniqueId())) load(player);
        return selections.get(player.getUniqueId());
    }

    public PlayerEntitlements entitlements(Player player) {
        UUID uniqueId = player.getUniqueId();
        if (!entitlements.containsKey(uniqueId)) {
            load(player);
        } else if (operatorStates.getOrDefault(uniqueId, false) != player.isOp()) {
            refreshEntitlements(player);
        } else if (!luckPerms.isAvailable()) {
            // Bukkit does not expose an event for arbitrary PermissionAttachment
            // changes. Rebuild the cheap local snapshot during the normal render
            // pass so grants and revocations take effect without a reconnect.
            PlayerEntitlements available = resolver.resolve(subject(player));
            if (!available.equals(entitlements.get(uniqueId))) {
                applyEntitlements(player, available, true);
            }
        }
        return entitlements.get(uniqueId);
    }

    public CosmeticRegistry registry() { return registry; }

    public void unload(Player player) {
        UUID uuid = player.getUniqueId();
        selections.remove(uuid);
        entitlements.remove(uuid);
        operatorStates.remove(uuid);
        debugStyles.remove(uuid);
    }

    private EntitlementSubject subject(Player player) {
        EntitlementSubject permissions = luckPerms.isAvailable()
                ? luckPerms.subject(player)
                : new EntitlementSubject() {
            @Override public Set<String> effectiveGroups() { return Set.of("default"); }
            @Override public boolean hasPermission(String permission) { return player.hasPermission(permission); }
        };
        boolean operator = player.isOp();
        return new EntitlementSubject() {
            @Override public Set<String> effectiveGroups() { return permissions.effectiveGroups(); }
            @Override public boolean hasPermission(String permission) {
                return permissions.hasPermission(permission);
            }
            @Override public boolean hasAllCosmetics() { return operator; }
        };
    }

    private boolean applyEntitlements(Player player, PlayerEntitlements available, boolean clearDebugStyle) {
        UUID uniqueId = player.getUniqueId();
        PlayerEntitlements previous = entitlements.get(uniqueId);
        PlayerCosmeticSelection before = selections.get(uniqueId);
        if (before == null) {
            load(player);
            previous = entitlements.get(uniqueId);
            before = selections.get(uniqueId);
        }

        if (clearDebugStyle) {
            // Временный debugstyle не должен переживать изменение роли или прав.
            debugStyles.remove(uniqueId);
        }
        PlayerCosmeticSelection after = resolver.reconcileSelection(before, previous, available);
        entitlements.put(uniqueId, available);
        operatorStates.put(uniqueId, player.isOp());
        selections.put(uniqueId, after);
        if (!before.equals(after)) {
            save(player, after);
        }
        return !before.equals(after);
    }

    private void save(Player player, PlayerCosmeticSelection selection) {
        try {
            storage.save(player.getUniqueId(), selection);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE,
                    "Не удалось сохранить оформление QChat для " + player.getUniqueId(), exception);
        }
    }

    @Override public void close() {
        selections.clear();
        entitlements.clear();
        operatorStates.clear();
        debugStyles.clear();
        try { storage.close(); }
        catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Не удалось закрыть хранилище QChat", exception);
        }
    }
}

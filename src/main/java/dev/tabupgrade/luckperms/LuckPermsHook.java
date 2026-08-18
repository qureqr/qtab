package dev.tabupgrade.luckperms;

import dev.tabupgrade.privilege.EntitlementSubject;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Optional bridge between TABUpgrade's entitlement model and LuckPerms.
 *
 * <p>The factory always returns a usable instance. If LuckPerms is unavailable,
 * the returned no-op bridge denies all externally managed entitlements.</p>
 */
public interface LuckPermsHook extends AutoCloseable {

    /**
     * Connects to the LuckPerms service when it is available.
     *
     * <p>Both callbacks are invoked on the Bukkit main thread. Repeated events
     * received before the next tick are coalesced, and a pending global refresh
     * supersedes pending per-player refreshes.</p>
     *
     * @param plugin plugin which owns the subscriptions and scheduled work
     * @param refreshPlayer callback for a single affected player UUID
     * @param refreshAllOnline callback for a change which may affect many players
     * @return an active bridge, or a safe no-op bridge
     */
    static LuckPermsHook create(
            Plugin plugin,
            Consumer<UUID> refreshPlayer,
            Runnable refreshAllOnline
    ) {
        return LuckPermsHookFactory.create(plugin, refreshPlayer, refreshAllOnline);
    }

    /**
     * Returns whether this bridge is connected and has not been closed.
     */
    boolean isAvailable();

    /**
     * Creates an entitlement view using the player's current effective groups,
     * permissions, and active LuckPerms query options.
     */
    EntitlementSubject subject(Player player);

    /**
     * Closes event subscriptions and discards pending refreshes.
     */
    @Override
    void close();
}

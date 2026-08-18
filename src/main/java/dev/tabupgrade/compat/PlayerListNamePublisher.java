package dev.tabupgrade.compat;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Publishes QChat's complete player-list component through whichever plugin
 * currently owns tab-list name formatting.
 */
public interface PlayerListNamePublisher extends AutoCloseable {

    static PlayerListNamePublisher create(Plugin plugin) {
        return PlayerListNamePublisherFactory.create(plugin);
    }

    /**
     * Publishes a new component.
     *
     * @return {@code true} when the target accepted it, or {@code false} when
     *         TAB is still loading the player and the operation must be retried
     */
    boolean publish(Player player, Component component);

    /**
     * Checks that a previously published value still owns the output. This is
     * used to recover automatically after a TAB reload.
     */
    boolean ensure(Player player);

    /** Removes per-player state after disconnect. */
    void forget(Player player);

    /** Human-readable backend state for {@code /qchat debug}. */
    String debugState(Player player);

    @Override
    void close();
}

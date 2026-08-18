package dev.tabupgrade.luckperms;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;

final class LuckPermsHookFactory {
    private static final String LUCKPERMS_PLUGIN_NAME = "LuckPerms";

    private LuckPermsHookFactory() {
    }

    static LuckPermsHook create(
            Plugin plugin,
            Consumer<UUID> refreshPlayer,
            Runnable refreshAllOnline
    ) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(refreshPlayer, "refreshPlayer");
        Objects.requireNonNull(refreshAllOnline, "refreshAllOnline");

        if (!Bukkit.getPluginManager().isPluginEnabled(LUCKPERMS_PLUGIN_NAME)) {
            return NoOpLuckPermsHook.INSTANCE;
        }

        try {
            return ActiveLuckPermsHook.create(plugin, refreshPlayer, refreshAllOnline);
        } catch (LinkageError | RuntimeException exception) {
            plugin.getLogger().log(
                    Level.WARNING,
                    "LuckPerms установлен, но интеграцию с его API запустить не удалось; "
                            + "косметика, выдаваемая через LuckPerms, останется заблокированной.",
                    exception
            );
            return NoOpLuckPermsHook.INSTANCE;
        }
    }
}

package dev.tabupgrade.compat;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.logging.Level;

final class PlayerListNamePublisherFactory {
    private static final String TAB_PLUGIN_NAME = "TAB";

    private PlayerListNamePublisherFactory() {
    }

    static PlayerListNamePublisher create(Plugin plugin) {
        Objects.requireNonNull(plugin, "plugin");
        if (!Bukkit.getPluginManager().isPluginEnabled(TAB_PLUGIN_NAME)) {
            return BukkitPlayerListNamePublisher.withoutTab();
        }

        try {
            PlayerListNamePublisher publisher = new NeznamyTabPlayerListNamePublisher(plugin);
            plugin.getLogger().info(
                    "Обнаружен NEZNAMY/TAB: имена игроков QChat будут выводиться через TAB API."
            );
            return publisher;
        } catch (LinkageError | RuntimeException exception) {
            plugin.getLogger().log(
                    Level.WARNING,
                    "TAB включён, но интеграцию с его API запустить не удалось. "
                            + "TAB может блокировать резервный вывод Paper playerListName. "
                            + "Установите TAB 6.1.2 или отключите в нём tablist-name-formatting.",
                    exception
            );
            return BukkitPlayerListNamePublisher.failedTabBridge();
        }
    }
}

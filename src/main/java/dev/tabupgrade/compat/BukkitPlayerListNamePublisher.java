package dev.tabupgrade.compat;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class BukkitPlayerListNamePublisher implements PlayerListNamePublisher {
    private final String debugState;
    private final Map<UUID, OriginalName> originalNames = new ConcurrentHashMap<>();
    private final Map<UUID, Component> publishedNames = new ConcurrentHashMap<>();

    private BukkitPlayerListNamePublisher(String debugState) {
        this.debugState = debugState;
    }

    static PlayerListNamePublisher withoutTab() {
        return new BukkitPlayerListNamePublisher("Bukkit (NEZNAMY/TAB не установлен)");
    }

    static PlayerListNamePublisher failedTabBridge() {
        return new BukkitPlayerListNamePublisher("Bukkit (не удалось запустить интеграцию с TAB API)");
    }

    @Override
    public boolean publish(Player player, Component component) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(component, "component");
        UUID uniqueId = player.getUniqueId();
        this.originalNames.putIfAbsent(uniqueId, new OriginalName(player.playerListName()));
        this.publishedNames.put(uniqueId, component);
        player.playerListName(component);
        return true;
    }

    @Override
    public boolean ensure(Player player) {
        Objects.requireNonNull(player, "player");
        Component published = this.publishedNames.get(player.getUniqueId());
        if (published != null && !published.equals(player.playerListName())) {
            player.playerListName(published);
        }
        return true;
    }

    @Override
    public void forget(Player player) {
        Objects.requireNonNull(player, "player");
        UUID uniqueId = player.getUniqueId();
        this.originalNames.remove(uniqueId);
        this.publishedNames.remove(uniqueId);
    }

    @Override
    public String debugState(Player player) {
        Objects.requireNonNull(player, "player");
        return this.debugState;
    }

    @Override
    public void close() {
        for (Map.Entry<UUID, OriginalName> entry : this.originalNames.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Component published = this.publishedNames.get(entry.getKey());
            if (player != null && Objects.equals(player.playerListName(), published)) {
                player.playerListName(entry.getValue().component());
            }
        }
        this.originalNames.clear();
        this.publishedNames.clear();
    }

    private record OriginalName(Component component) {
    }
}

package dev.qchat.resourcepack;

import dev.qchat.config.ResourcePackConfig;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ResourcePackManager implements Listener {
    private final ResourcePackConfig config;
    private final Set<UUID> loaded;
    private final Plugin plugin;
    private final ResourcePackRequest request;

    public ResourcePackManager(Plugin plugin, ResourcePackConfig config) {
        this(plugin, config, Set.of());
    }

    public ResourcePackManager(Plugin plugin, ResourcePackConfig config, Set<UUID> initiallyLoaded) {
        this.plugin = plugin;
        this.config = Objects.requireNonNull(config, "config");
        this.loaded = ConcurrentHashMap.newKeySet();
        this.loaded.addAll(Objects.requireNonNull(initiallyLoaded, "initiallyLoaded"));
        this.request = createRequest(config);
    }

    private ResourcePackRequest createRequest(ResourcePackConfig config) {
        if (!config.enabled()) return null;
        if (!config.sha1().matches("[0-9a-fA-F]{40}")) {
            throw new IllegalArgumentException(
                    "resource-pack.sha1 должен содержать ровно 40 шестнадцатеричных символов");
        }
        ResourcePackInfo info = ResourcePackInfo.resourcePackInfo()
                .id(config.id())
                .uri(config.uri())
                .hash(config.sha1().toLowerCase())
                .build();
        return ResourcePackRequest.resourcePackRequest()
                .packs(info)
                .required(config.required())
                .prompt(MiniMessage.miniMessage().deserialize(config.prompt()))
                .build();
    }

    public void send(Player player) {
        if (request != null) {
            loaded.remove(player.getUniqueId());
            player.sendResourcePacks(request);
            return;
        }

        // A pack configured in server.properties is handled during Minecraft's
        // configuration phase, before PlayerJoinEvent. Paper keeps the final
        // response on Player, but does not replay PlayerResourcePackStatusEvent
        // after Bukkit plugins can see the joined player.
        synchronizeExternalStatus(player);
    }

    private void synchronizeExternalStatus(Player player) {
        // Generic Player status may describe another plugin's pack.
        if (loaded.contains(player.getUniqueId())) return;
        var serverPack = plugin.getServer().getServerResourcePack();
        if (serverPack != null && config.matchesId(serverPack.getId()) && player.hasResourcePack()) {
            loaded.add(player.getUniqueId());
        }
    }

    @EventHandler
    public void status(PlayerResourcePackStatusEvent event) {
        if (!config.matchesId(event.getID())) return;
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> loaded.add(event.getPlayer().getUniqueId());
            case DECLINED, FAILED_DOWNLOAD, DISCARDED, INVALID_URL, FAILED_RELOAD ->
                    loaded.remove(event.getPlayer().getUniqueId());
            default -> { }
        }
    }

    public boolean canRender(Player player) {
        return canRender(player.getUniqueId());
    }

    /** Paper and TAB publish one list name to every viewer. Only expose glyphs when all can read them. */
    public boolean canRenderToAll(Iterable<? extends Player> viewers) {
        for (Player viewer : viewers) {
            if (!canRender(viewer)) return false;
        }
        return true;
    }

    /** Thread-safe lookup used by Paper's asynchronous per-viewer chat renderer. */
    public boolean canRender(UUID playerId) {
        // `enabled=false` may mean the pack is delivered by server.properties. In either delivery
        // mode PUA glyphs are safe only after the client has confirmed a successful load.
        return loaded.contains(playerId);
    }

    public String debugState(Player player) {
        return "источник=" + (config.enabled() ? "плагин" : "server.properties")
                + ", ожидаемый-id=" + config.id()
                + ", статус-клиента=" + localizedStatus(player.getResourcePackStatus())
                + ", графика=" + (canRender(player) ? "включена" : "выключена");
    }

    private static String localizedStatus(PlayerResourcePackStatusEvent.Status status) {
        if (status == null) return "нет";
        return switch (status) {
            case ACCEPTED -> "принят";
            case DOWNLOADED -> "скачан";
            case SUCCESSFULLY_LOADED -> "успешно загружен";
            case DECLINED -> "отклонён";
            case FAILED_DOWNLOAD -> "ошибка скачивания";
            case INVALID_URL -> "неверный URL";
            case FAILED_RELOAD -> "ошибка перезагрузки";
            case DISCARDED -> "отброшен";
        };
    }

    public void forget(Player player) {
        loaded.remove(player.getUniqueId());
    }

    public Set<UUID> loadedPlayers() {
        return Set.copyOf(loaded);
    }
}

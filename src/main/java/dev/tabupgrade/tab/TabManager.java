package dev.tabupgrade.tab;

import dev.tabupgrade.compat.PlayerListNamePublisher;
import dev.tabupgrade.cosmetic.CosmeticService;
import dev.tabupgrade.cosmetic.CosmeticType;
import dev.tabupgrade.cosmetic.ResolvedTabStyle;
import dev.tabupgrade.resourcepack.ResourcePackManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class TabManager implements Listener, AutoCloseable {
    private final Plugin plugin;
    private final CosmeticService cosmetics;
    private final ResourcePackManager packs;
    private final PlayerListNamePublisher playerListNames;
    private final TabRenderer renderer;
    private final long updatePeriod;
    private final Map<UUID, String> fingerprints = new HashMap<>();
    private BukkitTask task;
    private boolean closed;

    public TabManager(Plugin plugin, CosmeticService cosmetics, ResourcePackManager packs,
                      PlayerListNamePublisher playerListNames, TabRenderer renderer, long updatePeriod) {
        this.plugin = plugin;
        this.cosmetics = cosmetics;
        this.packs = packs;
        this.playerListNames = playerListNames;
        this.renderer = renderer;
        this.updatePeriod = updatePeriod;
    }

    public void start() {
        if (closed) return;
        for (Player player : Bukkit.getOnlinePlayers()) initialize(player);
        task = Bukkit.getScheduler().runTaskTimer(plugin,
                () -> {
                    if (!closed) Bukkit.getOnlinePlayers().forEach(player -> render(player, false));
                },
                updatePeriod, updatePeriod);
    }

    private void initialize(Player player) {
        if (closed || !player.isOnline()) return;
        cosmetics.load(player);
        packs.send(player);
        render(player, true);
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        if (closed) return;
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!closed) initialize(player);
        });
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        if (closed) return;
        fingerprints.remove(event.getPlayer().getUniqueId());
        playerListNames.forget(event.getPlayer());
        cosmetics.unload(event.getPlayer());
        packs.forget(event.getPlayer());
    }

    @EventHandler
    public void pack(PlayerResourcePackStatusEvent event) {
        if (closed) return;
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!closed) render(player, true);
        });
    }

    public void render(Player player, boolean force) {
        if (closed || !player.isOnline()) return;
        ResolvedTabStyle style = cosmetics.style(player);
        boolean graphical = packs.canRender(player);
        String fingerprint = player.getName() + '|' + style.selection() + '|' + graphical;
        if (!force && fingerprint.equals(fingerprints.get(player.getUniqueId()))) {
            if (!playerListNames.ensure(player)) {
                fingerprints.remove(player.getUniqueId());
            }
            return;
        }
        Component component = graphical
                ? renderer.render(player.getName(), style)
                : renderer.fallback(player.getName(), style);
        if (playerListNames.publish(player, component)) {
            fingerprints.put(player.getUniqueId(), fingerprint);
        } else {
            // TAB loads players asynchronously. Keeping the fingerprint empty
            // makes the periodic renderer retry until PlayerLoadEvent completes.
            fingerprints.remove(player.getUniqueId());
        }
    }

    public void refreshEntitlements(Player player) {
        if (closed || !player.isOnline()) return;
        cosmetics.refreshEntitlements(player);
        render(player, true);
    }

    public void refreshEntitlements(UUID uuid) {
        if (closed) return;
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) refreshEntitlements(player);
    }

    public void refreshAllEntitlements() {
        if (closed) return;
        Bukkit.getOnlinePlayers().forEach(this::refreshEntitlements);
    }

    public void refreshAll() {
        if (closed) return;
        Bukkit.getOnlinePlayers().forEach(player -> render(player, true));
    }

    public boolean select(Player player, CosmeticType type, String id) {
        return select(player, player, type, id);
    }

    public boolean select(Player viewer, Player target, CosmeticType type, String id) {
        if (closed || !viewer.isOnline() || !target.isOnline() || !canEdit(viewer, target)) return false;
        boolean selected = cosmetics.select(target, type, id);
        if (selected) render(target, true);
        return selected;
    }

    private static boolean canEdit(Player viewer, Player target) {
        if (viewer.isOp()) return true;
        return viewer.getUniqueId().equals(target.getUniqueId())
                ? viewer.hasPermission("qchat.use")
                : viewer.hasPermission("qchat.admin");
    }

    public void debugStyle(Player player, String background, String prefix, String suffix) {
        if (closed || !player.isOnline()) return;
        cosmetics.setDebugStyle(player, background, prefix, suffix);
        render(player, true);
    }

    public RenderDebug debug(Player player) {
        if (closed) throw new IllegalStateException("TabManager is closed");
        ResolvedTabStyle style = cosmetics.style(player);
        String privilege = cosmetics.entitlements(player).highestPrivilege()
                .map(value -> value.id()).orElse("none");
        return new RenderDebug(
                player.getName(), privilege, packs.debugState(player),
                playerListNames.debugState(player), style,
                renderer.layout(player.getName(), style)
        );
    }

    public CosmeticService cosmetics() {
        if (closed) throw new IllegalStateException("TabManager is closed");
        return cosmetics;
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        if (task != null) {
            task.cancel();
            task = null;
        }
        fingerprints.clear();
    }
}

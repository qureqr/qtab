package dev.qchat.tab;

import dev.qchat.animation.GlitchAnimationManager;
import dev.qchat.animation.GlitchAnimationFrames;
import dev.qchat.animation.GlitchAnimationSnapshot;
import dev.qchat.chat.ChatManager;
import dev.qchat.compat.PlayerListNamePublisher;
import dev.qchat.cosmetic.CosmeticService;
import dev.qchat.cosmetic.CosmeticType;
import dev.qchat.cosmetic.ResolvedTabStyle;
import dev.qchat.resourcepack.ResourcePackManager;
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
    private final ChatManager chat;
    private final GlitchAnimationManager animations;
    private final long updatePeriod;
    private final Map<UUID, String> fingerprints = new HashMap<>();
    private BukkitTask task;
    private boolean closed;
    private boolean tabGraphicsAvailable;

    public TabManager(Plugin plugin, CosmeticService cosmetics, ResourcePackManager packs,
                      PlayerListNamePublisher playerListNames, TabRenderer renderer,
                      ChatManager chat, long updatePeriod) {
        this(plugin, cosmetics, packs, playerListNames, renderer, updatePeriod,
                new GlitchAnimationManager(), chat);
    }

    TabManager(Plugin plugin, CosmeticService cosmetics, ResourcePackManager packs,
               PlayerListNamePublisher playerListNames, TabRenderer renderer, long updatePeriod,
               GlitchAnimationManager animations, ChatManager chat) {
        this.plugin = plugin;
        this.cosmetics = cosmetics;
        this.packs = packs;
        this.playerListNames = playerListNames;
        this.renderer = renderer;
        this.chat = chat;
        this.updatePeriod = updatePeriod;
        this.animations = animations;
    }

    public void start() {
        if (closed) return;
        for (Player player : Bukkit.getOnlinePlayers()) initialize(player);
        task = Bukkit.getScheduler().runTaskTimer(plugin,
                () -> renderOnline(false),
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
        refreshAll();
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!closed) initialize(player);
        });
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) {
        if (closed) return;
        UUID uuid = event.getPlayer().getUniqueId();
        fingerprints.remove(uuid);
        animations.forget(uuid);
        chat.forget(uuid);
        playerListNames.forget(event.getPlayer());
        cosmetics.unload(event.getPlayer());
        packs.forget(event.getPlayer());
        Bukkit.getScheduler().runTask(plugin, this::refreshAll);
    }

    @EventHandler
    public void pack(PlayerResourcePackStatusEvent event) {
        if (closed) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!closed) refreshAll();
        });
    }

    public void render(Player player, boolean force) {
        if (closed || !player.isOnline()) return;
        boolean graphical = packs.canRenderToAll(Bukkit.getOnlinePlayers());
        if (graphical != tabGraphicsAvailable) {
            renderOnline(true);
        } else {
            renderOne(player, force);
        }
    }

    private void renderOnline(boolean force) {
        if (closed) return;
        var online = Bukkit.getOnlinePlayers();
        boolean graphical = packs.canRenderToAll(online);
        boolean changed = graphical != tabGraphicsAvailable;
        tabGraphicsAvailable = graphical;
        online.forEach(player -> renderOne(player, force || changed));
    }

    private void renderOne(Player player, boolean force) {
        if (closed || !player.isOnline()) return;
        ResolvedTabStyle style = cosmetics.style(player);
        boolean graphical = tabGraphicsAvailable;
        // Every animated texture is now driven exclusively by the client's GameTime.
        // Keeping the component static is what lets old chat messages animate forever.
        animations.forget(player.getUniqueId());
        chat.update(player, style, GlitchAnimationFrames.staticFrames());
        String fingerprint = player.getName() + '|' + style.selection() + '|' + graphical;
        if (!force && fingerprint.equals(fingerprints.get(player.getUniqueId()))) {
            if (!playerListNames.ensure(player)) {
                fingerprints.remove(player.getUniqueId());
            }
            return;
        }
        Component component = graphical
                ? renderGraphical(player, style)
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
        Bukkit.getOnlinePlayers().forEach(cosmetics::refreshEntitlements);
        refreshAll();
    }

    public void refreshAll() {
        renderOnline(true);
    }

    public boolean select(Player player, CosmeticType type, String id) {
        return select(player, player, type, id);
    }

    public boolean select(Player viewer, Player target, CosmeticType type, String id) {
        if (closed || !viewer.isOnline() || !target.isOnline() || !canEdit(viewer, target)) return false;
        boolean selected = cosmetics.select(target, type, id);
        if (selected) {
            render(target, true);
        }
        return selected;
    }

    public boolean animationsEnabled(Player player) {
        return !closed && player.isOnline() && cosmetics.selection(player).animationsEnabled();
    }

    public void setAnimationsEnabled(Player player, boolean enabled) {
        if (closed || !player.isOnline()) return;
        cosmetics.setAnimationsEnabled(player, enabled);
        render(player, true);
    }

    public GlitchAnimationSnapshot animationSnapshot(Player player) {
        return animations.snapshot(player.getUniqueId());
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
                playerListNames.debugState(player) + "; графика TAB="
                        + (tabGraphicsAvailable ? "включена" : "ожидание ресурспака у всех игроков"),
                chat.debugState(player), style,
                renderer.layout(player.getName(), style),
                cosmetics.selection(player).animationsEnabled(),
                animations.snapshot(player.getUniqueId()), 0L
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
        animations.clear();
    }

    private Component renderGraphical(Player player, ResolvedTabStyle style) {
        return renderer.render(player.getName(), style);
    }
}

package dev.tabupgrade.tab;

import dev.tabupgrade.animation.GlitchAnimationManager;
import dev.tabupgrade.animation.GlitchAnimationSnapshot;
import dev.tabupgrade.chat.ChatManager;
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
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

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
    private final Map<UUID, CachedRender> cachedRenders = new HashMap<>();
    private final Set<UUID> animationFailures = new HashSet<>();
    private BukkitTask task;
    private BukkitTask animationTask;
    private long animationTick;
    private boolean closed;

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
                () -> {
                    if (!closed) Bukkit.getOnlinePlayers().forEach(player -> render(player, false));
                },
                updatePeriod, updatePeriod);
        animationTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickAnimations, 1L, 1L);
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
        UUID uuid = event.getPlayer().getUniqueId();
        fingerprints.remove(uuid);
        cachedRenders.remove(uuid);
        animationFailures.remove(uuid);
        animations.forget(uuid);
        chat.forget(uuid);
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
        chat.update(player, style);
        boolean graphical = packs.canRender(player);
        boolean animationsEnabled = graphical && cosmetics.selection(player).animationsEnabled()
                && !animationFailures.contains(player.getUniqueId());
        animations.sync(player.getUniqueId(), style, animationsEnabled, animationTick);
        cachedRenders.put(player.getUniqueId(), new CachedRender(style, graphical));
        String fingerprint = player.getName() + '|' + style.selection() + '|' + graphical
                + '|' + animationsEnabled;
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
        if (selected) {
            animationFailures.remove(target.getUniqueId());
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
        if (enabled) animationFailures.remove(player.getUniqueId());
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
        animationFailures.remove(player.getUniqueId());
        render(player, true);
    }

    public RenderDebug debug(Player player) {
        if (closed) throw new IllegalStateException("TabManager is closed");
        ResolvedTabStyle style = cosmetics.style(player);
        String privilege = cosmetics.entitlements(player).highestPrivilege()
                .map(value -> value.id()).orElse("none");
        return new RenderDebug(
                player.getName(), privilege, packs.debugState(player),
                playerListNames.debugState(player), chat.debugState(player), style,
                renderer.layout(player.getName(), style),
                cosmetics.selection(player).animationsEnabled(),
                animations.snapshot(player.getUniqueId()), animationTick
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
        if (animationTask != null) {
            animationTask.cancel();
            animationTask = null;
        }
        fingerprints.clear();
        cachedRenders.clear();
        animationFailures.clear();
        animations.clear();
    }

    private void tickAnimations() {
        if (closed) return;
        animationTick++;
        for (UUID uuid : animations.advance(animationTick)) {
            Player player = Bukkit.getPlayer(uuid);
            CachedRender cached = cachedRenders.get(uuid);
            if (player == null || !player.isOnline() || cached == null || !cached.graphical()) continue;
            Component component = renderGraphical(player, cached.style());
            if (!playerListNames.publish(player, component)) fingerprints.remove(uuid);
        }
    }

    private Component renderGraphical(Player player, ResolvedTabStyle style) {
        try {
            return renderer.render(player.getName(), style, animations.frames(player.getUniqueId()));
        } catch (RuntimeException exception) {
            UUID uuid = player.getUniqueId();
            animations.forget(uuid);
            if (animationFailures.add(uuid)) {
                plugin.getLogger().log(Level.WARNING,
                        "QChat: glitch animation failed for " + player.getName()
                                + "; using static idle glyphs until the next reload.", exception);
            }
            return renderer.render(player.getName(), style);
        }
    }

    private record CachedRender(ResolvedTabStyle style, boolean graphical) { }
}

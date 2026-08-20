package dev.tabupgrade;

import dev.tabupgrade.animation.GlitchFrameRegistry;
import dev.tabupgrade.badge.BackgroundBuilder;
import dev.tabupgrade.chat.ChatManager;
import dev.tabupgrade.command.QChatCommand;
import dev.tabupgrade.compat.PlayerListNamePublisher;
import dev.tabupgrade.config.ConfigManager;
import dev.tabupgrade.cosmetic.CosmeticService;
import dev.tabupgrade.font.MinecraftFontMetrics;
import dev.tabupgrade.gui.QChatGuiController;
import dev.tabupgrade.gui.QChatGuiView;
import dev.tabupgrade.luckperms.LuckPermsHook;
import dev.tabupgrade.privilege.PrivilegeResolver;
import dev.tabupgrade.resourcepack.ResourcePackManager;
import dev.tabupgrade.storage.YamlCosmeticStorage;
import dev.tabupgrade.tab.TabManager;
import dev.tabupgrade.tab.TabRenderer;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class TabUpgradePlugin extends JavaPlugin {
    private ConfigManager configuration;
    private ResourcePackManager packs;
    private PlayerListNamePublisher playerListNames;
    private LuckPermsHook luckPerms;
    private CosmeticService cosmetics;
    private TabManager tabs;
    private ChatManager chat;
    private QChatGuiController gui;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ConfigManager initialConfiguration = new ConfigManager(this);
        playerListNames = PlayerListNamePublisher.create(this);
        startServices(initialConfiguration, Set.of());
        QChatCommand command = new QChatCommand(this);
        Objects.requireNonNull(getCommand("qchat")).setExecutor(command);
        getCommand("qchat").setTabCompleter(command);
        Objects.requireNonNull(getCommand("customtab")).setExecutor(command);
        getCommand("customtab").setTabCompleter(command);
        getLogger().info("QChat включён для Paper 1.21.11 (LuckPerms: "
                + (luckPerms.isAvailable() ? "подключён" : "используются права Bukkit") + ")");
    }

    private void startServices(ConfigManager nextConfiguration, Set<UUID> loadedExternalPacks) {
        configuration = Objects.requireNonNull(nextConfiguration, "nextConfiguration");
        Set<UUID> initialPackState = configuration.resourcePack().enabled()
                ? Set.of()
                : Set.copyOf(loadedExternalPacks);
        packs = new ResourcePackManager(this, configuration.resourcePack(), initialPackState);
        luckPerms = LuckPermsHook.create(this, this::luckPermsPlayerChanged, this::luckPermsGroupsChanged);
        PrivilegeResolver resolver = new PrivilegeResolver(configuration.cosmetics(), configuration.privileges());
        cosmetics = new CosmeticService(
                this, configuration.cosmetics(), resolver,
                new YamlCosmeticStorage(getDataFolder().toPath().resolve("players.yml")), luckPerms
        );
        TabRenderer renderer = new TabRenderer(
                new MinecraftFontMetrics(), new BackgroundBuilder(configuration.spaces()), configuration.spaces(),
                new GlitchFrameRegistry(getLogger())
        );
        chat = new ChatManager(this, configuration.chat(), renderer, packs);
        tabs = new TabManager(
                this, cosmetics, packs, playerListNames, renderer, chat, configuration.updatePeriod()
        );
        gui = new QChatGuiController(
                this,
                player -> {
                    // Entitlements are read first so an online /op or /deop transition
                    // can reconcile the cached selection before the GUI snapshots it.
                    var available = cosmetics.entitlements(player);
                    return new QChatGuiView(configuration.cosmetics(), cosmetics.selection(player),
                            available, configuration.gui().showLockedCosmetics());
                },
                tabs::select
        );
        getServer().getPluginManager().registerEvents(packs, this);
        getServer().getPluginManager().registerEvents(tabs, this);
        getServer().getPluginManager().registerEvents(chat, this);
        gui.registerListeners();
        tabs.start();
    }

    public void reloadPlugin() {
        Set<UUID> loadedExternalPacks = packs == null ? Set.of() : packs.loadedPlayers();
        var previousPack = configuration == null ? null : configuration.resourcePack();
        reloadConfig();
        // Parse and cross-validate every YAML before touching the currently working listeners/tasks.
        ConfigManager replacement = new ConfigManager(this);
        var nextPack = replacement.resourcePack();
        if (previousPack == null
                || !previousPack.id().equals(nextPack.id())
                || !previousPack.sha1().equalsIgnoreCase(nextPack.sha1())) {
            loadedExternalPacks = Set.of();
        }
        stopServices(false);
        startServices(replacement, loadedExternalPacks);
    }

    private void luckPermsPlayerChanged(UUID uuid) {
        refreshOnlinePlayer(uuid);
    }

    private void luckPermsGroupsChanged() {
        refreshAllOnlinePlayers();
    }

    private void stopServices(boolean closePlayerListNames) {
        if (gui != null) gui.close();
        if (tabs != null) tabs.close();
        if (chat != null) chat.close();
        if (tabs != null) HandlerList.unregisterAll(tabs);
        if (chat != null) HandlerList.unregisterAll(chat);
        if (packs != null) HandlerList.unregisterAll(packs);
        if (closePlayerListNames && playerListNames != null) playerListNames.close();
        if (cosmetics != null) cosmetics.close();
        if (luckPerms != null) luckPerms.close();
    }

    @Override
    public void onDisable() {
        stopServices(true);
    }

    public TabManager tabManager() { return tabs; }
    public QChatGuiController gui() { return gui; }
    public ConfigManager configuration() { return configuration; }

    public void refreshOnlinePlayer(UUID uuid) {
        var player = Bukkit.getPlayer(uuid);
        if (player == null) return;
        if (tabs != null) tabs.refreshEntitlements(player);
        if (gui != null) gui.refresh(player);
    }

    public void refreshAllOnlinePlayers() {
        Bukkit.getOnlinePlayers().forEach(player -> refreshOnlinePlayer(player.getUniqueId()));
    }
}

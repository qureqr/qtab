package dev.qchat;

import dev.qchat.animation.GlitchFrameRegistry;
import dev.qchat.badge.BackgroundBuilder;
import dev.qchat.chat.ChatManager;
import dev.qchat.command.QChatCommand;
import dev.qchat.compat.PlayerListNamePublisher;
import dev.qchat.config.ConfigManager;
import dev.qchat.cosmetic.CosmeticService;
import dev.qchat.font.MinecraftFontMetrics;
import dev.qchat.gui.QChatGuiController;
import dev.qchat.gui.QChatGuiView;
import dev.qchat.luckperms.LuckPermsHook;
import dev.qchat.privilege.PrivilegeResolver;
import dev.qchat.resourcepack.ResourcePackManager;
import dev.qchat.storage.AsyncCosmeticStorage;
import dev.qchat.migration.LegacyDataMigration;
import dev.qchat.tab.TabManager;
import dev.qchat.tab.TabRenderer;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.io.IOException;
import java.util.logging.Level;

public final class QChatPlugin extends JavaPlugin {
    private ConfigManager configuration;
    private ResourcePackManager packs;
    private PlayerListNamePublisher playerListNames;
    private LuckPermsHook luckPerms;
    private CosmeticService cosmetics;
    private TabManager tabs;
    private ChatManager chat;
    private QChatGuiController gui;
    private AsyncCosmeticStorage storage;

    @Override
    public void onEnable() {
        try {
            LegacyDataMigration.requireSinglePlugin(getServer().getPluginManager());
            if (LegacyDataMigration.migrate(getDataFolder().toPath())) {
                getLogger().info("Настройки и выбор игроков перенесены в QChat. Исходные файлы сохранены.");
            }
            ConfigManager initialConfiguration = new ConfigManager(this);
            storage = AsyncCosmeticStorage.open(getDataFolder().toPath().resolve("players.yml"),
                    error -> getLogger().log(Level.SEVERE, "Не удалось записать players.yml; запись будет повторена", error));
            playerListNames = PlayerListNamePublisher.create(this);
            startServices(initialConfiguration, Set.of());
        } catch (IOException | RuntimeException exception) {
            getLogger().log(Level.SEVERE, "QChat не запущен: " + exception.getMessage(), exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        QChatCommand command = new QChatCommand(this);
        Objects.requireNonNull(getCommand("qchat")).setExecutor(command);
        getCommand("qchat").setTabCompleter(command);
        getLogger().info("QChat включён (Paper " + getServer().getMinecraftVersion() + ", LuckPerms: "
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
                storage, luckPerms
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
        // Parse and cross-validate every YAML before touching the currently working listeners/tasks.
        ConfigManager replacement = new ConfigManager(this);
        var nextPack = replacement.resourcePack();
        if (previousPack == null
                || !previousPack.id().equals(nextPack.id())
                || !previousPack.sha1().equalsIgnoreCase(nextPack.sha1())) {
            loadedExternalPacks = Set.of();
        }
        ConfigManager previous = configuration;
        Set<UUID> previousLoaded = packs == null ? Set.of() : packs.loadedPlayers();
        stopServices(false);
        try {
            startServices(replacement, loadedExternalPacks);
        } catch (RuntimeException failure) {
            stopServices(false);
            try {
                startServices(previous, previousLoaded);
            } catch (RuntimeException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
                getServer().getPluginManager().disablePlugin(this);
            }
            throw failure;
        }
    }

    private void luckPermsPlayerChanged(UUID uuid) {
        refreshOnlinePlayer(uuid);
    }

    private void luckPermsGroupsChanged() {
        refreshAllOnlinePlayers();
    }

    private void stopServices(boolean closePlayerListNames) {
        if (gui != null) safelyClose("GUI", gui::close);
        if (tabs != null) safelyClose("TAB", tabs::close);
        if (chat != null) safelyClose("чат", chat::close);
        if (tabs != null) HandlerList.unregisterAll(tabs);
        if (chat != null) HandlerList.unregisterAll(chat);
        if (packs != null) HandlerList.unregisterAll(packs);
        if (closePlayerListNames && playerListNames != null) safelyClose("вывод имён", playerListNames::close);
        if (cosmetics != null) safelyClose("косметика", cosmetics::close);
        if (luckPerms != null) safelyClose("LuckPerms", luckPerms::close);
        gui = null;
        tabs = null;
        chat = null;
        packs = null;
        cosmetics = null;
        luckPerms = null;
    }

    @Override
    public void onDisable() {
        stopServices(true);
        if (storage != null) {
            try {
                storage.close();
            } catch (IOException exception) {
                getLogger().log(Level.SEVERE, "Не удалось завершить запись players.yml", exception);
            }
            storage = null;
        }
    }

    private void safelyClose(String service, Runnable close) {
        try {
            close.run();
        } catch (RuntimeException exception) {
            getLogger().log(Level.WARNING, "Ошибка остановки сервиса: " + service, exception);
        }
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

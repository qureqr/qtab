package dev.tabupgrade.command;

import dev.tabupgrade.TabUpgradePlugin;
import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.CosmeticType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.stream.Stream;

public final class QChatCommand implements CommandExecutor, TabCompleter {
    private static final List<String> ADMIN_SUBCOMMANDS =
            List.of("reload", "refresh", "debug", "debugstyle");
    private static final List<String> ANIMATION_VALUES = List.of("on", "off");

    private final TabUpgradePlugin plugin;

    public QChatCommand(TabUpgradePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            String[] args
    ) {
        boolean qchatCommand = command.getName().equalsIgnoreCase("qchat");
        if (qchatCommand && args.length == 0) {
            return openOwnMenu(sender);
        }
        if (qchatCommand && args.length >= 1 && args[0].equalsIgnoreCase("animations")) {
            return animations(sender, args);
        }
        if (qchatCommand && args.length == 1 && !isAdminSubcommand(args[0])) {
            return openTargetMenu(sender, args[0]);
        }

        if (!hasPermission(sender, "qchat.admin")) {
            error(sender, "Недостаточно прав: qchat.admin");
            return true;
        }
        if (args.length == 0) {
            return usage(sender);
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> reload(sender, args);
            case "refresh" -> refresh(sender, args);
            case "debug" -> debug(sender, args);
            case "debugstyle" -> debugStyle(sender, args);
            default -> {
                return usage(sender);
            }
        }
        return true;
    }

    private boolean openOwnMenu(CommandSender sender) {
        if (!hasPermission(sender, "qchat.use")) {
            error(sender, "Недостаточно прав: qchat.use");
            return true;
        }
        if (!(sender instanceof Player player)) {
            error(sender, "Меню доступно только игроку.");
            return true;
        }
        this.plugin.gui().open(player);
        return true;
    }

    private boolean openTargetMenu(CommandSender sender, String targetName) {
        if (!hasPermission(sender, "qchat.admin")) {
            error(sender, "Для изменения оформления другого игрока требуется право qchat.admin.");
            return true;
        }
        if (!(sender instanceof Player viewer)) {
            error(sender, "Открыть меню другого игрока можно только из игры.");
            return true;
        }
        Player target = findOnlinePlayer(targetName);
        if (target == null) {
            return missingPlayer(sender);
        }
        this.plugin.gui().open(viewer, target);
        return true;
    }

    private void reload(CommandSender sender, String[] args) {
        if (args.length != 1) {
            usage(sender);
            return;
        }
        try {
            this.plugin.reloadPlugin();
            success(sender, "Конфигурация, привилегии и косметика QChat перезагружены.");
        } catch (RuntimeException exception) {
            this.plugin.getLogger().log(Level.SEVERE, "Не удалось перезагрузить QChat", exception);
            error(sender, "Перезагрузка отклонена: проверьте YAML-файлы и консоль сервера.");
        }
    }

    private void refresh(CommandSender sender, String[] args) {
        if (args.length > 2) {
            usage(sender);
            return;
        }
        if (args.length == 1) {
            this.plugin.refreshAllOnlinePlayers();
            success(sender, "TAB и права косметики обновлены для всех игроков.");
            return;
        }
        Player target = findOnlinePlayer(args[1]);
        if (target == null) {
            missingPlayer(sender);
            return;
        }
        this.plugin.refreshOnlinePlayer(target.getUniqueId());
        success(sender, "TAB и права косметики игрока " + target.getName() + " обновлены.");
    }

    private void debug(CommandSender sender, String[] args) {
        if (args.length != 2) {
            usage(sender);
            return;
        }
        Player target = findOnlinePlayer(args[1]);
        if (target == null) {
            missingPlayer(sender);
            return;
        }
        sender.sendMessage(Component.text(
                this.plugin.tabManager().debug(target).describe(), NamedTextColor.GRAY));
    }

    private void debugStyle(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            error(sender, "Команду /qchat debugstyle можно применить только к себе в игре.");
            return;
        }
        if (args.length != 4) {
            usage(sender);
            return;
        }
        String problem = unknownCosmetic(args[1], args[2], args[3]);
        if (problem != null) {
            error(sender, problem);
            return;
        }
        this.plugin.tabManager().debugStyle(player, args[1], args[2], args[3]);
        success(sender,
                "Временный стиль применён до выхода, /qchat reload или выбора оформления в меню.");
    }

    private boolean animations(CommandSender sender, String[] args) {
        if (!hasPermission(sender, "qchat.use")) {
            error(sender, "Недостаточно прав: qchat.use");
            return true;
        }
        if (!(sender instanceof Player player)) {
            error(sender, "Переключать анимации можно только из игры.");
            return true;
        }
        if (args.length > 2) {
            return usage(sender);
        }

        boolean enabled;
        if (args.length == 1) {
            enabled = !this.plugin.tabManager().animationsEnabled(player);
        } else if (args[1].equalsIgnoreCase("on")) {
            enabled = true;
        } else if (args[1].equalsIgnoreCase("off")) {
            enabled = false;
        } else {
            error(sender, "Использование: /qchat animations [on|off]");
            return true;
        }

        this.plugin.tabManager().setAnimationsEnabled(player, enabled);
        this.plugin.gui().refresh(player);
        success(sender, "Настройка animations сохранена: " + (enabled ? "on." : "off.")
                + " GPU-анимации и редкие client-side glitch-всплески работают всегда.");
        return true;
    }

    private String unknownCosmetic(String background, String prefix, String suffix) {
        var cosmetics = this.plugin.configuration().cosmetics();
        if (!cosmetics.contains(CosmeticType.BACKGROUND, background)) {
            return "Неизвестный фон: " + background;
        }
        if (!cosmetics.contains(CosmeticType.PREFIX, prefix)) {
            return "Неизвестный префикс: " + prefix;
        }
        if (!cosmetics.contains(CosmeticType.SUFFIX, suffix)) {
            return "Неизвестный суффикс: " + suffix;
        }
        return null;
    }

    private boolean usage(CommandSender sender) {
        sender.sendMessage(Component.text(
                "/qchat — открыть своё меню\n"
                        + "/qchat <игрок> — изменить оформление онлайн-игрока\n"
                        + "/qchat animations [on|off] — legacy-настройка (GPU-анимации всегда активны)\n"
                        + "/qchat reload — перезагрузить плагин\n"
                        + "/qchat refresh [игрок] — обновить права и TAB\n"
                        + "/qchat debug <игрок> — показать диагностику\n"
                        + "/qchat debugstyle <фон> <префикс> <суффикс> — временный стиль",
                NamedTextColor.YELLOW));
        return true;
    }

    private boolean missingPlayer(CommandSender sender) {
        error(sender, "Онлайн-игрок с таким ником не найден.");
        return true;
    }

    private static Player findOnlinePlayer(String argument) {
        String name = unquote(argument);
        return Bukkit.getOnlinePlayers().stream()
                .filter(player -> player.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    private static String unquote(String value) {
        if (value == null || value.length() < 2) {
            return value == null ? "" : value;
        }
        char first = value.charAt(0);
        char last = value.charAt(value.length() - 1);
        return (first == '"' && last == '"') || (first == '\'' && last == '\'')
                ? value.substring(1, value.length() - 1)
                : value;
    }

    private static boolean isAdminSubcommand(String value) {
        return ADMIN_SUBCOMMANDS.stream().anyMatch(command -> command.equalsIgnoreCase(value));
    }

    private static boolean hasPermission(CommandSender sender, String permission) {
        return sender.isOp() || sender.hasPermission(permission);
    }

    private static void success(CommandSender sender, String value) {
        sender.sendMessage(Component.text(value, NamedTextColor.GREEN));
    }

    private static void error(CommandSender sender, String value) {
        sender.sendMessage(Component.text(value, NamedTextColor.RED));
    }

    @Override
    public List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String alias,
            String[] args
    ) {
        if (args.length == 1) {
            Stream<String> values = Stream.empty();
            if (command.getName().equalsIgnoreCase("qchat") && hasPermission(sender, "qchat.use")) {
                values = Stream.of("animations");
            }
            if (hasPermission(sender, "qchat.admin")) {
                values = Stream.concat(values, ADMIN_SUBCOMMANDS.stream());
            }
            if (hasPermission(sender, "qchat.admin")
                    && command.getName().equalsIgnoreCase("qchat") && sender instanceof Player) {
                values = Stream.concat(values,
                        Bukkit.getOnlinePlayers().stream()
                                .map(Player::getName)
                                .map(name -> isAdminSubcommand(name) ? '"' + name + '"' : name));
            }
            return matches(args[0], values.distinct().toList());
        }
        if (command.getName().equalsIgnoreCase("qchat")
                && args.length == 2
                && args[0].equalsIgnoreCase("animations")
                && hasPermission(sender, "qchat.use")) {
            return matches(args[1], ANIMATION_VALUES);
        }
        if (!hasPermission(sender, "qchat.admin")) {
            return List.of();
        }
        if (args.length == 2
                && (args[0].equalsIgnoreCase("refresh") || args[0].equalsIgnoreCase("debug"))) {
            return matches(args[1], Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("debugstyle")) {
            if (args.length == 2) return cosmeticIds(CosmeticType.BACKGROUND, args[1]);
            if (args.length == 3) return cosmeticIds(CosmeticType.PREFIX, args[2]);
            if (args.length == 4) return cosmeticIds(CosmeticType.SUFFIX, args[3]);
        }
        return List.of();
    }

    private List<String> cosmeticIds(CosmeticType type, String prefix) {
        return matches(prefix,
                this.plugin.configuration().cosmetics().all(type).stream().map(Cosmetic::id).toList());
    }

    private static List<String> matches(String prefix, List<String> values) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }
}

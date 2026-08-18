package dev.tabupgrade.gui;

import dev.tabupgrade.cosmetic.Cosmetic;
import dev.tabupgrade.cosmetic.CosmeticType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Creates display-only items; no item metadata is used as an authorization or routing mechanism. */
final class GuiItemFactory {
    private GuiItemFactory() {
    }

    static ItemStack filler() {
        return item(Material.GRAY_STAINED_GLASS_PANE, Component.empty(), List.of());
    }

    static ItemStack category(CosmeticType type, String selectedName) {
        Material material = switch (type) {
            case PREFIX -> Material.NAME_TAG;
            case BACKGROUND -> Material.PAINTING;
            case SUFFIX -> Material.GLOW_INK_SAC;
        };
        List<Component> lore = List.of(
                muted("Выбрано: " + selectedName),
                Component.empty(),
                info("Нажмите, чтобы выбрать")
        );
        return item(material, info(categoryName(type)), lore);
    }

    static ItemStack currentStyle(QChatGuiView view, String targetName, boolean editingOther) {
        List<Component> lore = new ArrayList<>();
        if (editingOther) {
            lore.add(muted("Игрок: " + targetName));
            lore.add(Component.empty());
        }
        lore.add(muted("Префикс: " + selectedDisplayName(view, CosmeticType.PREFIX)));
        lore.add(muted("Фон: " + selectedDisplayName(view, CosmeticType.BACKGROUND)));
        lore.add(muted("Суффикс: " + selectedDisplayName(view, CosmeticType.SUFFIX)));
        lore.add(muted("Glitch-анимации: "
                + (view.selection().animationsEnabled() ? "включены" : "выключены")));
        view.entitlements().highestPrivilege().ifPresent(privilege ->
                lore.add(muted("Привилегия: " + privilege.displayName())));
        return item(Material.BOOK, info("Текущее оформление"), lore);
    }

    static ItemStack cosmetic(Cosmetic cosmetic, CosmeticStatus status) {
        Material material = resolveMaterial(cosmetic.guiMaterial(), cosmetic.type());
        NamedTextColor nameColor = switch (status) {
            case AVAILABLE -> NamedTextColor.GREEN;
            case SELECTED -> NamedTextColor.GOLD;
            case LOCKED -> NamedTextColor.RED;
        };
        List<Component> lore = new ArrayList<>();
        lore.add(muted("ID: " + cosmetic.id()));
        if (isAnimatedGlitch(cosmetic)) {
            lore.add(info("Анимировано"));
        }
        lore.add(statusLine(status));
        switch (status) {
            case AVAILABLE -> {
                lore.add(Component.empty());
                lore.add(info("Нажмите, чтобы выбрать"));
            }
            case SELECTED -> {
                lore.add(Component.empty());
                lore.add(success("Сейчас используется"));
            }
            case LOCKED -> {
                if (!cosmetic.permission().isBlank()) {
                    lore.add(muted("Необходимое право: " + cosmetic.permission()));
                } else {
                    lore.add(muted("Требуется подходящая привилегия"));
                }
            }
        }
        return item(material, plain(cosmetic.displayName(), nameColor), lore);
    }

    static ItemStack previousPage() {
        return item(Material.ARROW, info("Предыдущая"), List.of(muted("Открыть предыдущую страницу")));
    }

    static ItemStack nextPage() {
        return item(Material.ARROW, info("Следующая"), List.of(muted("Открыть следующую страницу")));
    }

    static ItemStack back() {
        return item(Material.OAK_DOOR, info("Назад"), List.of(muted("Вернуться в главное меню")));
    }

    static ItemStack pageIndicator(int current, int total) {
        return item(Material.PAPER, plain("Страница " + current + "/" + total, NamedTextColor.WHITE), List.of());
    }

    static String selectedDisplayName(QChatGuiView view, CosmeticType type) {
        String id = view.selectedId(type);
        return view.cosmetics().find(type, id)
                .map(Cosmetic::displayName)
                .orElse(id);
    }

    static String categoryName(CosmeticType type) {
        return switch (type) {
            case PREFIX -> "Префиксы";
            case BACKGROUND -> "Фоны";
            case SUFFIX -> "Суффиксы";
        };
    }

    private static boolean isAnimatedGlitch(Cosmetic cosmetic) {
        return switch (cosmetic.type()) {
            case PREFIX -> cosmetic.id().equals("glitch");
            case SUFFIX -> cosmetic.id().equals("glitch")
                    || cosmetic.id().equals("glitch_red")
                    || cosmetic.id().equals("glitch_blue")
                    || cosmetic.id().equals("glitch_purple");
            case BACKGROUND -> cosmetic.id().equals("glitch_red")
                    || cosmetic.id().equals("glitch_blue")
                    || cosmetic.id().equals("glitch_purple");
        };
    }

    private static Component statusLine(CosmeticStatus status) {
        return switch (status) {
            case AVAILABLE -> success("Статус: ДОСТУПНО");
            case SELECTED -> plain("Статус: ВЫБРАНО", NamedTextColor.GOLD);
            case LOCKED -> plain("Статус: ЗАБЛОКИРОВАНО", NamedTextColor.RED);
        };
    }

    private static Material resolveMaterial(String configured, CosmeticType type) {
        Material fallback = switch (type) {
            case PREFIX -> Material.NAME_TAG;
            case BACKGROUND -> Material.MAP;
            case SUFFIX -> Material.GLOW_INK_SAC;
        };
        if (configured == null || configured.isBlank()) {
            return fallback;
        }
        String normalized = configured.trim();
        int namespaceSeparator = normalized.indexOf(':');
        if (namespaceSeparator >= 0) {
            String namespace = normalized.substring(0, namespaceSeparator);
            if (!namespace.equalsIgnoreCase("minecraft")) {
                return fallback;
            }
            normalized = normalized.substring(namespaceSeparator + 1);
        }
        Material material = Material.matchMaterial(normalized.toUpperCase(Locale.ROOT));
        return material == null || material.isAir() || !material.isItem() ? fallback : material;
    }

    private static ItemStack item(Material material, Component name, List<Component> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(noItalic(name));
        meta.lore(lore.stream().map(GuiItemFactory::noItalic).toList());
        stack.setItemMeta(meta);
        return stack;
    }

    private static Component info(String value) {
        return plain(value, NamedTextColor.AQUA);
    }

    private static Component success(String value) {
        return plain(value, NamedTextColor.GREEN);
    }

    private static Component muted(String value) {
        return plain(value, NamedTextColor.GRAY);
    }

    private static Component plain(String value, NamedTextColor color) {
        return Component.text(value, color).decoration(TextDecoration.ITALIC, false);
    }

    private static Component noItalic(Component component) {
        return component.decoration(TextDecoration.ITALIC, false);
    }

    enum CosmeticStatus {
        AVAILABLE,
        SELECTED,
        LOCKED
    }
}

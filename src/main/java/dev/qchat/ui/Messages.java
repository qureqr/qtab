package dev.qchat.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

/** Shared Russian feedback and the QChat palette. User values are always literal components. */
public final class Messages {
    public static final NamedTextColor ACCENT = NamedTextColor.AQUA;
    public static final NamedTextColor MUTED = NamedTextColor.GRAY;
    public static final String NO_USE = "Недостаточно прав для открытия меню.";
    public static final String NO_ADMIN = "Недостаточно прав для управления QChat.";
    public static final String PLAYER_ONLY = "Эта команда доступна только в игре.";
    public static final String PLAYER_MISSING = "Игрок с таким ником сейчас не в сети.";
    public static final String RELOADED = "Настройки и оформление обновлены.";
    public static final String RELOAD_FAILED = "Настройки не применены. Подробности — в консоли сервера.";
    public static final String REFRESHED = "Права и оформление игроков обновлены.";
    public static final String DEBUG_APPLIED = "Временный стиль применён до выхода, перезагрузки или выбора в меню.";
    public static final String CHAT_LOADING = "Чат ещё загружается. Повторите сообщение через секунду.";
    public static final String CHAT_EMPTY = "Напишите сообщение после символа глобального чата.";
    public static final String CHAT_LOCAL_DISABLED = "Локальный чат сейчас отключён.";
    public static final String CHAT_GLOBAL_DISABLED = "Глобальный чат сейчас отключён.";
    public static final String CHAT_DENIED = "У вас нет доступа к этому каналу чата.";
    public static final String EDIT_DENIED = "У вас нет прав на изменение оформления этого игрока.";
    public static final String EDIT_REVOKED = "Право на изменение оформления было отозвано.";
    public static final String TARGET_LEFT = "Игрок вышел с сервера. Меню закрыто.";
    public static final String APPLY_FAILED = "Не удалось применить оформление. Попробуйте ещё раз.";
    public static final String MENU_UNAVAILABLE = "Меню временно недоступно.";
    public static final String SELECTION_DENIED = "Оформление больше недоступно или право управления было отозвано.";
    public static final String HELP = """
            /qchat — моё оформление
            /qchat animations [on|off] — сохранить предпочтение анимаций
            """.stripTrailing();
    public static final String ADMIN_HELP = """
            /qchat <игрок> — оформление игрока
            /qchat reload — перечитать настройки
            /qchat refresh [игрок] — обновить права и оформление
            /qchat debug <игрок> — диагностика
            /qchat debugstyle <фон> <префикс> <суффикс> — временный стиль
            """.stripTrailing();

    private Messages() { }

    public static Component plain(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    public static Component feedback(String text, NamedTextColor color) {
        return plain("QChat", ACCENT).append(plain(" · ", NamedTextColor.DARK_GRAY))
                .append(plain(text, color));
    }
}

package dev.tabupgrade.chat;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class QChatChatRendererTest {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    @Test
    void buildsOwnLayoutAndSelectsGraphicalOrFallbackNamePerViewer() {
        UUID loadedId = UUID.randomUUID();
        Component graphical = Component.text("graphical");
        Component fallback = Component.text("fallback");
        Component original = Component.text("EssentialsNick");
        Component message = Component.text("message");
        AtomicReference<Component> decoratedSource = new AtomicReference<>();
        QChatChatRenderer renderer = new QChatChatRenderer(
                currentName -> {
                    decoratedSource.set(currentName);
                    return new ChatNameDecoration(graphical, fallback);
                },
                loadedId::equals,
                Component.text("[G] "), Component.text("[GLOBAL] "), Component.text(" » "),
                exception -> { throw exception; }
        );
        Player source = player(UUID.randomUUID());

        Component playerLine = renderer.render(source, original, message, player(loadedId));
        Component consoleLine = renderer.render(source, original, message, Audience.empty());

        assertSame(original, decoratedSource.get());
        assertEquals("[G] graphical » message", PLAIN.serialize(playerLine));
        assertEquals("[GLOBAL] fallback » message", PLAIN.serialize(consoleLine));
    }

    @Test
    void changedEssentialsDisplayNameIsDecoratedForCurrentMessage() {
        AtomicReference<Component> decoratedSource = new AtomicReference<>();
        QChatChatRenderer renderer = new QChatChatRenderer(
                name -> {
                    decoratedSource.set(name);
                    return new ChatNameDecoration(name, name);
                },
                ignored -> true,
                Component.empty(), Component.empty(), Component.text(" » "), ignored -> { }
        );
        Component changed = Component.text("changed-by-essentials");

        renderer.render(player(UUID.randomUUID()), changed, Component.text("hello"), Audience.empty());

        assertSame(changed, decoratedSource.get());
    }

    @Test
    void decorationFailureUsesOriginalNameAndStillRendersExactlyOneLine() {
        Component original = Component.text("EssentialsNick");
        AtomicInteger failures = new AtomicInteger();
        QChatChatRenderer renderer = new QChatChatRenderer(
                ignored -> { throw new IllegalStateException("broken decoration"); },
                ignored -> true,
                Component.empty(), Component.text("[LOCAL] "), Component.text(" » "),
                ignored -> failures.incrementAndGet()
        );

        Component line = renderer.render(
                player(UUID.randomUUID()), original, Component.text("hello"), Audience.empty()
        );

        assertEquals("[LOCAL] EssentialsNick » hello", PLAIN.serialize(line));
        assertEquals(1, failures.get());
    }

    private static Player player(UUID uuid) {
        return (Player) Proxy.newProxyInstance(
                QChatChatRendererTest.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> uuid;
                    case "toString" -> "Player[" + uuid + ']';
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> defaultValue(method.getReturnType());
                }
        );
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) return null;
        if (type == boolean.class) return false;
        if (type == char.class) return '\0';
        if (type == byte.class) return (byte) 0;
        if (type == short.class) return (short) 0;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == float.class) return 0F;
        if (type == double.class) return 0D;
        throw new AssertionError(type);
    }
}

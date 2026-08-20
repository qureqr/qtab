package dev.tabupgrade.chat;

import io.papermc.paper.chat.ChatRenderer;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class QChatChatRendererTest {
    @Test
    void delegatesExactMessageAndUsesGraphicalOrFallbackNamePerViewer() {
        UUID sourceId = UUID.randomUUID();
        UUID loadedId = UUID.randomUUID();
        UUID unloadedId = UUID.randomUUID();
        Component graphical = Component.text("graphical");
        Component fallback = Component.text("fallback");
        Component original = Component.text("original");
        Component message = Component.text("message");
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<Component> decoratedSource = new AtomicReference<>();
        AtomicReference<Component> receivedName = new AtomicReference<>();
        AtomicReference<Component> receivedMessage = new AtomicReference<>();
        ChatRenderer delegate = (source, name, body, viewer) -> {
            calls.incrementAndGet();
            receivedName.set(name);
            receivedMessage.set(body);
            return Component.text("formatted").append(name).append(body);
        };
        QChatChatRenderer renderer = new QChatChatRenderer(
                delegate,
                currentName -> {
                    decoratedSource.set(currentName);
                    return new ChatNameDecoration(graphical, fallback);
                },
                uuid -> uuid.equals(loadedId),
                exception -> { throw exception; }
        );
        Player source = player(sourceId);

        renderer.render(source, original, message, player(loadedId));
        assertSame(original, decoratedSource.get());
        assertSame(graphical, receivedName.get());
        assertSame(message, receivedMessage.get());

        renderer.render(source, original, message, player(unloadedId));
        assertSame(fallback, receivedName.get());

        renderer.render(source, original, message, Audience.empty());
        assertSame(fallback, receivedName.get());

        Component changedByEssentials = Component.text("changed-by-essentials");
        renderer.render(source, changedByEssentials, message, player(loadedId));
        assertSame(changedByEssentials, decoratedSource.get());
        assertSame(graphical, receivedName.get());
        assertEquals(4, calls.get());
    }

    @Test
    void decorationFailurePreservesOriginalDisplayNameAndDelegatesOnce() {
        UUID sourceId = UUID.randomUUID();
        Component original = Component.text("EssentialsNick");
        Component message = Component.text("hello");
        AtomicReference<Component> receivedName = new AtomicReference<>();
        AtomicInteger calls = new AtomicInteger();
        ChatRenderer delegate = (source, name, body, viewer) -> {
            calls.incrementAndGet();
            receivedName.set(name);
            return body;
        };
        QChatChatRenderer renderer = new QChatChatRenderer(
                delegate,
                ignored -> { throw new IllegalStateException("broken decoration"); },
                ignored -> true,
                ignored -> { throw new IllegalStateException("broken diagnostics"); }
        );

        Component result = renderer.render(player(sourceId), original, message, Audience.empty());

        assertSame(original, receivedName.get());
        assertSame(message, result);
        assertEquals(1, calls.get());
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

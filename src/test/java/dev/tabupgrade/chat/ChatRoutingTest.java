package dev.tabupgrade.chat;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatRoutingTest {
    private static final UUID WORLD = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID OTHER_WORLD = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Test
    void localViewerWithinRadiusReceivesMessage() {
        ChatParticipant source = participant(WORLD, 0, 64, 0);
        ChatParticipant viewer = participant(WORLD, 30, 64, 40);

        assertTrue(ChatRouting.isLocalViewer(source, viewer, 100 * 100));
    }

    @Test
    void viewerOutsideRadiusDoesNotReceiveMessage() {
        ChatParticipant source = participant(WORLD, 0, 64, 0);
        ChatParticipant viewer = participant(WORLD, 150, 64, 0);

        assertFalse(ChatRouting.isLocalViewer(source, viewer, 100 * 100));
    }

    @Test
    void viewerInDifferentWorldDoesNotReceiveMessage() {
        ChatParticipant source = participant(WORLD, 0, 64, 0);
        ChatParticipant viewer = participant(OTHER_WORLD, 20, 64, 0);

        assertFalse(ChatRouting.isLocalViewer(source, viewer, 100 * 100));
    }

    @Test
    void leadingTriggerCreatesGlobalMessageAndRemovesOnlyOneTrigger() {
        assertEquals(
                new ParsedChatMessage(ChatMode.GLOBAL, "hello"),
                ChatRouting.parse("!hello", "!").orElseThrow()
        );
        assertEquals(
                new ParsedChatMessage(ChatMode.GLOBAL, "!hello"),
                ChatRouting.parse("!!hello", "!").orElseThrow()
        );
    }

    @Test
    void ordinaryTextRemainsLocalAndEmptyGlobalIsRejected() {
        assertEquals(
                new ParsedChatMessage(ChatMode.LOCAL, "hello"),
                ChatRouting.parse("hello", "!").orElseThrow()
        );
        assertTrue(ChatRouting.parse("!   ", "!").isEmpty());
    }

    private static ChatParticipant participant(UUID world, double x, double y, double z) {
        return new ChatParticipant(UUID.randomUUID(), world, x, y, z);
    }
}

package dev.qchat.config;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourcePackConfigTest {
    private static final UUID ID = UUID.fromString("6b3f10f2-4348-40c1-9f72-946668f7e7e1");
    private static final String SHA1 = "7B2893D50AB5E37C9033B1A2FCE508108364F0D1";

    @Test
    void enabledPackRequiresCanonicalSha1AndAbsoluteHttpUri() {
        ResourcePackConfig config = new ResourcePackConfig(
                true, ID, " https://packs.example.test/qchat-resource-pack.zip ", SHA1, true, "Pack"
        );

        assertEquals("https://packs.example.test/qchat-resource-pack.zip", config.url());
        assertEquals(SHA1.toLowerCase(), config.sha1());
        assertThrows(IllegalArgumentException.class,
                () -> new ResourcePackConfig(true, ID, "/qchat-resource-pack.zip", SHA1, true, "Pack"));
        assertThrows(IllegalArgumentException.class,
                () -> new ResourcePackConfig(true, ID, "ftp://example.test/qchat-resource-pack.zip", SHA1, true, "Pack"));
        assertThrows(IllegalArgumentException.class,
                () -> new ResourcePackConfig(true, ID, "https://example.test/qchat-resource-pack.zip", "not-sha1", true, "Pack"));
    }

    @Test
    void disabledModeAllowsServerPropertiesDeliveryButStillFiltersByStableId() {
        ResourcePackConfig config = assertDoesNotThrow(
                () -> new ResourcePackConfig(false, ID, "", "", true, "Pack")
        );

        assertTrue(config.matchesId(ID));
        assertFalse(config.matchesId(UUID.fromString("11111111-1111-1111-1111-111111111111")));
    }
}

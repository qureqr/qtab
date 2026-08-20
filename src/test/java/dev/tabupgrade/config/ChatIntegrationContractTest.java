package dev.tabupgrade.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatIntegrationContractTest {
    @Test
    void bundledConfigurationEnablesChatAndLoadsAfterEssentialsChat() throws IOException {
        String config = resource("config.yml");
        String plugin = resource("plugin.yml");

        assertTrue(config.matches("(?s).*\\nchat:\\R  enabled: true(?:\\R|$).*"));
        assertTrue(plugin.contains("softdepend: [LuckPerms, TAB, Essentials, EssentialsChat]"));
    }

    private String resource(String name) throws IOException {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(name)) {
            if (input == null) throw new AssertionError("Отсутствует ресурс " + name);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

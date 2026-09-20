package dev.qchat.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.*;

class ConfigFilesTest {
    private static YamlConfiguration yaml(String text) { return ConfigFiles.load(new StringReader(text), "config.yml"); }

    @Test void malformedYamlReportsFileInsteadOfReturningEmptyConfig() {
        var error = assertThrows(IllegalArgumentException.class, () -> yaml("chat: ["));
        assertTrue(error.getMessage().contains("config.yml"));
    }

    @Test void missingSettingsUseDefaultsWithoutReplacingCustomValues() {
        var configured = yaml("chat:\n  local:\n    radius: 42.5\n");
        var defaults = yaml("config-version: 1\nchat:\n  enabled: true\n  local:\n    radius: 100\n    enabled: true\n");
        ConfigFiles.validateRoot(configured, defaults);
        assertEquals(42.5, configured.getDouble("chat.local.radius"));
        assertTrue(configured.getBoolean("chat.local.enabled"));
        assertTrue(configured.getBoolean("chat.enabled"));
    }

    @Test void wrongScalarTypeAndFutureVersionAreRejected() {
        var defaults = yaml("config-version: 1\nchat:\n  enabled: true\n");
        assertThrows(IllegalArgumentException.class, () -> ConfigFiles.validateRoot(yaml("chat:\n  enabled: 'yes'\n"), defaults));
        assertThrows(IllegalArgumentException.class, () -> ConfigFiles.validateRoot(yaml("config-version: 9"), defaults));
        assertThrows(IllegalArgumentException.class, () -> ConfigFiles.validateRoot(yaml("chat: false"), defaults));
    }

    @Test void invalidChatColorAndFormattingFailBeforeServiceReplacement() {
        var local = new ChatConfig.Local(true, 100, false, "<gray>[L]</gray>");
        var global = new ChatConfig.Global(true, "!", "<aqua>[G]</aqua>");
        assertThrows(IllegalArgumentException.class, () -> new ChatConfig(true, local, global, " : ", "invalid"));
        assertThrows(IllegalArgumentException.class, () -> new ChatConfig(true, local, global, "<red> : </blue>", "#AAAAAA"));
        assertThrows(IllegalArgumentException.class, () -> new ChatConfig.Local(true, Double.MAX_VALUE, false, "L"));
    }
}

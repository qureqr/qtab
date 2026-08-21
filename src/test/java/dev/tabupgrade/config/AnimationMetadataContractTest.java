package dev.tabupgrade.config;

import dev.tabupgrade.cosmetic.CosmeticAnimationEffect;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnimationMetadataContractTest {
    @Test
    void bundledYamlDeclaresEveryShaderEffectExplicitly() {
        Map<String, CosmeticAnimationEffect> backgrounds = new LinkedHashMap<>();
        backgrounds.put("aqua_float", CosmeticAnimationEffect.AQUA_FLOAT);
        backgrounds.put("rainbow_flow", CosmeticAnimationEffect.RAINBOW_FLOW);
        backgrounds.put("slime_flow", CosmeticAnimationEffect.SLIME_FLOW);
        backgrounds.put("lava_flow", CosmeticAnimationEffect.LAVA_FLOW);
        backgrounds.put("void_drift", CosmeticAnimationEffect.VOID_DRIFT);
        backgrounds.put("ice_shimmer", CosmeticAnimationEffect.ICE_SHIMMER);
        backgrounds.put("toxic_bubbles", CosmeticAnimationEffect.TOXIC_BUBBLES);
        backgrounds.put("neon_scan", CosmeticAnimationEffect.NEON_SCAN);
        backgrounds.put("glitch_red", CosmeticAnimationEffect.GLITCH_RED);
        backgrounds.put("glitch_blue", CosmeticAnimationEffect.GLITCH_BLUE);
        backgrounds.put("glitch_purple", CosmeticAnimationEffect.GLITCH_PURPLE);

        Map<String, CosmeticAnimationEffect> suffixes = Map.of(
                "glitch", CosmeticAnimationEffect.GLITCH,
                "glitch_red", CosmeticAnimationEffect.GLITCH_RED,
                "glitch_blue", CosmeticAnimationEffect.GLITCH_BLUE,
                "glitch_purple", CosmeticAnimationEffect.GLITCH_PURPLE
        );

        assertAnimationMap("backgrounds.yml", "backgrounds", backgrounds);
        assertAnimationMap("suffixes.yml", "suffixes", suffixes);
    }

    private static void assertAnimationMap(
            String file,
            String root,
            Map<String, CosmeticAnimationEffect> expected
    ) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                new File("src/main/resources", file));
        ConfigurationSection section = yaml.getConfigurationSection(root);
        if (section == null) throw new AssertionError("Missing YAML root " + root);

        Map<String, CosmeticAnimationEffect> actual = new LinkedHashMap<>();
        for (String id : section.getKeys(false)) {
            String type = section.getString(id + ".animation.type");
            if (type != null) actual.put(id, CosmeticAnimationEffect.parse(type));
        }
        assertEquals(expected, actual, file);
    }
}

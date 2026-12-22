package com.uravgcode.chestsortplus.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.NullMarked;

import java.io.File;
import java.util.Map;

/**
 * Loads player-facing text from language.yml.
 * Supports legacy ampersand color codes, including hex colors where supported
 * by Adventure's legacy serializer, and {placeholder} substitutions.
 */
@NullMarked
public final class LanguageManager {
    private static final String RESOURCE = "language.yml";
    private static final LegacyComponentSerializer SERIALIZER =
        LegacyComponentSerializer.legacyAmpersand();

    private final JavaPlugin plugin;
    private YamlConfiguration language = new YamlConfiguration();

    public LanguageManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        final File file = new File(plugin.getDataFolder(), RESOURCE);
        if (!file.exists()) {
            plugin.saveResource(RESOURCE, false);
        }

        final YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        final YamlConfiguration defaults = new YamlConfiguration();
        defaults.setDefaults(YamlConfiguration.loadConfiguration(
            new java.io.InputStreamReader(plugin.getResource(RESOURCE),
                java.nio.charset.StandardCharsets.UTF_8)));
        loaded.setDefaults(defaults);
        this.language = loaded;
    }

    public Component component(String key) {
        return component(key, Map.of());
    }

    public Component component(String key, String placeholder, String value) {
        return component(key, Map.of(placeholder, value));
    }

    public Component component(String key, Map<String, String> placeholders) {
        String message = language.getString(key);
        if (message == null) {
            plugin.getLogger().warning("Missing language key: " + key);
            message = key;
        }

        for (final var entry : placeholders.entrySet()) {
            message = message.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return SERIALIZER.deserialize(message);
    }

    public String string(String key, String fallback) {
        return language.getString(key, fallback);
    }
}

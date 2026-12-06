package net.survivalgames.opensg.module.language;

import net.survivalgames.opensg.OpenSG;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class LanguageService {

    public static final String DEFAULT_LANGUAGE = "en";

    private final Map<String, FileConfiguration> languageMap = new HashMap<>();

    private final OpenSG plugin;

    public LanguageService(OpenSG plugin) {
        this.plugin = plugin;
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        File configFile = Paths.get(plugin.getDataFolder().getPath(), "lang", DEFAULT_LANGUAGE + ".yml").toFile();
        if (!configFile.exists()) {
            plugin.saveResource(Paths.get("lang", DEFAULT_LANGUAGE + ".yml").toString(), false);
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(configFile);
        for (String key : config.getKeys(true)) {
            Object value = config.get(key);
            if (value instanceof String) {
                config.set(key, ((String)value).replace("&6", "&d").replace("&e", "&f").replace("&3", "&f").replace("&2", "&f"));
            }
        }

        this.languageMap.put(DEFAULT_LANGUAGE, config);
    }

    public FileConfiguration getLanguageFile(String languageAbbreviation) {
        return this.languageMap.getOrDefault(languageAbbreviation, this.languageMap.get(DEFAULT_LANGUAGE));
    }
}

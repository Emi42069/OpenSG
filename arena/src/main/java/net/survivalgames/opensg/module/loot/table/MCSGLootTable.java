package net.survivalgames.opensg.module.loot.table;

import lombok.Getter;
import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.ItemBuilder;
import net.survivalgames.opensg.module.loot.LootUtils;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
@Getter
public class MCSGLootTable {

    private int averageItemCount = 6;
    private double tier2SwordChance = 20;
    private List<ItemStack> tier1Items, tier2Items;

    public MCSGLootTable(OpenSG plugin) {
        File file = new File(plugin.getDataFolder(), "loot.yml");

        if (!file.exists()) {
            plugin.saveResource("loot.yml", false);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid loot.yml", exception);
        }
        this.averageItemCount = Math.max(0, Math.min(54, yaml.getInt("average-item-count", 6)));
        this.tier2SwordChance = Math.max(0, Math.min(100, yaml.getDouble("tier2-sword-chance", 20)));
        this.tier1Items = read(plugin, yaml.getConfigurationSection("tier1"));
        this.tier2Items = read(plugin, yaml.getConfigurationSection("tier2"));
    }

    private List<ItemStack> read(OpenSG plugin, ConfigurationSection section) {
        List<ItemStack> result = new ArrayList<>();

        if (section == null) {
            throw new IllegalArgumentException("Missing loot tier");
        }

        for (String key : section.getKeys(false)) {
            Material material = Material.matchMaterial(key);

            if (material == null || material == Material.AIR) {
                plugin.getLogger().warning("Invalid loot material: " + key);
                continue;
            }

            int weight = Math.max(0, Math.min(1000, section.getInt(key + ".weight", 1)));
            int amount = Math.max(1, Math.min(material.getMaxStackSize(), section.getInt(key + ".amount", 1)));
            String lore = section.getString(key + ".lore");
            ItemStack item = lore == null ? new ItemStack(material) : new ItemBuilder(material).lore(Collections.singletonList(lore)).build();
            item.setAmount(amount);
            if (material == Material.FLINT_AND_STEEL) {
                item = LootUtils.limitFlintAndSteel(item);
            }
            for (int i = 0; i < weight; i++) {
                result.add(item);
            }
        }

        return result;
    }
}

package net.survivalgames.opensg.module.stats.menu;

import lombok.Getter;
import net.survivalgames.opensg.common.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * @author Toqulent
 * @since 06/12/2026
 */
public class StatsResetMenu implements InventoryHolder {

    @Getter
    private Inventory inventory;

    @Getter
    private boolean used;

    private StatsResetMenu() {
    }

    public static void open(Player player, int tokens) {
        StatsResetMenu menu = new StatsResetMenu();

        menu.inventory = Bukkit.createInventory(menu, 27, "Confirm Stats Reset");
        menu.inventory.setItem(11, item(Material.WOOL, (short)5, "&aConfirm Reset", "&7Consumes one token", "&cCannot be undone"));
        menu.inventory.setItem(13, item(Material.PAPER, (short)0, "&fTokens: " + tokens, "&7After reset: " + Math.max(0, tokens - 1), "&7ELO returns to 1400"));
        menu.inventory.setItem(15, item(Material.WOOL, (short)14, "&cCancel"));
        player.openInventory(menu.inventory);
    }

    public void markUsed() {
        this.used = true;
    }

    private static ItemStack item(Material material, short data, String name, String... lore) {
        return new ItemBuilder(material).durability(data).name(name).lore(lore).build();
    }
}

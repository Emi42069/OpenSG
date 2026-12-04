package net.survivalgames.opensg.listener.game;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

public final class FlintAndSteelListener implements Listener {
    public static ItemStack limit(ItemStack item) {
        // Minecraft 1.8 breaks an item when damage exceeds maxDamage.
        item.setDurability((short) (Material.FLINT_AND_STEEL.getMaxDurability() - 2));
        return item;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void prepare(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (result == null || result.getType() != Material.FLINT_AND_STEEL) return;
        if (event.isRepair()) {
            event.getInventory().setResult(null);
            return;
        }
        event.getInventory().setResult(limit(result.clone()));
    }
}

package net.survivalgames.opensg.module.loot.listener;

import net.survivalgames.opensg.module.loot.LootUtils;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class FlintAndSteelListener implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST)
    public void prepare(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();

        if (result == null || result.getType() != Material.FLINT_AND_STEEL) {
            return;
        }

        if (event.isRepair()) {
            event.getInventory().setResult(null);
            return;
        }

        event.getInventory().setResult(LootUtils.limitFlintAndSteel(result.clone()));
    }
}

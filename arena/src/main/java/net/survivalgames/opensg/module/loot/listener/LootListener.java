package net.survivalgames.opensg.module.loot.listener;

import net.survivalgames.opensg.module.loot.LootService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class LootListener implements Listener {

    private final LootService lootService;

    public LootListener(LootService lootService) {
        this.lootService = lootService;
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        this.lootService.handleClose(event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        this.lootService.handleOpen(event);
    }
}

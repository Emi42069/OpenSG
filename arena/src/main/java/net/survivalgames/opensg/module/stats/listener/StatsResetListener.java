package net.survivalgames.opensg.module.stats.listener;

import net.survivalgames.opensg.module.stats.StatsService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/**
 * @author Toqulent
 * @since 06/12/2026
 */
public class StatsResetListener implements Listener {

    private final StatsService statsService;

    public StatsResetListener(StatsService statsService) {
        this.statsService = statsService;
    }

    @EventHandler
    public void onResetClick(InventoryClickEvent event) {
        this.statsService.handleResetClick(event);
    }

    @EventHandler
    public void onResetDrag(InventoryDragEvent event) {
        this.statsService.handleResetDrag(event);
    }
}

package net.survivalgames.opensg.module.clutch.listener;

import net.survivalgames.opensg.module.clutch.WaterClutchService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class WaterClutchListener implements Listener {

    private final WaterClutchService waterClutchService;

    public WaterClutchListener(WaterClutchService waterClutchService) {
        this.waterClutchService = waterClutchService;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerBucketEmpty(PlayerBucketEmptyEvent event) {
        this.waterClutchService.handlePour(event);
    }

    @EventHandler
    public void onEntityDamage(EntityDamageEvent event) {
        this.waterClutchService.handleFall(event);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.waterClutchService.handleQuit(event);
    }
}

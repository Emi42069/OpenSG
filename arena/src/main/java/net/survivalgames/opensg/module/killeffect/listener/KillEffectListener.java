package net.survivalgames.opensg.module.killeffect.listener;

import net.survivalgames.opensg.module.killeffect.KillEffectService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class KillEffectListener implements Listener {

    private final KillEffectService killEffectService;

    public KillEffectListener(KillEffectService killEffectService) {
        this.killEffectService = killEffectService;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        this.killEffectService.handleJoin(event);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.killEffectService.handleQuit(event);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        this.killEffectService.handleClick(event);
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        this.killEffectService.handleDrag(event);
    }
}

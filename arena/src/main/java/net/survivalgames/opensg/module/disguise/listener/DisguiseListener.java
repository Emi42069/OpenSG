package net.survivalgames.opensg.module.disguise.listener;

import net.survivalgames.opensg.module.disguise.DisguiseService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class DisguiseListener implements Listener {

    private final DisguiseService disguiseService;

    public DisguiseListener(DisguiseService disguiseService) {
        this.disguiseService = disguiseService;
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.disguiseService.handleQuit(event);
    }
}

package net.survivalgames.opensg.module.game.listener;

import net.survivalgames.opensg.OpenSG;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class KillDeathListener implements Listener {

    private final OpenSG plugin;

    public KillDeathListener(OpenSG plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        this.plugin.getGameService().handleDeath(event);
    }
}

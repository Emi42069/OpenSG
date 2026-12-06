package net.survivalgames.opensg.module.world.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldInitEvent;

/**
 * @author Toqulent
 * @since 06/12/2026
 */
public class ArenaWorldInitListener implements Listener {

    private final String worldName;

    public ArenaWorldInitListener(String worldName) {
        this.worldName = worldName;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onWorldInit(WorldInitEvent event) {
        if (this.worldName.equals(event.getWorld().getName())) {
            event.getWorld().setKeepSpawnInMemory(false);
        }
    }
}

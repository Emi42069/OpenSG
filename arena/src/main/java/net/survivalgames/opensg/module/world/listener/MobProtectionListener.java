package net.survivalgames.opensg.module.world.listener;

import net.survivalgames.opensg.module.world.MobProtectionService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.event.world.WorldLoadEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class MobProtectionListener implements Listener {

    private final MobProtectionService mobProtectionService;

    public MobProtectionListener(MobProtectionService mobProtectionService) {
        this.mobProtectionService = mobProtectionService;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        this.mobProtectionService.handleSpawn(event);
    }

    @EventHandler
    public void onWorldInit(WorldInitEvent event) {
        this.mobProtectionService.handleInit(event);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        this.mobProtectionService.handleLoad(event);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        this.mobProtectionService.handleChunk(event);
    }
}

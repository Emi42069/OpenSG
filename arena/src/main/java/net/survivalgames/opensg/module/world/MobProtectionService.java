package net.survivalgames.opensg.module.world;

import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.event.world.WorldLoadEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class MobProtectionService {

    private boolean mob(Entity e) {
        return e instanceof LivingEntity && !(e instanceof Player) && !(e instanceof ArmorStand);
    }

    private void clean(Entity[] entities) {
        for (Entity e : entities) {
            if (this.mob(e)) {
                e.remove();
            }
        }
    }

    public void configure(World world) {
        world.setGameRuleValue("doMobSpawning", "false");
        world.setGameRuleValue("announceAchievements", "false");
        world.setSpawnFlags(false, false);
        world.setStorm(false);
        world.setThundering(false);
        world.setWeatherDuration(Integer.MAX_VALUE);
        world.setThunderDuration(Integer.MAX_VALUE);
        for (Chunk chunk : world.getLoadedChunks()) {
            this.clean(chunk.getEntities());
        }
    }

    public void handleSpawn(CreatureSpawnEvent e) {
        if (this.mob(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    public void handleInit(WorldInitEvent e) {
        this.configure(e.getWorld());
    }

    public void handleLoad(WorldLoadEvent e) {
        this.configure(e.getWorld());
    }

    public void handleChunk(ChunkLoadEvent e) {
        this.clean(e.getChunk().getEntities());
    }
}

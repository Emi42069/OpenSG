package net.survivalgames.opensg.listener.game;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.world.*;

/** SG servers have no living mobs; players and editor markers remain intact. */
public final class MobProtection implements Listener {
    private boolean mob(Entity e) {
        return e instanceof LivingEntity && !(e instanceof Player) && !(e instanceof ArmorStand);
    }
    private void clean(Entity[] entities) {
        for(Entity e:entities) if(mob(e)) e.remove();
    }
    public void configure(World world) {
        world.setGameRuleValue("doMobSpawning", "false");
        world.setGameRuleValue("announceAchievements", "false");
        world.setSpawnFlags(false,false);
        world.setStorm(false);
        world.setThundering(false);
        world.setWeatherDuration(Integer.MAX_VALUE);
        world.setThunderDuration(Integer.MAX_VALUE);
        for(Chunk chunk:world.getLoadedChunks()) clean(chunk.getEntities());
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void spawn(CreatureSpawnEvent e) {
        if(mob(e.getEntity())) e.setCancelled(true);
    }
    @EventHandler public void init(WorldInitEvent e) { configure(e.getWorld()); }
    @EventHandler public void load(WorldLoadEvent e) { configure(e.getWorld()); }
    @EventHandler public void chunk(ChunkLoadEvent e) { clean(e.getChunk().getEntities()); }
}

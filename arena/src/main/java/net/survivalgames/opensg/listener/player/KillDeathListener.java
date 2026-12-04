package net.survivalgames.opensg.listener.player;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.stats.StatsHandler;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public class KillDeathListener implements Listener {

    private final SGPlugin plugin;

    public KillDeathListener(SGPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        GameHandler gh = plugin.getGameHandler();
        if (!gh.isCombat()) return;

        StatsHandler stats = plugin.getStatsHandler();
        Player dead = event.getEntity();
        Player killer = dead.getKiller();
        if(!gh.getPlayerList().contains(dead.getUniqueId())) return;
        event.setKeepInventory(false); event.setKeepLevel(false); event.setDroppedExp(0);
        event.setDeathMessage(null);

        stats.addDeath(dead.getUniqueId());
        gh.getPlayerList().remove(dead.getUniqueId());
        gh.getSpectatorList().add(dead.getUniqueId());

        // move to spectator mode on next tick (can't teleport inside death event)
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (dead.isOnline() && (gh.isCombat() || gh.getGameState()==GameState.POSTGAME)) {
                if(dead.isDead()) dead.spigot().respawn();
                GhostProtection.enter(dead);
                dead.sendMessage("§cYou were eliminated!");
            }
        });

        if (killer != null && !killer.equals(dead) && gh.getPlayerList().contains(killer.getUniqueId())) {
            stats.addKill(killer.getUniqueId());
            gh.recordKill(killer.getUniqueId());
            net.survivalgames.opensg.commands.KillEffects.play(plugin, killer, dead.getLocation());
            killer.sendMessage("§aKill! §7(+" + stats.get(killer.getUniqueId()).getKills() + " total)");
        }

        Bukkit.broadcastMessage("§c✖ §f" + net.survivalgames.opensg.DisguiseRenderer.name(dead) + (killer != null && !killer.equals(dead) ? " §7was killed by §f" + net.survivalgames.opensg.DisguiseRenderer.name(killer) : " §7died") + " §8(" + gh.getPlayerList().size() + " remaining)");
        gh.checkWinner();
    }
}

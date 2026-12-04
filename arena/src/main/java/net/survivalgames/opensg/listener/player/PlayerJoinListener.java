package net.survivalgames.opensg.listener.player;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.profile.Profile;
import net.survivalgames.opensg.stats.StatsHandler;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class PlayerJoinListener implements Listener {

    private final SGPlugin plugin;

    public PlayerJoinListener(SGPlugin plugin) {
        this.plugin = plugin;
    }


    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        GameHandler gh = plugin.getGameHandler();
        StatsHandler sh = plugin.getStatsHandler();

        event.setJoinMessage(null);
        GhostProtection.reset(player);

        // load stats async, then create profile on main thread
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            if (sh.load(player.getUniqueId(), player.getName()) == null) {
                plugin.getServer().getScheduler().runTask(plugin, () -> player.kickPlayer("Statistics temporarily unavailable."));
                return;
            }
            if (!gh.loadDisplayRating(player.getUniqueId())) {
                plugin.getServer().getScheduler().runTask(plugin, () -> player.kickPlayer("Rating temporarily unavailable."));
                return;
            }

            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                net.survivalgames.opensg.game.state.GameState state = gh.getGameState();
                if (state != net.survivalgames.opensg.game.state.GameState.LOBBY && !gh.isCombat()) {
                    player.kickPlayer("Arena is preparing or restarting. Try again shortly."); return;
                }
                Profile profile = plugin.getProfileHandler().createProfile(player);
                if (state == net.survivalgames.opensg.game.state.GameState.LOBBY) {
                    gh.getPlayerList().add(player.getUniqueId());
                    plugin.getVoteManager().giveVoteItems(player);
                } else {
                    gh.getSpectatorList().add(player.getUniqueId());
                    org.bukkit.World arena = plugin.getArenaWorldManager().getActive();
                    if (arena != null) player.teleport(arena.getSpawnLocation().add(0, 2, 0));
                    GhostProtection.enter(player);
                    player.sendMessage("§d" + network.settings.NetworkBrand.NAME + " §7| You joined as spectator. Use the compass to follow alive players.");
                }
            });
        });
    }
}

package net.survivalgames.opensg.listener.player;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.profile.ProfileHandler;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerQuitListener implements Listener {

    private final SGPlugin plugin;

    public PlayerQuitListener(SGPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        GameHandler gh = plugin.getGameHandler();

        if (gh.getGameState() == net.survivalgames.opensg.game.state.GameState.LOBBY
                && plugin.getMapHandler().removeVote(player.getUniqueId())) {
            plugin.getVoteManager().refreshAllHotbars();
        }
        event.setQuitMessage(null);
        plugin.getProfileHandler().deleteProfile(player);
        if(gh.isCombat() && gh.getPlayerList().contains(player.getUniqueId())) plugin.getStatsHandler().addDeath(player.getUniqueId());
        gh.getPlayerList().remove(player.getUniqueId());
        gh.getSpectatorList().remove(player.getUniqueId());
        if (gh.isCombat()) {
            // Proxy transfers and /hub must count as forfeits.
            // Recheck next tick after Bukkit finishes the disconnect.
            plugin.getServer().getScheduler().runTask(plugin, gh::checkWinner);
        }
        else if (gh.getPlayerList().isEmpty() && gh.getGameState()==net.survivalgames.opensg.game.state.GameState.PREGAME) gh.setGameState(net.survivalgames.opensg.game.state.GameState.CLEANUP);
        plugin.getTimeHandler().invalidate(player.getUniqueId());
        plugin.getStatsHandler().unload(player.getUniqueId()); // saves async
    }
}

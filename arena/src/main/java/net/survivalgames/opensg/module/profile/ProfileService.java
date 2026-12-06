package net.survivalgames.opensg.module.profile;

import lombok.Getter;
import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.common.network.NetworkBrand;
import net.survivalgames.opensg.module.game.GameService;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.stats.StatsService;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class ProfileService {

    @Getter
    private final Map<UUID, Profile> profileMap = new HashMap<>();

    private final OpenSG plugin;

    public ProfileService(OpenSG plugin) {
        this.plugin = plugin;
    }

    public Profile getProfile(UUID uuid) {
        return this.profileMap.get(uuid);
    }

    public Profile getProfile(Player player) {
        return getProfile(player.getUniqueId());
    }

    public Profile createProfile(Player player) {
        Profile profile = new Profile(player, this.plugin);
        this.profileMap.put(player.getUniqueId(), profile);

        return profile;
    }

    public Profile deleteProfile(Player player) {
        if (!this.profileMap.containsKey(player.getUniqueId())) {
            return null;
        }

        Profile profile = this.profileMap.get(player.getUniqueId());
        this.profileMap.remove(player.getUniqueId());

        return profile;
    }

    public void handleJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        GameService gameService = this.plugin.getGameService();
        StatsService statsService = this.plugin.getStatsService();

        event.setJoinMessage(null);
        this.plugin.getSpectatorService().reset(player);
        this.plugin.getServer().getScheduler().runTaskAsynchronously(this.plugin, () -> {
            if (statsService.load(player.getUniqueId(), player.getName()) == null) {
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> player.kickPlayer("Statistics temporarily unavailable."));
                return;
            }

            if (!gameService.loadDisplayRating(player.getUniqueId())) {
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> player.kickPlayer("Rating temporarily unavailable."));
                return;
            }

            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }

                GameState state = gameService.getGameState();
                if (state != GameState.LOBBY && !gameService.isCombat()) {
                    player.kickPlayer("Arena is preparing or restarting. Try again shortly.");
                    return;
                }

                createProfile(player);
                if (state == GameState.LOBBY) {
                    gameService.getPlayerList().add(player.getUniqueId());
                    this.plugin.getVoteService().giveVoteItems(player);
                } else {
                    gameService.getSpectatorList().add(player.getUniqueId());
                    World arena = this.plugin.getArenaWorldService().getActive();
                    if (arena != null) {
                        player.teleport(arena.getSpawnLocation().add(0, 2, 0));
                    }
                    this.plugin.getSpectatorService().enter(player);
                    player.sendMessage(TextUtils.translate("&d" + NetworkBrand.NAME + " &7| You joined as spectator. Use the compass to follow alive players."));
                }
            });
        });
    }

    public void handleQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        GameService gameService = this.plugin.getGameService();

        if (gameService.getGameState() == GameState.LOBBY && this.plugin.getMapService().removeVote(player.getUniqueId())) {
            this.plugin.getVoteService().refreshAllHotbars();
        }
        event.setQuitMessage(null);
        deleteProfile(player);
        if (gameService.isCombat() && gameService.getPlayerList().contains(player.getUniqueId())) {
            this.plugin.getStatsService().addDeath(player.getUniqueId());
        }
        gameService.getPlayerList().remove(player.getUniqueId());
        gameService.getSpectatorList().remove(player.getUniqueId());
        if (gameService.isCombat()) {
            this.plugin.getServer().getScheduler().runTask(this.plugin, gameService::checkWinner);
        } else if (gameService.getPlayerList().isEmpty() && gameService.getGameState() == GameState.PREGAME) {
            gameService.setGameState(GameState.CLEANUP);
        }
        this.plugin.getTimeService().invalidate(player.getUniqueId());
        this.plugin.getStatsService().unload(player.getUniqueId());
    }
}

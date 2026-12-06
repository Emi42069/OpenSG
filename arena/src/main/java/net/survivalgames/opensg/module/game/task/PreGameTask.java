package net.survivalgames.opensg.module.game.task;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.common.network.NetworkBrand;
import net.survivalgames.opensg.module.game.GameService;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.game.model.GameSettings;
import net.survivalgames.opensg.module.game.model.GameTimer;
import net.survivalgames.opensg.module.map.SGMap;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class PreGameTask extends BukkitRunnable {

    private final OpenSG plugin;
    private final GameService gameService;
    private final GameTimer gameTimer;
    private final GameSettings gameSettings;

    public PreGameTask(OpenSG plugin) {
        this.plugin = plugin;
        this.gameService = plugin.getGameService();
        this.gameTimer = this.gameService.getGameTimer();
        this.gameSettings = this.gameService.getGameSettings();
        this.gameTimer.setTime(this.gameSettings.getPreGameLength());
    }

    private boolean firstTick = true;

    public void run() {
        if (this.firstTick) {
            this.firstTick = false;
            SGMap map = this.plugin.getMapService().getSelectedMap();
            if (map != null) {
                List<UUID> online = new ArrayList<>();

                for (UUID id : this.gameService.getPlayerList()) {
                    if (Bukkit.getPlayer(id) != null) {
                        online.add(id);
                    }
                }

                if (online.size() > map.getSpawnPoints().size()) {
                    this.gameService.reinit();
                    return;
                }

                this.gameService.assignSpawns(map.getSpawnPoints(), online);
                for (UUID id : online) {
                    Player player = Bukkit.getPlayer(id);
                    if (player != null && !map.getSpawnPoints().isEmpty()) {
                        this.plugin.getSpectatorService().reset(player);
                        player.teleport(this.gameService.assignedSpawn(id));
                    }
                }
            }
        }
        int currentTime = this.gameTimer.decrement();
        if (currentTime == 60 || currentTime == 30 || currentTime == 15 || currentTime == 10 || (currentTime >= 1 && currentTime <= 5)) {
            this.gameService.broadcast(TextUtils.translate("&d&l" + NetworkBrand.NAME + " &7» &fThe game starts in &d" + currentTime + "&f second" + (currentTime == 1 ? "" : "s") + "!"));
        }
        if (currentTime <= 0) {
            this.gameService.setGameState(GameState.LIVEGAME);
            for (UUID id : this.gameService.getPlayerList()) {
                Player player = Bukkit.getPlayer(id);

                if (player == null) {
                    continue;
                }

                player.playSound(player.getLocation(), Sound.LEVEL_UP, 1.0f, 1.0f);
                player.sendMessage(TextUtils.translate("&d&l" + NetworkBrand.NAME + " &7» &d&lGO! &fThe Survival Games have begun!"));
            }
        } else if (currentTime == 10 || (currentTime >= 1 && currentTime <= 5)) {
            float pitch = currentTime == 10 ? 0.8f : 0.8f + (5 - currentTime) * 0.2f;
            for (UUID id : this.gameService.getPlayerList()) {
                Player player = Bukkit.getPlayer(id);
                if (player != null) {
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, pitch);
                }
            }
        }
    }
}

package net.survivalgames.opensg.module.game.task;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.module.game.GameService;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.game.model.GameSettings;
import net.survivalgames.opensg.module.game.model.GameTimer;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class LiveGameTask extends BukkitRunnable {

    private final OpenSG plugin;
    private final GameService gameService;
    private final GameTimer gameTimer;
    private final GameSettings gameSettings;

    public LiveGameTask(OpenSG plugin) {
        this.plugin = plugin;
        this.gameService = plugin.getGameService();
        this.gameTimer = this.gameService.getGameTimer();
        this.gameSettings = this.gameService.getGameSettings();
        this.gameTimer.setTime(this.gameSettings.getLiveGameLength());
    }

    public void run() {
        int currentTime = this.gameTimer.decrement();
        if (currentTime <= 0 || (this.gameService.getPlayerList().size() >= 2 && this.gameService.getPlayerList().size() <= this.plugin.getAdminService().getDMPlayers())) {
            this.gameService.setGameState(GameState.PREDEATHMATCH);
        }
    }
}

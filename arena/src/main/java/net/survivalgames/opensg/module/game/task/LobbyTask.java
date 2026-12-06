package net.survivalgames.opensg.module.game.task;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.module.game.GameService;
import net.survivalgames.opensg.module.game.model.GameSettings;
import net.survivalgames.opensg.module.game.model.GameTimer;
import net.survivalgames.opensg.module.language.LanguageService;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * @author EthsMC
 * @since 11/12/2024
 */
public class LobbyTask extends BukkitRunnable {

    private final OpenSG plugin;
    private final GameService gameService;
    private final GameTimer gameTimer;
    private final GameSettings gameSettings;
    private final LanguageService languageService;

    public LobbyTask(OpenSG plugin) {
        this.plugin = plugin;
        this.gameService = plugin.getGameService();
        this.gameTimer = this.gameService.getGameTimer();
        this.gameSettings = this.gameService.getGameSettings();
        this.languageService = plugin.getLanguageService();
        this.gameTimer.setTime(this.gameSettings.getLobbyLength());
    }

    public void run() {
        if (this.plugin.getMapEditorService().active() || this.plugin.getMapService().getPoolMaps().isEmpty()) {
            return;
        }

        int currentTime = this.gameTimer.decrement();
        if (currentTime == 0) {
            if (this.gameSettings.getMinimumPlayers() > this.gameService.getPlayerList().size()) {
                this.gameTimer.setTime(this.gameSettings.getLobbyLength());
                this.gameService.broadcast(this.gameService.getMessage("messages.lobby-cant-start"));
                return;
            }

            if (!this.gameService.startMatch()) {
                this.gameTimer.setTime(this.gameSettings.getLobbyLength());
                this.gameService.broadcast(TextUtils.translate("&cNo playable map. Check worlds and spawns."));
            }
            return;
        }

        if (currentTime % 30 == 0) {
        }
        if (currentTime <= 5 || currentTime == 10 || currentTime == 15 || currentTime == 30 || currentTime == 60) {
            this.gameService.broadcast(this.gameService.getMessage("messages.lobby-count"));
        }
    }
}

package net.survivalgames.opensg.module.game.task;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.common.network.NetworkBrand;
import net.survivalgames.opensg.module.game.GameService;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.game.model.GameSettings;
import net.survivalgames.opensg.module.game.model.GameTimer;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class PreDeathmatchTask extends BukkitRunnable {

    private final OpenSG plugin;
    private final GameService gameService;
    private final GameTimer gameTimer;
    private final GameSettings gameSettings;

    public PreDeathmatchTask(OpenSG plugin) {
        this.plugin = plugin;
        this.gameService = plugin.getGameService();
        this.gameTimer = this.gameService.getGameTimer();
        this.gameSettings = this.gameService.getGameSettings();
        this.gameTimer.setTime(this.gameSettings.getPreDeathmatchTime());
    }

    public void run() {
        int currentTime = this.gameTimer.decrement();
        if (currentTime == 60 || currentTime == 30 || currentTime == 15 || currentTime == 10 || (currentTime >= 1 && currentTime <= 5)) {
            this.gameService.broadcast(TextUtils.translate("&d&l" + NetworkBrand.NAME + " &7» &fDeathmatch starts in &d" + currentTime + "&f second" + (currentTime == 1 ? "" : "s") + "!"));
        }
        if (currentTime == 0) {
            this.gameService.setGameState(GameState.DEATHMATCH);
        }
    }
}

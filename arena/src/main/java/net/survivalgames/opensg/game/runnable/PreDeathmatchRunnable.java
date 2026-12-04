package net.survivalgames.opensg.game.runnable;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.game.settings.GameSettings;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.game.timer.GameTimer;
import org.bukkit.scheduler.BukkitRunnable;

public class PreDeathmatchRunnable extends BukkitRunnable {

    private final SGPlugin plugin;
    private final GameHandler gameHandler;
    private final GameTimer gameTimer;
    private final GameSettings gameSettings;

    public PreDeathmatchRunnable(SGPlugin plugin) {
        this.plugin = plugin;
        this.gameHandler = plugin.getGameHandler();
        this.gameTimer = gameHandler.getGameTimer();
        this.gameSettings = gameHandler.getGameSettings();

        gameTimer.setTime(gameSettings.getPreDeathmatchTime());
        //Initialize all data
    }

    public void run() {
        int currentTime = gameTimer.decrement();
        if (currentTime == 60 || currentTime == 30 || currentTime == 15 || currentTime == 10 || (currentTime >= 1 && currentTime <= 5)) {
            gameHandler.broadcast("§d§l" + network.settings.NetworkBrand.NAME + " §7» §fDeathmatch starts in §d" + currentTime + "§f second" + (currentTime == 1 ? "" : "s") + "!");
        }


        //Switch to pregame
        if (currentTime == 0) {
            gameHandler.setGameState(GameState.DEATHMATCH);
        }
    }



}

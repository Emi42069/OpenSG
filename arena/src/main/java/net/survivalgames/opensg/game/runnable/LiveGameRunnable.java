package net.survivalgames.opensg.game.runnable;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.game.settings.GameSettings;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.game.timer.GameTimer;
import org.bukkit.scheduler.BukkitRunnable;

public class LiveGameRunnable extends BukkitRunnable {

    private final SGPlugin plugin;
    private final GameHandler gameHandler;
    private final GameTimer gameTimer;
    private final GameSettings gameSettings;

    public LiveGameRunnable(SGPlugin plugin) {
        this.plugin = plugin;
        this.gameHandler = plugin.getGameHandler();
        this.gameTimer = gameHandler.getGameTimer();
        this.gameSettings = gameHandler.getGameSettings();

        gameTimer.setTime(gameSettings.getLiveGameLength());
        //Initialize all data
    }

    public void run() {
        int currentTime = gameTimer.decrement();

        //Switch to pregame
        if (currentTime <= 0 || (gameHandler.getPlayerList().size() >= 2 && gameHandler.getPlayerList().size() <= plugin.getAdminPanel().getDMPlayers())) {
            gameHandler.setGameState(GameState.PREDEATHMATCH);
        }
    }



}

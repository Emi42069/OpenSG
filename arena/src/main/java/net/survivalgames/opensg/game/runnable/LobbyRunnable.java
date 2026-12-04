package net.survivalgames.opensg.game.runnable;

import lombok.Getter;
import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.game.settings.GameSettings;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.game.timer.GameTimer;
import net.survivalgames.opensg.lang.LanguageHandler;
import net.survivalgames.opensg.map.SGMap;
import net.survivalgames.opensg.util.Pair;
import net.survivalgames.opensg.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class LobbyRunnable extends BukkitRunnable {

    private final SGPlugin plugin;
    private final GameHandler gameHandler;
    private final GameTimer gameTimer;
    private final GameSettings gameSettings;
    private final LanguageHandler languageHandler;

    public LobbyRunnable(SGPlugin plugin) {
        this.plugin = plugin;
        this.gameHandler = plugin.getGameHandler();
        this.gameTimer = gameHandler.getGameTimer();
        this.gameSettings = gameHandler.getGameSettings();
        this.languageHandler = plugin.getLanguageHandler();

        gameTimer.setTime(gameSettings.getLobbyLength());
        //Initialize all data
    }

    public void run() {
        if (plugin.getMapEditor().active() || plugin.getMapHandler().getPoolMaps().isEmpty()) return;
        int currentTime = gameTimer.decrement();

        if (currentTime == 0) {
            if (gameSettings.getMinimumPlayers() > gameHandler.getPlayerList().size()) {
                gameTimer.setTime(gameSettings.getLobbyLength());
                gameHandler.broadcast(gameHandler.getMessage("messages.lobby-cant-start"));
                return;
            }
            if (!gameHandler.startMatch()) {
                gameTimer.setTime(gameSettings.getLobbyLength());
                gameHandler.broadcast("§cNo playable map. Check worlds and spawns.");
            }
            return;
        }

        //Show vote messages
        if (currentTime % 30 == 0) {
            //broadcast("lobby-votes");
        }

        if (currentTime <= 5 || currentTime == 10 || currentTime == 15 || currentTime == 30 || currentTime == 60) {
            gameHandler.broadcast(gameHandler.getMessage("messages.lobby-count"));
        }
    }



}

package net.survivalgames.opensg.game.runnable;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.game.settings.GameSettings;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.game.timer.GameTimer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public class PreGameRunnable extends BukkitRunnable {

    private final SGPlugin plugin;
    private final GameHandler gameHandler;
    private final GameTimer gameTimer;
    private final GameSettings gameSettings;

    public PreGameRunnable(SGPlugin plugin) {
        this.plugin = plugin;
        this.gameHandler = plugin.getGameHandler();
        this.gameTimer = gameHandler.getGameTimer();
        this.gameSettings = gameHandler.getGameSettings();

        gameTimer.setTime(gameSettings.getPreGameLength());
        //Initialize all data
    }

    private boolean firstTick = true;
    public void run() {
        if (firstTick) {
            firstTick = false;
            net.survivalgames.opensg.map.SGMap map = plugin.getMapHandler().getSelectedMap();
            if (map != null) {
                java.util.List<java.util.UUID> online = new java.util.ArrayList<>();
                for (java.util.UUID id : gameHandler.getPlayerList()) if (Bukkit.getPlayer(id) != null) online.add(id);
                if (online.size() > map.getSpawnPoints().size()) { gameHandler.reinit(); return; }
                gameHandler.assignSpawns(map.getSpawnPoints(), online);
                for (java.util.UUID id : online) {
                    org.bukkit.entity.Player player = Bukkit.getPlayer(id);
                    if (player != null && !map.getSpawnPoints().isEmpty()) {
                        net.survivalgames.opensg.listener.player.GhostProtection.reset(player);
                        player.teleport(gameHandler.assignedSpawn(id));
                    }
                }
            }
        }
        int currentTime = gameTimer.decrement();
        if (currentTime == 60 || currentTime == 30 || currentTime == 15 || currentTime == 10 || (currentTime >= 1 && currentTime <= 5)) {
            gameHandler.broadcast("§d§l" + network.settings.NetworkBrand.NAME + " §7» §fThe game starts in §d" + currentTime + "§f second" + (currentTime == 1 ? "" : "s") + "!");
        }


        if (currentTime <= 0) {
            gameHandler.setGameState(GameState.LIVEGAME);
            for (java.util.UUID id : gameHandler.getPlayerList()) {
                Player player = Bukkit.getPlayer(id);
                if (player == null) continue;
                player.playSound(player.getLocation(), Sound.LEVEL_UP, 1.0f, 1.0f);
                player.sendMessage("§d§l" + network.settings.NetworkBrand.NAME + " §7» §d§lGO! §fThe Survival Games have begun!");
            }
        } else if (currentTime == 10 || (currentTime >= 1 && currentTime <= 5)) {
            float pitch = currentTime == 10 ? 0.8f : 0.8f + (5 - currentTime) * 0.2f;
            for (java.util.UUID id : gameHandler.getPlayerList()) {
                Player player = Bukkit.getPlayer(id);
                if (player != null) player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, pitch);
            }
        }
    }



}

package net.survivalgames.opensg.game;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.runnable.*;
import net.survivalgames.opensg.game.settings.GameSettings;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.game.timer.GameTimer;
import net.survivalgames.opensg.game.updater.IUpdater;
import net.survivalgames.opensg.game.updater.SidebarUpdater;
import net.survivalgames.opensg.lang.LanguageHandler;
import net.survivalgames.opensg.util.Pair;
import net.survivalgames.opensg.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class GameHandler {

    private final SGPlugin plugin;
    private BukkitRunnable currentRunnable;
    @Getter private UUID winnerId;
    @Getter private String winnerName;
    private final java.util.Map<UUID,Integer> startRatings = new java.util.HashMap<>();
    private final java.util.Map<UUID,String> rankedNames = new java.util.HashMap<>();
    private boolean forced;
    private boolean dmCountdown;
    public boolean isDmCountdown() { return dmCountdown; }
    public void setDmCountdown(boolean active) { dmCountdown = active; }
    private final java.util.Map<UUID,Integer> matchKills = new java.util.HashMap<>();

    private final java.util.Map<UUID, org.bukkit.Location> assignedSpawns = new java.util.HashMap<>();
    public org.bukkit.Location assignedSpawn(UUID id) { return assignedSpawns.get(id); }
    public void assignSpawns(java.util.List<org.bukkit.Location> candidates, java.util.List<UUID> players) {
        assignedSpawns.clear();
        java.util.List<org.bukkit.Location> remaining = new ArrayList<>(candidates);
        java.util.Collections.shuffle(remaining);
        java.util.List<org.bukkit.Location> selected = new ArrayList<>();
        if (players.size() > remaining.size()) throw new IllegalArgumentException("Insufficient arena spawns");
        while (selected.size() < players.size()) {
            int best = 0; double bestDistance = -1;
            for (int i = 0; i < remaining.size(); i++) {
                double nearest = Double.POSITIVE_INFINITY;
                for (org.bukkit.Location other : selected) nearest = Math.min(nearest, remaining.get(i).distanceSquared(other));
                if (nearest > bestDistance) { bestDistance = nearest; best = i; }
            }
            selected.add(remaining.remove(best));
        }
        java.util.Collections.shuffle(selected);
        for (int i = 0; i < players.size(); i++) assignedSpawns.put(players.get(i), selected.get(i).clone());
    }

    private final java.util.Map<UUID,Integer> displayRatings = new java.util.concurrent.ConcurrentHashMap<>();
    public boolean loadDisplayRating(UUID id) { displayRatings.remove(id); try { displayRatings.put(id,new net.survivalgames.opensg.stats.RatingStore(plugin.getStatsHandler()).get(id)); return true; } catch(Exception ex) { plugin.getLogger().warning("Rating read failed: "+ex); return false; } }
    public int matchRating(UUID id) { return displayRatings.getOrDefault(id, 1400); }
    public int matchKillCount(UUID id) { return matchKills.getOrDefault(id, 0); }
    public void recordKill(UUID id) { matchKills.merge(id, 1, Integer::sum); }
    public boolean isCombat() { return gameState == GameState.LIVEGAME || gameState == GameState.PREDEATHMATCH || gameState == GameState.DEATHMATCH; }
    public void checkWinner() {
        if (!isCombat()) return;
        // Remove stale disconnected players before deciding the winner.
        playerList.removeIf(id -> {
            Player p = Bukkit.getPlayer(id);
            return p == null || !p.isOnline();
        });
        if (playerList.size() <= 1) finishMatch();
    }
    public void finishMatch() {
        if (!isCombat()) return;
        // At the DM time limit a surviving tribute must win, even on a tie.
        // Highest match kills, then remaining health, then stable UUID tie-break.
        winnerId = playerList.stream().filter(id -> {
            Player candidate = Bukkit.getPlayer(id);
            return candidate != null && candidate.isOnline() && !candidate.isDead();
        }).sorted((a,b) -> {
            int cmp = Integer.compare(matchKills.getOrDefault(b,0), matchKills.getOrDefault(a,0));
            if (cmp != 0) return cmp;
            Player pa=Bukkit.getPlayer(a), pb=Bukkit.getPlayer(b);
            cmp = Double.compare(pb.getHealth(), pa.getHealth());
            return cmp != 0 ? cmp : a.compareTo(b);
        }).findFirst().orElse(null);
        Player winner = winnerId == null ? null : Bukkit.getPlayer(winnerId);
        winnerName = winner == null ? null : net.survivalgames.opensg.DisguiseRenderer.name(winner);
        if (winner != null) plugin.getStatsHandler().addWin(winnerId);
        final UUID result = winnerId;
        final java.util.Map<UUID,Integer> ratings = new java.util.HashMap<>(startRatings), kills = new java.util.HashMap<>(matchKills);
        final java.util.Map<UUID,String> names = new java.util.HashMap<>(rankedNames);
        if (!ratings.isEmpty()) plugin.getStatsHandler().queueRating(() -> {
            net.survivalgames.opensg.stats.RatingStore store = new net.survivalgames.opensg.stats.RatingStore(plugin.getStatsHandler());
            for (UUID id : ratings.keySet()) try {
                int[] r = store.apply(id,names.get(id),ratings.get(id),kills.getOrDefault(id,0),id.equals(result));
                displayRatings.put(id,r[1]);
                if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, () -> { Player p = Bukkit.getPlayer(id); if(p!=null) p.sendMessage("§d" + network.settings.NetworkBrand.NAME + " §7| Rating: §f"+r[0]+" §7-> §d"+r[1]+" §7("+(r[1]>=r[0]?"+":"")+(r[1]-r[0])+")"); });
            } catch(Exception ex){plugin.getLogger().warning("Rating save failed for "+id+": "+ex);}
        });
        plugin.getStatsHandler().saveAsync();
        plugin.getWaterClutch().openForWinner(winnerId);
        setGameState(GameState.POSTGAME);
        int seconds = gameTimer.getCurrentTime();
        String map = plugin.getMapHandler().getSelectedMap() == null ? "Unknown" : TextUtil.translate(plugin.getMapHandler().getSelectedMap().getDisplayName());
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage("§8§m--------------------------------");
            p.sendMessage("§d§l" + network.settings.NetworkBrand.NAME + " §7- §fGame Over");
            p.sendMessage("§fWinner: §a" + (winnerName == null ? "None" : winnerName));
            p.sendMessage("§fMap: §f" + map);
            if (winnerName != null) p.sendMessage("§fWinner kills: §c" + matchKills.getOrDefault(winnerId, 0));
            p.sendMessage("§7Returning to Hub in " + seconds + " seconds...");
            p.sendMessage("§8§m--------------------------------");
        }
    }
    @Getter private GameState gameState;
    @Getter private GameTimer gameTimer;
    @Getter private GameSettings gameSettings;

    @Getter private ArrayList<UUID> tributeList = new ArrayList<>();
    @Getter private ArrayList<UUID> spectatorList = new ArrayList<>();
    @Getter private ArrayList<UUID> playerList = new ArrayList<>();

    private final ArrayList<IUpdater> updaterList = new ArrayList<>();

    public GameHandler(SGPlugin plugin) {
        this.plugin = plugin;
    }

    public void init() { //Used as init, but also used as reinit
        this.gameTimer = new GameTimer();
        this.gameSettings = new GameSettings();
        plugin.getAdminPanel().applySettings(gameSettings);
        setGameState(GameState.LOBBY);

        updaterList.add(new SidebarUpdater());

        //Please remember to change this to a better method
        //I also dont want this to be reinit'd every time, can probably put this in the constructor
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            updaterList.forEach(updater -> updater.update(plugin));
        }, 20L, 20L);
    }

    public void setGameState(GameState newState) {
        if (newState == GameState.LOBBY) plugin.getWaterClutch().closeEntries();
        if (newState == GameState.LIVEGAME) {
            startRatings.clear(); rankedNames.clear();
            for(UUID id:playerList) plugin.getStatsHandler().addGamePlayed(id);
            if (!forced && plugin.getConfig().getBoolean("ranked.enabled") && playerList.size() >= plugin.getConfig().getInt("ranked.min-players")) {
                for(UUID id:playerList){Player p=Bukkit.getPlayer(id); if(p!=null && displayRatings.containsKey(id)){startRatings.put(id,displayRatings.get(id));rankedNames.put(id,p.getName());}}
            }
        }
        if (newState != GameState.LOBBY && plugin.getLobbyProtection() != null) plugin.getLobbyProtection().clearLobbyModes();
        dmCountdown = false;
        gameState = newState;
        if (newState == GameState.PREDEATHMATCH) Bukkit.broadcastMessage("§c§l" + network.settings.NetworkBrand.NAME + " §7| Deathmatch is approaching!");
        if (newState == GameState.DEATHMATCH) Bukkit.broadcastMessage("§c§l" + network.settings.NetworkBrand.NAME + " §7| Teleporting to Deathmatch!");

        if (currentRunnable != null)
            Bukkit.getScheduler().cancelTask(currentRunnable.getTaskId());
        currentRunnable=null;
        plugin.getAdminPanel().onStateChange(newState);

        switch(newState) {
            case LOBBY:
                currentRunnable = new LobbyRunnable(plugin); break;
            case PREGAME:
                currentRunnable = new PreGameRunnable(plugin); break;
            case LIVEGAME:
                currentRunnable = new LiveGameRunnable(plugin); break;
            case PREDEATHMATCH:
                currentRunnable = new PreDeathmatchRunnable(plugin); break;
            case DEATHMATCH:
                currentRunnable = new DeathmatchRunnable(plugin); break;
            case POSTGAME:
                currentRunnable = new PostGameRunnable(plugin); break;
            case CLEANUP:
                currentRunnable = new CleanupRunnable(plugin); break;
        }

        if (currentRunnable != null)
            currentRunnable.runTaskTimer(plugin, 0L, 20L);
    }

    /** Called at end of cleanup — resets per-game state and goes back to LOBBY */
    public void reinit() {
        Bukkit.getOnlinePlayers().forEach(p -> {p.closeInventory(); if(p.isDead()) p.spigot().respawn(); plugin.getLobbyProtection().returnToLobby(p); net.survivalgames.opensg.listener.player.GhostProtection.reset(p);});
        plugin.getLootHandler().end();
        if(!plugin.getArenaWorldManager().release()) {setGameState(GameState.CLEANUP); return;}
        assignedSpawns.clear();
        winnerId = null; winnerName = null; matchKills.clear(); startRatings.clear(); rankedNames.clear(); forced=false;
        tributeList.clear();
        spectatorList.clear();
        playerList.clear();
        Bukkit.getOnlinePlayers().forEach(p -> playerList.add(p.getUniqueId()));
        // rebuild vote pool for next game
        plugin.getMapHandler().buildPool();
        plugin.getAdminPanel().applySettings(gameSettings);
        setGameState(GameState.LOBBY);
        // give fresh vote items to everyone still online
        Bukkit.getOnlinePlayers().forEach(p -> {
            plugin.getLobbyProtection().returnToLobby(p);
            plugin.getVoteManager().giveVoteItems(p);
        });
    }

    public boolean forceStart() {
        if (gameState != GameState.LOBBY || playerList.isEmpty()) return false;
        forced=true; boolean started=startMatch(); if(!started) forced=false; return started;
    }

    public boolean startMatch() {
        if (plugin.getMapEditor().active() || gameState != GameState.LOBBY || playerList.isEmpty() || playerList.size() > gameSettings.getMaximumPlayers()) return false;
        net.survivalgames.opensg.map.SGMap map = plugin.getMapHandler().resolveWinner();
        if (map == null || plugin.getArenaWorldManager().getActive()!=null) return false;
        final java.nio.file.Path source=plugin.getMapHandler().source(map);
        setGameState(GameState.LOADING);
        broadcast("§fPreparing arena...");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            java.nio.file.Path copy=null;
            try {copy=plugin.getArenaWorldManager().copy(source);} catch(Exception e){plugin.getLogger().warning("Arena copy failed: "+e);}
            final java.nio.file.Path ready=copy;
            if(!plugin.isEnabled()) return; // orphan cleaned on next startup
            Bukkit.getScheduler().runTask(plugin, () -> {
                if(ready==null || gameState!=GameState.LOADING || playerList.isEmpty() || playerList.size()>gameSettings.getMaximumPlayers()) {
                    if(ready!=null) Bukkit.getScheduler().runTaskAsynchronously(plugin,()->plugin.getArenaWorldManager().discard(ready));
                    reinit(); return;
                }
                try {
                    org.bukkit.World world=plugin.getArenaWorldManager().activate(ready);
                    net.survivalgames.opensg.editor.ChestBlocks.apply(plugin,map,world);
                    net.survivalgames.opensg.editor.BuildBlocks.apply(plugin,map,world);
                    for(org.bukkit.Location spawn:map.getSpawnPoints())spawn.setWorld(world);
                    world.setStorm(false); world.setThundering(false);
                    world.setWeatherDuration(Integer.MAX_VALUE); world.setThunderDuration(Integer.MAX_VALUE);
                    plugin.getLootHandler().begin(map);
                    Bukkit.getOnlinePlayers().forEach(p -> plugin.getVoteManager().clearVoteItems(p));
                    broadcast("§dMap: §f" + TextUtil.translate(map.getDisplayName()));
                    setGameState(GameState.PREGAME);
                } catch(RuntimeException ex){plugin.getLogger().warning("Arena activation failed: "+ex); reinit();}
            });
        });
        return true;
    }

    public void broadcast(String message) {
        getPlayerList()
            .stream()
            .map(Bukkit::getPlayer)
            .forEach(player -> send(player, message));
    }

    public void send(Player player, String message) {
        String finalMessage = gameTimer.formatAnnouncement(message
                .replace("%prefix%", getMessage("messages.prefix")));

        if (player != null) player.sendMessage(TextUtil.translate(finalMessage));
    }

    public String getMessage(String messagePath) {
        LanguageHandler languageHandler = plugin.getLanguageHandler();
        FileConfiguration fileConfiguration = languageHandler.getLanguageFile(LanguageHandler.DEFAULT_LANGUAGE);

        return fileConfiguration.getString(messagePath);
    }
}

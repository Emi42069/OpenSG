package net.survivalgames.opensg.module.game;

import lombok.Getter;
import lombok.Setter;
import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.common.network.NetworkBrand;
import net.survivalgames.opensg.module.disguise.DisguiseService;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.game.model.GameSettings;
import net.survivalgames.opensg.module.game.model.GameTimer;
import net.survivalgames.opensg.module.game.task.CleanupTask;
import net.survivalgames.opensg.module.game.task.DeathmatchTask;
import net.survivalgames.opensg.module.game.task.LiveGameTask;
import net.survivalgames.opensg.module.game.task.LobbyTask;
import net.survivalgames.opensg.module.game.task.PostGameTask;
import net.survivalgames.opensg.module.game.task.PreDeathmatchTask;
import net.survivalgames.opensg.module.game.task.PreGameTask;
import net.survivalgames.opensg.module.game.updater.SidebarUpdater;
import net.survivalgames.opensg.module.game.updater.Updater;
import net.survivalgames.opensg.module.language.LanguageService;
import net.survivalgames.opensg.module.map.BuildBlockUtils;
import net.survivalgames.opensg.module.map.ChestBlockUtils;
import net.survivalgames.opensg.module.map.SGMap;
import net.survivalgames.opensg.module.stats.StatsService;
import net.survivalgames.opensg.module.stats.repository.RatingStore;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAchievementAwardedEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @author EthsMC
 * @since 11/12/2024
 */
public class GameService {

    private final OpenSG plugin;

    private final Random random = new Random();

    private BukkitRunnable currentRunnable;

    @Getter
    private UUID winnerId;
    @Getter
    private String winnerName;

    private final Map<UUID, Integer> startRatings = new HashMap<>();
    private final Map<UUID, String> rankedNames = new HashMap<>();
    private boolean forced;

    @Getter
    @Setter
    private boolean dmCountdown;

    private final Map<UUID, Integer> matchKills = new HashMap<>();
    private final Map<UUID, Location> assignedSpawns = new HashMap<>();

    public Location assignedSpawn(UUID id) {
        return this.assignedSpawns.get(id);
    }

    public void assignSpawns(List<Location> candidates, List<UUID> players) {
        this.assignedSpawns.clear();
        List<Location> remaining = new ArrayList<>(candidates);
        Collections.shuffle(remaining);
        List<Location> selected = new ArrayList<>();
        if (players.size() > remaining.size()) {
            throw new IllegalArgumentException("Insufficient arena spawns");
        }

        while (selected.size() < players.size()) {
            int best = 0;
            double bestDistance = -1;

            for (int i = 0; i < remaining.size(); i++) {
                double nearest = Double.POSITIVE_INFINITY;
                for (Location other : selected) {
                    nearest = Math.min(nearest, remaining.get(i).distanceSquared(other));
                }

                if (nearest > bestDistance) {
                    bestDistance = nearest;
                    best = i;
                }
            }

            selected.add(remaining.remove(best));
        }

        Collections.shuffle(selected);
        for (int i = 0; i < players.size(); i++) {
            this.assignedSpawns.put(players.get(i), selected.get(i).clone());
        }
    }

    private final Map<UUID, Integer> displayRatings = new ConcurrentHashMap<>();

    public boolean loadDisplayRating(UUID id) {
        this.displayRatings.remove(id);
        try {
            this.displayRatings.put(id, new RatingStore(this.plugin.getStatsService()).get(id));
            return true;
        } catch (Exception exception) {
            this.plugin.getLogger().warning("Rating read failed: " + exception);
            return false;
        }
    }

    public int matchRating(UUID id) {
        return this.displayRatings.getOrDefault(id, 1400);
    }

    public int matchKillCount(UUID id) {
        return this.matchKills.getOrDefault(id, 0);
    }

    public void recordKill(UUID id) {
        this.matchKills.merge(id, 1, Integer::sum);
    }

    public void handleDeath(PlayerDeathEvent event) {
        if (!isCombat()) {
            return;
        }

        StatsService stats = this.plugin.getStatsService();
        Player dead = event.getEntity();
        Player killer = dead.getKiller();
        if (!this.playerList.contains(dead.getUniqueId())) {
            return;
        }

        event.setKeepInventory(false);
        event.setKeepLevel(false);
        event.setDroppedExp(0);
        event.setDeathMessage(null);
        stats.addDeath(dead.getUniqueId());
        this.playerList.remove(dead.getUniqueId());
        this.spectatorList.add(dead.getUniqueId());
        Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (dead.isOnline() && (isCombat() || this.gameState == GameState.POSTGAME)) {
                if (dead.isDead()) {
                    dead.spigot().respawn();
                }
                this.plugin.getSpectatorService().enter(dead);
                dead.sendMessage(TextUtils.translate("&cYou were eliminated!"));
            }
        });
        if (killer != null && !killer.equals(dead) && this.playerList.contains(killer.getUniqueId())) {
            stats.addKill(killer.getUniqueId());
            recordKill(killer.getUniqueId());
            this.plugin.getKillEffectService().play(killer, dead.getLocation());
            killer.sendMessage(TextUtils.translate("&aKill! &7(+" + stats.get(killer.getUniqueId()).getKills() + " total)"));
        }
        Bukkit.broadcastMessage(TextUtils.translate("&c☠ &f" + DisguiseService.name(dead) + (killer != null && !killer.equals(dead) ? " &7was killed by &f" + DisguiseService.name(killer) : " &7died") + " &8(" + this.playerList.size() + " remaining)"));
        checkWinner();
    }

    public void handleArmorWear(PlayerItemDamageEvent event) {
        Player player = event.getPlayer();

        if (!isCombat() || this.dmCountdown || !this.playerList.contains(player.getUniqueId()) || !player.getWorld().equals(this.plugin.getArenaWorldService().getActive())) {
            return;
        }

        String type = event.getItem().getType().name();
        if (!(type.endsWith("_HELMET") || type.endsWith("_CHESTPLATE") || type.endsWith("_LEGGINGS") || type.endsWith("_BOOTS"))) {
            return;
        }

        double multiplier = this.plugin.getConfig().getDouble("armor-durability.damage-multiplier", 0.5);
        if (!Double.isFinite(multiplier)) {
            multiplier = 0.5;
        }
        double scaled = event.getDamage() * Math.max(0.0, Math.min(1.0, multiplier));
        int damage = (int)Math.floor(scaled);
        if (this.random.nextDouble() < scaled - damage) {
            damage++;
        }
        if (damage == 0) {
            event.setCancelled(true);
        } else {
            event.setDamage(damage);
        }
    }

    public void handleHunger(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player) || !isCombat()) {
            return;
        }

        Player player = (Player)event.getEntity();
        if (this.spectatorList.contains(player.getUniqueId())) {
            return;
        }

        if (event.getFoodLevel() < player.getFoodLevel() && this.random.nextBoolean()) {
            event.setCancelled(true);
        }
    }

    public void handleAchievement(PlayerAchievementAwardedEvent event) {
        event.setCancelled(true);
    }

    public void handleRain(WeatherChangeEvent event) {
        if (event.toWeatherState() && event.getWorld().equals(this.plugin.getArenaWorldService().getActive())) {
            event.setCancelled(true);
        }
    }

    public void handleThunder(ThunderChangeEvent event) {
        if (event.toThunderState() && event.getWorld().equals(this.plugin.getArenaWorldService().getActive())) {
            event.setCancelled(true);
        }
    }

    public boolean isCombat() {
        return this.gameState == GameState.LIVEGAME || this.gameState == GameState.PREDEATHMATCH || this.gameState == GameState.DEATHMATCH;
    }

    public void checkWinner() {
        if (!isCombat()) {
            return;
        }

        this.playerList.removeIf(id -> {
            Player p = Bukkit.getPlayer(id);
            return p == null || !p.isOnline();
        });
        if (this.playerList.size() <= 1) {
            finishMatch();
        }
    }

    public void finishMatch() {
        if (!isCombat()) {
            return;
        }

        this.winnerId = this.playerList.stream().filter(id -> {
                                                    Player candidate = Bukkit.getPlayer(id);
                                                    return candidate != null && candidate.isOnline() && !candidate.isDead();
                                                })
                                .sorted((a, b) -> {
                                    int cmp = Integer.compare(this.matchKills.getOrDefault(b, 0), this.matchKills.getOrDefault(a, 0));

                                    if (cmp != 0) {
                                        return cmp;
                                    }

                                    Player pa = Bukkit.getPlayer(a), pb = Bukkit.getPlayer(b);
                                    cmp = Double.compare(pb.getHealth(), pa.getHealth());
                                    return cmp != 0 ? cmp : a.compareTo(b);
                                })
                                .findFirst()
                                .orElse(null);
        Player winner = this.winnerId == null ? null : Bukkit.getPlayer(this.winnerId);
        this.winnerName = winner == null ? null : DisguiseService.name(winner);
        if (winner != null) {
            this.plugin.getStatsService().addWin(this.winnerId);
        }
        UUID result = this.winnerId;
        Map<UUID, Integer> ratings = new HashMap<>(this.startRatings), kills = new HashMap<>(this.matchKills);
        Map<UUID, String> names = new HashMap<>(this.rankedNames);
        if (!ratings.isEmpty()) {
            this.plugin.getStatsService().queueRating(() -> {
                RatingStore store = new RatingStore(this.plugin.getStatsService());
                for (UUID id : ratings.keySet())
                    try {
                        int[] r = store.apply(id, names.get(id), ratings.get(id), kills.getOrDefault(id, 0), id.equals(result));
                        this.displayRatings.put(id, r[1]);
                        if (this.plugin.isEnabled()) {
                            Bukkit.getScheduler().runTask(this.plugin, () -> {
                                Player p = Bukkit.getPlayer(id);
                                if (p != null) {
                                    p.sendMessage(TextUtils.translate("&d" + NetworkBrand.NAME + " &7| Rating: &f" + r[0] + " &7-> &d" + r[1] + " &7(" + (r[1] >= r[0] ? "+" : "") + (r[1] - r[0]) + ")"));
                                }
                            });
                        }
                    } catch (Exception exception) {
                        this.plugin.getLogger().warning("Rating save failed for " + id + ": " + exception);
                    }
            });
        }
        this.plugin.getStatsService().saveAsync();
        this.plugin.getWaterClutchService().openForWinner(this.winnerId);
        setGameState(GameState.POSTGAME);
        int seconds = this.gameTimer.getCurrentTime();
        String map = this.plugin.getMapService().getSelectedMap() == null ? "Unknown" : TextUtils.translate(this.plugin.getMapService().getSelectedMap().getDisplayName());
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(TextUtils.translate("&8&m--------------------------------"));
            p.sendMessage(TextUtils.translate("&d&l" + NetworkBrand.NAME + " &7- &fGame Over"));
            p.sendMessage(TextUtils.translate("&fWinner: &a" + (this.winnerName == null ? "None" : this.winnerName)));
            p.sendMessage(TextUtils.translate("&fMap: &f" + map));
            if (this.winnerName != null) {
                p.sendMessage(TextUtils.translate("&fWinner kills: &c" + this.matchKills.getOrDefault(this.winnerId, 0)));
            }
            p.sendMessage(TextUtils.translate("&7Returning to Hub in " + seconds + " seconds..."));
            p.sendMessage(TextUtils.translate("&8&m--------------------------------"));
        }
    }

    @Getter
    private GameState gameState;
    @Getter
    private GameTimer gameTimer;
    @Getter
    private GameSettings gameSettings;
    @Getter
    private List<UUID> tributeList = new ArrayList<>();
    @Getter
    private List<UUID> spectatorList = new ArrayList<>();
    @Getter
    private List<UUID> playerList = new ArrayList<>();

    private final List<Updater> updaterList = new ArrayList<>();

    public GameService(OpenSG plugin) {
        this.plugin = plugin;
    }

    public void init() {
        this.gameTimer = new GameTimer();
        this.gameSettings = new GameSettings();
        this.plugin.getAdminService().applySettings(this.gameSettings);
        setGameState(GameState.LOBBY);
        this.updaterList.add(new SidebarUpdater());
        Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            this.updaterList.forEach(updater -> updater.update(this.plugin));
        }, 20L, 20L);
    }

    public void setGameState(GameState newState) {
        if (newState == GameState.LOBBY) {
            this.plugin.getWaterClutchService().closeEntries();
        }
        if (newState == GameState.LIVEGAME) {
            this.startRatings.clear();
            this.rankedNames.clear();
            for (UUID id : this.playerList) {
                this.plugin.getStatsService().addGamePlayed(id);
            }

            if (!this.forced && this.plugin.getConfig().getBoolean("ranked.enabled") && this.playerList.size() >= this.plugin.getConfig().getInt("ranked.min-players")) {
                for (UUID id : this.playerList) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null && this.displayRatings.containsKey(id)) {
                        this.startRatings.put(id, this.displayRatings.get(id));
                        this.rankedNames.put(id, p.getName());
                    }
                }
            }
        }
        if (newState != GameState.LOBBY && this.plugin.getLobbyService() != null) {
            this.plugin.getLobbyService().clearLobbyModes();
        }
        this.dmCountdown = false;
        this.gameState = newState;
        if (newState == GameState.PREDEATHMATCH) {
            Bukkit.broadcastMessage(TextUtils.translate("&c&l" + NetworkBrand.NAME + " &7| Deathmatch is approaching!"));
        }
        if (newState == GameState.DEATHMATCH) {
            Bukkit.broadcastMessage(TextUtils.translate("&c&l" + NetworkBrand.NAME + " &7| Teleporting to Deathmatch!"));
        }
        if (this.currentRunnable != null) {
            Bukkit.getScheduler().cancelTask(this.currentRunnable.getTaskId());
        }
        this.currentRunnable = null;
        this.plugin.getAdminService().handleStateChange(newState);
        switch (newState) {
        case LOBBY:
            this.currentRunnable = new LobbyTask(this.plugin);
            break;
        case PREGAME:
            this.currentRunnable = new PreGameTask(this.plugin);
            break;
        case LIVEGAME:
            this.currentRunnable = new LiveGameTask(this.plugin);
            break;
        case PREDEATHMATCH:
            this.currentRunnable = new PreDeathmatchTask(this.plugin);
            break;
        case DEATHMATCH:
            this.currentRunnable = new DeathmatchTask(this.plugin);
            break;
        case POSTGAME:
            this.currentRunnable = new PostGameTask(this.plugin);
            break;
        case CLEANUP:
            this.currentRunnable = new CleanupTask(this.plugin);
            break;
        }
        if (this.currentRunnable != null) {
            this.currentRunnable.runTaskTimer(this.plugin, 0L, 20L);
        }
    }

    public void reinit() {
        Bukkit.getOnlinePlayers().forEach(p -> {
            p.closeInventory();
            if (p.isDead()) {
                p.spigot().respawn();
            }
            this.plugin.getLobbyService().returnToLobby(p);
            this.plugin.getSpectatorService().reset(p);
        });
        this.plugin.getLootService().end();
        if (!this.plugin.getArenaWorldService().release()) {
            setGameState(GameState.CLEANUP);
            return;
        }

        this.assignedSpawns.clear();
        this.winnerId = null;
        this.winnerName = null;
        this.matchKills.clear();
        this.startRatings.clear();
        this.rankedNames.clear();
        this.forced = false;
        this.tributeList.clear();
        this.spectatorList.clear();
        this.playerList.clear();
        Bukkit.getOnlinePlayers().forEach(p -> this.playerList.add(p.getUniqueId()));
        this.plugin.getMapService().buildPool();
        this.plugin.getAdminService().applySettings(this.gameSettings);
        setGameState(GameState.LOBBY);
        Bukkit.getOnlinePlayers().forEach(p -> {
            this.plugin.getLobbyService().returnToLobby(p);
            this.plugin.getVoteService().giveVoteItems(p);
        });
    }

    public boolean forceStart() {
        if (this.gameState != GameState.LOBBY || this.playerList.isEmpty()) {
            return false;
        }

        this.forced = true;
        boolean started = startMatch();
        if (!started) {
            this.forced = false;
        }

        return started;
    }

    public boolean startMatch() {
        if (this.plugin.getMapEditorService().active() || this.gameState != GameState.LOBBY || this.playerList.isEmpty() || this.playerList.size() > this.gameSettings.getMaximumPlayers()) {
            return false;
        }

        SGMap map = this.plugin.getMapService().resolveWinner();
        if (map == null || this.plugin.getArenaWorldService().getActive() != null) {
            return false;
        }

        Path source = this.plugin.getMapService().source(map);
        setGameState(GameState.LOADING);
        broadcast(TextUtils.translate("&fPreparing arena..."));
        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            Path copy = null;

            try {
                copy = this.plugin.getArenaWorldService().copy(source);
            } catch (Exception exception) {
                this.plugin.getLogger().warning("Arena copy failed: " + exception);
            }
            Path ready = copy;
            if (!this.plugin.isEnabled()) {
                return;
            }

            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (ready == null || this.gameState != GameState.LOADING || this.playerList.isEmpty() || this.playerList.size() > this.gameSettings.getMaximumPlayers()) {
                    if (ready != null) {
                        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> this.plugin.getArenaWorldService().discard(ready));
                    }
                    reinit();
                    return;
                }

                try {
                    World world = this.plugin.getArenaWorldService().activate(ready);

                    ChestBlockUtils.apply(this.plugin, map, world);
                    BuildBlockUtils.apply(this.plugin, map, world);
                    for (Location spawn : map.getSpawnPoints()) {
                        spawn.setWorld(world);
                    }

                    world.setStorm(false);
                    world.setThundering(false);
                    world.setWeatherDuration(Integer.MAX_VALUE);
                    world.setThunderDuration(Integer.MAX_VALUE);
                    this.plugin.getLootService().begin(map);
                    Bukkit.getOnlinePlayers().forEach(p -> this.plugin.getVoteService().clearVoteItems(p));
                    broadcast(TextUtils.translate("&dMap: &f" + map.getDisplayName()));
                    setGameState(GameState.PREGAME);
                } catch (RuntimeException exception) {
                    this.plugin.getLogger().warning("Arena activation failed: " + exception);
                    reinit();
                }
            });
        });

        return true;
    }

    public void broadcast(String message) {
        getPlayerList().stream().map(Bukkit::getPlayer).forEach(player -> send(player, message));
    }

    public void send(Player player, String message) {
        String finalMessage = this.gameTimer.formatAnnouncement(message.replace("%prefix%", getMessage("messages.prefix")));
        if (player != null) {
            player.sendMessage(TextUtils.translate(finalMessage));
        }
    }

    public String getMessage(String messagePath) {
        LanguageService languageService = this.plugin.getLanguageService();
        FileConfiguration fileConfiguration = languageService.getLanguageFile(LanguageService.DEFAULT_LANGUAGE);

        return fileConfiguration.getString(messagePath);
    }
}

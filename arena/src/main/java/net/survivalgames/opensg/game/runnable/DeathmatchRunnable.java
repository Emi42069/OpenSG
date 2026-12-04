package net.survivalgames.opensg.game.runnable;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.game.timer.GameTimer;
import net.survivalgames.opensg.map.SGMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class DeathmatchRunnable extends BukkitRunnable {
    private final SGPlugin plugin;
    private final GameHandler game;
    private final GameTimer timer;
    private boolean initialized;
    private World world;
    private double centerX, centerZ, initialRadius;
    private int ticks;
    private int countdown = 10;

    public DeathmatchRunnable(SGPlugin plugin) {
        this.plugin = plugin;
        game = plugin.getGameHandler();
        timer = game.getGameTimer();
        timer.setTime(10);
        game.setDmCountdown(true);
    }

    private double distance(Location loc) {
        return Math.hypot(loc.getX() - centerX, loc.getZ() - centerZ);
    }

    private boolean initialize() {
        SGMap map = plugin.getMapHandler().getSelectedMap();
        world = plugin.getArenaWorldManager().getActive();
        if (map == null || world == null) return false;
        List<Location> spawns = new ArrayList<>();
        for (Location configured : map.getSpawnPoints()) {
            Location loc = configured.clone();
            loc.setWorld(world);
            spawns.add(loc);
            centerX += loc.getX(); centerZ += loc.getZ();
        }
        List<UUID> alive = new ArrayList<>(game.getPlayerList());
        if (spawns.isEmpty() || spawns.size() < alive.size()) return false;
        centerX /= spawns.size(); centerZ /= spawns.size();
        for (Location loc : spawns) initialRadius = Math.max(initialRadius, distance(loc));
        initialRadius += 10.0;
        game.assignSpawns(spawns, alive);
        for (UUID id : alive) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || p.isDead()) continue;
            p.closeInventory();
            p.teleport(game.assignedSpawn(id));
            p.setFallDistance(0);
            p.setVelocity(new org.bukkit.util.Vector());
            p.sendMessage("§c§lDeathmatch! §fStay on your spawn until the countdown ends!");
        }
        for (UUID id : new ArrayList<>(game.getSpectatorList())) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || p.isDead()) continue;
            p.closeInventory();
            p.teleport(world.getSpawnLocation().add(0, 2, 0));
            p.setFallDistance(0);
            p.setVelocity(new org.bukkit.util.Vector());
        }
        return true;
    }

    @Override public void run() {
        if (!initialized) {
            initialized = true;
            if (!initialize()) {
                plugin.getLogger().warning("Cannot initialize deathmatch: arena or spawns missing");
                game.finishMatch(); return;
            }
            game.checkWinner();
            if (game.getGameState() == GameState.DEATHMATCH) {
                game.broadcast("§d§l" + network.settings.NetworkBrand.NAME + " §7» §fDeathmatch begins in §d10§f seconds!");
                for (UUID id : new ArrayList<>(game.getPlayerList())) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null) p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, 0.8f);
                }
            }
            return;
        }
        if (game.isDmCountdown()) {
            int remainingWarmup = timer.decrement();
            if (remainingWarmup > 0) {
                if (remainingWarmup <= 5) {
                    game.broadcast("§d§l" + network.settings.NetworkBrand.NAME + " §7» §fDeathmatch begins in §d" + remainingWarmup + "§f seconds!");
                    float pitch = 0.8f + (5 - remainingWarmup) * 0.2f;
                    for (UUID id : new ArrayList<>(game.getPlayerList())) {
                        Player p = Bukkit.getPlayer(id);
                        if (p != null) p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, pitch);
                    }
                }
            } else {
                game.setDmCountdown(false);
                timer.setTime(Math.max(1, game.getGameSettings().getDeathmatchTime()));
                game.broadcast("§c§l" + network.settings.NetworkBrand.NAME + " §7| §fDeathmatch has begun! §aGO!");
                for (UUID id : new ArrayList<>(game.getPlayerList())) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null) p.playSound(p.getLocation(), Sound.LEVEL_UP, 1f, 1f);
                }
            }
            return;
        }
        int remaining = timer.getCurrentTime() > 0 ? timer.decrement() : 0;
        ticks++;
        double fraction = Math.max(0, Math.min(1, remaining / (double) Math.max(1, timer.getInitialTime())));
        double radius = 5.0 + (initialRadius - 5.0) * fraction;
        if (ticks % 3 == 0) {
            for (UUID id : new ArrayList<>(game.getPlayerList())) {
                if (game.getGameState() != GameState.DEATHMATCH) return;
                Player p = Bukkit.getPlayer(id);
                if (p == null || p.isDead() || !world.equals(p.getWorld())) continue;
                Location loc = p.getLocation();
                if (distance(loc) <= radius) continue;
                p.sendMessage("§cOutside the deathmatch zone! §fMove towards mid (" + (int)Math.ceil(radius) + " blocks).");
                world.strikeLightningEffect(loc);
                p.playSound(loc, Sound.NOTE_PLING, 1f, 0.6f);
                p.damage(4.0);
            }
        }
        if (game.getGameState() == GameState.DEATHMATCH) game.checkWinner();
    }
}

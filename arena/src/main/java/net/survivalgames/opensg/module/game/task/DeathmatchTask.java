package net.survivalgames.opensg.module.game.task;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.common.network.NetworkBrand;
import net.survivalgames.opensg.module.game.GameService;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.game.model.GameTimer;
import net.survivalgames.opensg.module.map.SGMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class DeathmatchTask extends BukkitRunnable {

    private final OpenSG plugin;
    private final GameService game;
    private final GameTimer timer;

    private boolean initialized;
    private World world;
    private double centerX, centerZ, initialRadius;
    private int ticks;
    private int countdown = 10;

    public DeathmatchTask(OpenSG plugin) {
        this.plugin = plugin;
        this.game = plugin.getGameService();
        this.timer = this.game.getGameTimer();
        this.timer.setTime(10);
        this.game.setDmCountdown(true);
    }

    private double distance(Location loc) {
        return Math.hypot(loc.getX() - this.centerX, loc.getZ() - this.centerZ);
    }

    private boolean initialize() {
        SGMap map = this.plugin.getMapService().getSelectedMap();

        this.world = this.plugin.getArenaWorldService().getActive();
        if (map == null || this.world == null) {
            return false;
        }

        List<Location> spawns = new ArrayList<>();
        for (Location configured : map.getSpawnPoints()) {
            Location loc = configured.clone();

            loc.setWorld(this.world);
            spawns.add(loc);
            this.centerX += loc.getX();
            this.centerZ += loc.getZ();
        }

        List<UUID> alive = new ArrayList<>(this.game.getPlayerList());
        if (spawns.isEmpty() || spawns.size() < alive.size()) {
            return false;
        }

        this.centerX /= spawns.size();
        this.centerZ /= spawns.size();
        for (Location loc : spawns) {
            this.initialRadius = Math.max(this.initialRadius, distance(loc));
        }

        this.initialRadius += 10.0;
        this.game.assignSpawns(spawns, alive);
        for (UUID id : alive) {
            Player p = Bukkit.getPlayer(id);

            if (p == null || p.isDead()) {
                continue;
            }

            p.closeInventory();
            p.teleport(this.game.assignedSpawn(id));
            p.setFallDistance(0);
            p.setVelocity(new Vector());
            p.sendMessage(TextUtils.translate("&c&lDeathmatch! &fStay on your spawn until the countdown ends!"));
        }

        for (UUID id : new ArrayList<>(this.game.getSpectatorList())) {
            Player p = Bukkit.getPlayer(id);

            if (p == null || p.isDead()) {
                continue;
            }

            p.closeInventory();
            p.teleport(this.world.getSpawnLocation().add(0, 2, 0));
            p.setFallDistance(0);
            p.setVelocity(new Vector());
        }

        return true;
    }

    @Override
    public void run() {
        if (!this.initialized) {
            this.initialized = true;
            if (!initialize()) {
                this.plugin.getLogger().warning("Cannot initialize deathmatch: arena or spawns missing");
                this.game.finishMatch();
                return;
            }

            this.game.checkWinner();
            if (this.game.getGameState() == GameState.DEATHMATCH) {
                this.game.broadcast(TextUtils.translate("&d&l" + NetworkBrand.NAME + " &7» &fDeathmatch begins in &d10&f seconds!"));
                for (UUID id : new ArrayList<>(this.game.getPlayerList())) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null) {
                        p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, 0.8f);
                    }
                }
            }
            return;
        }

        if (this.game.isDmCountdown()) {
            int remainingWarmup = this.timer.decrement();
            if (remainingWarmup > 0) {
                if (remainingWarmup <= 5) {
                    this.game.broadcast(TextUtils.translate("&d&l" + NetworkBrand.NAME + " &7» &fDeathmatch begins in &d" + remainingWarmup + "&f seconds!"));
                    float pitch = 0.8f + (5 - remainingWarmup) * 0.2f;
                    for (UUID id : new ArrayList<>(this.game.getPlayerList())) {
                        Player p = Bukkit.getPlayer(id);
                        if (p != null) {
                            p.playSound(p.getLocation(), Sound.NOTE_PLING, 1f, pitch);
                        }
                    }
                }
            } else {
                this.game.setDmCountdown(false);
                this.timer.setTime(Math.max(1, this.game.getGameSettings().getDeathmatchTime()));
                this.game.broadcast(TextUtils.translate("&c&l" + NetworkBrand.NAME + " &7| &fDeathmatch has begun! &aGO!"));
                for (UUID id : new ArrayList<>(this.game.getPlayerList())) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null) {
                        p.playSound(p.getLocation(), Sound.LEVEL_UP, 1f, 1f);
                    }
                }
            }
            return;
        }

        int remaining = this.timer.getCurrentTime() > 0 ? this.timer.decrement() : 0;
        this.ticks++;
        double fraction = Math.max(0, Math.min(1, remaining / (double)Math.max(1, this.timer.getInitialTime())));
        double radius = 5.0 + (this.initialRadius - 5.0) * fraction;
        if (this.ticks % 3 == 0) {
            for (UUID id : new ArrayList<>(this.game.getPlayerList())) {
                if (this.game.getGameState() != GameState.DEATHMATCH) {
                    return;
                }

                Player p = Bukkit.getPlayer(id);
                if (p == null || p.isDead() || !this.world.equals(p.getWorld())) {
                    continue;
                }

                Location loc = p.getLocation();
                if (distance(loc) <= radius) {
                    continue;
                }

                p.sendMessage(TextUtils.translate("&cOutside the deathmatch zone! &fMove towards mid (" + (int)Math.ceil(radius) + " blocks)."));
                this.world.strikeLightningEffect(loc);
                p.playSound(loc, Sound.NOTE_PLING, 1f, 0.6f);
                p.damage(4.0);
            }
        }
        if (this.game.getGameState() == GameState.DEATHMATCH) {
            this.game.checkWinner();
        }
    }
}

package net.survivalgames.opensg.module.clutch;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.module.game.enums.GameState;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class WaterClutchService {

    private final OpenSG plugin;

    private BukkitTask ticker;
    private int pendingResults;
    private final Set<UUID> eligible = new HashSet<>();
    private final Map<UUID, WaterClutchJump> jumps = new HashMap<>();

    public WaterClutchService(OpenSG plugin) {
        this.plugin = plugin;
    }

    public boolean handleCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player) {
            start((Player)sender);
        }

        return true;
    }

    public void openForWinner(UUID winner) {
        this.eligible.clear();
        if (winner != null) {
            this.eligible.add(winner);
        }
    }

    public void offer() {
        UUID winner = this.plugin.getGameService().getWinnerId();

        if (!this.eligible.contains(winner)) {
            return;
        }

        Player p = Bukkit.getPlayer(winner);
        if (p != null) {
            p.sendMessage(TextUtils.translate("&d/mlg &f— land in your bucket water for +5 Elo. Miss or disconnect: -5."));
        }
    }

    public void closeEntries() {
        this.eligible.clear();
    }

    public boolean jumping(Player p) {
        return this.jumps.containsKey(p.getUniqueId());
    }

    public boolean busy() {
        return !this.jumps.isEmpty() || this.pendingResults > 0;
    }

    private void start(Player p) {
        UUID id = p.getUniqueId();
        World world = this.plugin.getArenaWorldService().getActive();

        if (this.plugin.getGameService().getGameState() != GameState.POSTGAME || !this.eligible.contains(id) || !id.equals(this.plugin.getGameService().getWinnerId()) || world == null || p.isDead() || !world.equals(p.getWorld())) {
            p.sendMessage(TextUtils.translate("&7One jump is available to the match winner."));
            return;
        }

        Location origin = p.getLocation();
        int x = origin.getBlockX(), z = origin.getBlockZ();
        int y = world.getMaxHeight() - 48;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                y = Math.max(y, world.getHighestBlockYAt(x + dx, z + dz) + 1);
            }
        }

        y = Math.min(y, world.getMaxHeight() - 38);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int by = world.getMaxHeight() - 1; by > y; by--) {
                    Block b = world.getBlockAt(x + dx, by, z + dz);
                    if (b.getType() != Material.AIR) {
                        b.setTypeIdAndData(0, (byte)0, false);
                    }
                }
            }
        }

        Location pad = new Location(world, x, y, z);
        WaterClutchJump jump = new WaterClutchJump(pad);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                world.getBlockAt(x + dx, y, z + dz).setType(Material.STONE);
            }
        }

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (world.getBlockAt(x + dx, y, z + dz).getType() != Material.STONE) {
                    p.sendMessage(TextUtils.translate("&cLanding platform unavailable. Try again."));
                    return;
                }
            }
        }

        if (!p.teleport(pad.clone().add(0.5, 35, 0.5))) {
            return;
        }

        this.eligible.remove(id);
        this.jumps.put(id, jump);
        if (this.ticker == null) {
            this.ticker = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 1, 1);
        }
        this.plugin.getSpectatorService().reset(p);
        p.getInventory().setHeldItemSlot(0);
        p.getInventory().setItem(0, new ItemStack(Material.WATER_BUCKET));
        p.updateInventory();
    }

    public boolean validTarget(Player p, Block floor, BlockFace face) {
        WaterClutchJump j = this.jumps.get(p.getUniqueId());
        return j != null && j.water == null && face == BlockFace.UP && floor != null && floor.getWorld().equals(j.pad.getWorld()) && floor.getY() == j.pad.getBlockY() && Math.abs(floor.getX() - j.pad.getBlockX()) <= 3 && Math.abs(floor.getZ() - j.pad.getBlockZ()) <= 3 && !p.isOnGround() && p.getLocation().getY() > floor.getY() + 1.01;
    }

    public void handlePour(PlayerBucketEmptyEvent e) {
        if (e.getBucket() == Material.WATER_BUCKET && validTarget(e.getPlayer(), e.getBlockClicked(), e.getBlockFace())) {
            this.jumps.get(e.getPlayer().getUniqueId()).water = e.getBlockClicked().getRelative(BlockFace.UP);
        }
    }

    private boolean landedInWater(Player p, WaterClutchJump j) {
        Block feet = p.getLocation().getBlock();
        return feet.equals(j.water) && (feet.getType() == Material.WATER || feet.getType() == Material.STATIONARY_WATER);
    }

    private void tick() {
        for (UUID id : new ArrayList<>(this.jumps.keySet())) {
            Player p = Bukkit.getPlayer(id);

            if (p == null) {
                continue;
            }

            WaterClutchJump j = this.jumps.get(id);
            boolean win = landedInWater(p, j);
            if (win || ++j.ticks > 160 || p.getWorld() != j.pad.getWorld() || p.getLocation().getY() < j.pad.getY() || (j.ticks > 5 && p.isOnGround())) {
                finish(p, win, true);
            }
        }
    }

    public void handleFall(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player) || e.getCause() != EntityDamageEvent.DamageCause.FALL) {
            return;
        }

        Player p = (Player)e.getEntity();
        if (jumping(p)) {
            e.setCancelled(true);
            finish(p, landedInWater(p, this.jumps.get(p.getUniqueId())), true);
        }
    }

    public void handleQuit(PlayerQuitEvent e) {
        this.eligible.remove(e.getPlayer().getUniqueId());
        finish(e.getPlayer(), false, false);
    }

    private void finish(Player p, boolean won, boolean returnPlayer) {
        if (this.jumps.remove(p.getUniqueId()) == null) {
            return;
        }

        if (this.jumps.isEmpty() && this.ticker != null) {
            this.ticker.cancel();
            this.ticker = null;
        }
        UUID id = p.getUniqueId();
        String name = p.getName();
        int change = won ? 5 : -5;
        if (returnPlayer) {
            this.plugin.getLobbyService().returnToLobby(p);
            if (this.plugin.getGameService().getSpectatorList().contains(id)) {
                this.plugin.getSpectatorService().enter(p);
            } else {
                this.plugin.getSpectatorService().reset(p);
            }
        }
        this.pendingResults++;
        try {
            this.plugin.getStatsService().queueRating(() -> {
                String message;

                try {
                    this.plugin.getStatsService().adjustClutchRating(id, name, change);
                    message = won ? TextUtils.translate("&aMLG landed! +5 Elo.") : TextUtils.translate("&cMLG missed. -5 Elo.");
                } catch (SQLException | RuntimeException exception) {
                    this.plugin.getLogger().severe("MLG rating update failed for " + id + ": " + exception);
                    message = TextUtils.translate("&cMLG result could not be saved. Contact staff.");
                }
                String result = message;
                if (this.plugin.isEnabled()) {
                    Bukkit.getScheduler().runTask(this.plugin, () -> notifyResult(id, result));
                }
            });
        } catch (RejectedExecutionException exception) {
            this.plugin.getLogger().severe("MLG rating queue unavailable for " + id + ": " + exception);
            notifyResult(id, TextUtils.translate("&cMLG result could not be saved. Contact staff."));
        }
    }

    private void notifyResult(UUID id, String message) {
        try {
            Player online = Bukkit.getPlayer(id);
            if (online != null) {
                online.sendMessage(message);
            }
        } finally {
            this.pendingResults--;
        }
    }
}

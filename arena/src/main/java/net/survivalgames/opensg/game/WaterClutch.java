package net.survivalgames.opensg.game;

import java.util.*;
import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.listener.player.GhostProtection;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;

public final class WaterClutch implements Listener {
    private final SGPlugin plugin;
    private org.bukkit.scheduler.BukkitTask ticker;
    private int pendingResults;
    private final Set<UUID> eligible = new HashSet<>();
    private final Map<UUID, Jump> jumps = new HashMap<>();
    private static final class Jump {
        final Location pad;
        Block water;
        int ticks;
        Jump(Location pad) { this.pad = pad; }
    }
    public WaterClutch(SGPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.getCommand("mlg").setExecutor((sender, cmd, label, args) -> {
            if (sender instanceof Player) start((Player)sender);
            return true;
        });

    }
    public void openForWinner(UUID winner) {
        eligible.clear();
        if(winner!=null)eligible.add(winner);
    }
    public void offer() {
        UUID winner = plugin.getGameHandler().getWinnerId();
        if (!eligible.contains(winner)) return;
        Player p = Bukkit.getPlayer(winner);
        if (p != null) p.sendMessage("§d/mlg §f— land in your bucket water for +5 Elo. Miss or disconnect: -5.");
    }
    public void closeEntries() { eligible.clear(); }
    public boolean jumping(Player p) { return jumps.containsKey(p.getUniqueId()); }
    public boolean busy() { return !jumps.isEmpty() || pendingResults > 0; }
    private void start(Player p) {
        UUID id = p.getUniqueId();
        World world = plugin.getArenaWorldManager().getActive();
        if (plugin.getGameHandler().getGameState() != GameState.POSTGAME || !eligible.contains(id)
                || !id.equals(plugin.getGameHandler().getWinnerId())
                || world == null || p.isDead() || !world.equals(p.getWorld())) {
            p.sendMessage("§7One jump is available to the match winner.");
            return;
        }
        Location origin = p.getLocation();
        int x = origin.getBlockX(), z = origin.getBlockZ();
        int y = world.getMaxHeight() - 48;
        // Prepare the drop only in the disposable postgame world. Prefer open sky.
        for (int dx=-3; dx<=3; dx++) for (int dz=-3; dz<=3; dz++)
            y = Math.max(y, world.getHighestBlockYAt(x+dx,z+dz)+1);
        y = Math.min(y, world.getMaxHeight()-38);
        for (int dx=-3; dx<=3; dx++) for (int dz=-3; dz<=3; dz++) {
            for (int by=world.getMaxHeight()-1; by>y; by--) {
                Block b = world.getBlockAt(x+dx,by,z+dz);
                if (b.getType()!=Material.AIR) b.setTypeIdAndData(0,(byte)0,false);
            }
        }
        Location pad = new Location(world,x,y,z);
        Jump jump = new Jump(pad);
        for (int dx=-3; dx<=3; dx++) for (int dz=-3; dz<=3; dz++)
            world.getBlockAt(x+dx,y,z+dz).setType(Material.STONE);
        for (int dx=-3; dx<=3; dx++) for (int dz=-3; dz<=3; dz++) {
            if (world.getBlockAt(x+dx,y,z+dz).getType()!=Material.STONE) {
                p.sendMessage("§cLanding platform unavailable. Try again."); return;
            }
        }
        if (!p.teleport(pad.clone().add(0.5,35,0.5))) return;
        eligible.remove(id);
        jumps.put(id,jump);
        if(ticker==null)ticker=Bukkit.getScheduler().runTaskTimer(plugin,this::tick,1,1);
        GhostProtection.reset(p);
        p.getInventory().setHeldItemSlot(0);
        p.getInventory().setItem(0,new ItemStack(Material.WATER_BUCKET));
        p.updateInventory();
    }
    public boolean validTarget(Player p, Block floor, BlockFace face) {
        Jump j = jumps.get(p.getUniqueId());
        return j != null && j.water == null && face == BlockFace.UP && floor != null
            && floor.getWorld().equals(j.pad.getWorld()) && floor.getY()==j.pad.getBlockY()
            && Math.abs(floor.getX()-j.pad.getBlockX())<=3 && Math.abs(floor.getZ()-j.pad.getBlockZ())<=3
            && !p.isOnGround() && p.getLocation().getY()>floor.getY()+1.01;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void pour(PlayerBucketEmptyEvent e) {
        if (e.getBucket()==Material.WATER_BUCKET && validTarget(e.getPlayer(),e.getBlockClicked(),e.getBlockFace()))
            jumps.get(e.getPlayer().getUniqueId()).water=e.getBlockClicked().getRelative(BlockFace.UP);
    }
    private boolean landedInWater(Player p, Jump j) {
        Block feet=p.getLocation().getBlock();
        return feet.equals(j.water) && (feet.getType()==Material.WATER || feet.getType()==Material.STATIONARY_WATER);
    }
    private void tick() {
        for (UUID id : new ArrayList<>(jumps.keySet())) {
            Player p=Bukkit.getPlayer(id);
            if (p==null) continue;
            Jump j=jumps.get(id);
            boolean win=landedInWater(p,j);
            if (win || ++j.ticks>160 || p.getWorld()!=j.pad.getWorld() ||
                    p.getLocation().getY()<j.pad.getY() || (j.ticks>5 && p.isOnGround()))
                finish(p,win,true);
        }
    }
    @EventHandler public void fall(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player) || e.getCause()!=EntityDamageEvent.DamageCause.FALL) return;
        Player p=(Player)e.getEntity();
        if (jumping(p)) { e.setCancelled(true); finish(p,landedInWater(p,jumps.get(p.getUniqueId())),true); }
    }
    @EventHandler public void quit(PlayerQuitEvent e) {
        eligible.remove(e.getPlayer().getUniqueId());
        finish(e.getPlayer(),false,false);
    }
    private void finish(Player p, boolean won, boolean returnPlayer) {
        if (jumps.remove(p.getUniqueId())==null) return;
        if(jumps.isEmpty() && ticker!=null){ticker.cancel();ticker=null;}
        UUID id=p.getUniqueId();
        String name=p.getName();
        int change=won ? 5 : -5;
        if (returnPlayer) {
            plugin.getLobbyProtection().returnToLobby(p);
            if (plugin.getGameHandler().getSpectatorList().contains(id)) GhostProtection.enter(p);
            else GhostProtection.reset(p);
        }
        pendingResults++;
        try {
            plugin.getStatsHandler().queueRating(() -> {
                String message;
                try {
                    plugin.getStatsHandler().adjustClutchRating(id, name, change);
                    message = won ? "§aMLG landed! +5 Elo." : "§cMLG missed. -5 Elo.";
                } catch (java.sql.SQLException | RuntimeException ex) {
                    plugin.getLogger().severe("MLG rating update failed for " + id + ": " + ex);
                    message = "§cMLG result could not be saved. Contact staff.";
                }
                final String result = message;
                if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, () -> notifyResult(id, result));
            });
        } catch (java.util.concurrent.RejectedExecutionException ex) {
            plugin.getLogger().severe("MLG rating queue unavailable for " + id + ": " + ex);
            notifyResult(id, "§cMLG result could not be saved. Contact staff.");
        }
    }
    private void notifyResult(UUID id, String message) {
        try {
            Player online = Bukkit.getPlayer(id);
            if (online != null) online.sendMessage(message);
        } finally {
            pendingResults--;
        }
    }
}

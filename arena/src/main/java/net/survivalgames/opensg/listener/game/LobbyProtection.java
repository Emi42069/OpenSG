package net.survivalgames.opensg.listener.game;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.state.GameState;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.*;
import java.io.File;
import java.io.IOException;

public final class LobbyProtection implements Listener, CommandExecutor {
    private final SGPlugin plugin;
    private final java.util.Map<java.util.UUID, org.bukkit.inventory.ItemStack[]> builders = new java.util.HashMap<>();
    private final java.util.Set<java.util.UUID> donorFlight = new java.util.HashSet<>();
    private boolean voting(Player p) { return plugin.getGameHandler().getGameState() == GameState.LOBBY && lobby(p.getWorld()) && !arena(p.getWorld()) && !plugin.getGameHandler().getSpectatorList().contains(p.getUniqueId()); }
    public boolean building(Player p) { return voting(p) && builders.containsKey(p.getUniqueId()) && p.hasPermission("opensg.build"); }
    private void stopBuild(Player p) {
        org.bukkit.inventory.ItemStack[] items = builders.remove(p.getUniqueId());
        if (items == null) return;
        p.closeInventory(); p.setItemOnCursor(null); p.setGameMode(GameMode.SURVIVAL); p.setFlying(false); p.setAllowFlight(false);
        p.getInventory().setContents(items); p.updateInventory();
        if (voting(p)) plugin.getVoteManager().giveVoteItems(p);
        World w = lobbyWorld(); if (w != null) w.save();
    }
    private void stopFlight(Player p) { if (donorFlight.remove(p.getUniqueId())) { p.setFlying(false); p.setAllowFlight(false); p.setFallDistance(0); } }
    public void clearLobbyModes() { for (Player p : Bukkit.getOnlinePlayers()) { stopBuild(p); stopFlight(p); } }
    @EventHandler public void quitModes(PlayerQuitEvent e) { stopBuild(e.getPlayer()); stopFlight(e.getPlayer()); }
    @EventHandler public void worldModes(PlayerChangedWorldEvent e) { if (!voting(e.getPlayer())) { stopBuild(e.getPlayer()); stopFlight(e.getPlayer()); } }
    private final File file;
    private final YamlConfiguration settings;
    public LobbyProtection(SGPlugin plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "lobby-spawn.yml");
        settings = YamlConfiguration.loadConfiguration(file);
        plugin.getCommand("sgsetspawn").setExecutor(this);
        plugin.getCommand("build").setExecutor(this);
        plugin.getCommand("fly").setExecutor(this);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (builders.containsKey(player.getUniqueId()) && !building(player)) stopBuild(player);
                if (donorFlight.contains(player.getUniqueId()) && (!voting(player) || !player.hasPermission("celestia.donor.fly"))) stopFlight(player);
                if (safe(player) && !plugin.getGameHandler().isDmCountdown()) refill(player);
            }
        }, 1L, 5L);
    }
    private World lobbyWorld() {
        return Bukkit.getWorld(settings.getString("world", Bukkit.getWorlds().get(0).getName()));
    }
    private boolean lobby(World world) { return world != null && world.equals(lobbyWorld()); }
    private boolean waiting() {
        GameState s = plugin.getGameHandler().getGameState();
        return plugin.getGameHandler().isDmCountdown() || s == GameState.LOBBY || s == GameState.PREGAME || s == GameState.LOADING || s == GameState.CLEANUP || s == GameState.POSTGAME;
    }
    private boolean safe(Player p) { return waiting() || (lobby(p.getWorld()) && !arena(p.getWorld())); }
    private void refill(Player p) {
        if (p.isDead()) return;
        if (p.getHealth() < p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        if (p.getFoodLevel() != 20) p.setFoodLevel(20);
        if (p.getSaturation() != 20F) p.setSaturation(20F);
        if (p.getExhaustion() != 0F) p.setExhaustion(0F);
    }
    public void returnToLobby(Player p) {
        World w = lobbyWorld();
        if (w == null) return;
        Location loc = w.getSpawnLocation();
        if (settings.contains("x")) loc = new Location(w, settings.getDouble("x"), settings.getDouble("y"), settings.getDouble("z"), (float)settings.getDouble("yaw"), (float)settings.getDouble("pitch"));
        p.teleport(loc); p.setFallDistance(0); p.setFireTicks(0); refill(p);
    }
    private void rescue(Player p) {
        if (!lobby(p.getWorld()) && plugin.getGameHandler().getGameState() == GameState.PREGAME) {
            Location assigned = plugin.getGameHandler().assignedSpawn(p.getUniqueId());
            if (assigned != null) { p.teleport(assigned); p.setFallDistance(0); return; }
        }
        returnToLobby(p);
    }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) { sender.sendMessage("Players only."); return true; }
        Player actor = (Player)sender;
        if (command.getName().equalsIgnoreCase("build")) {
            if (builders.containsKey(actor.getUniqueId())) { stopBuild(actor); actor.sendMessage("§cBuild disabled."); return true; }
            if (!voting(actor) || !actor.hasPermission("opensg.build") || plugin.getMapEditor().active() || actor.getGameMode()!=GameMode.SURVIVAL) { actor.sendMessage("§cBuild is available only in the voting lobby."); return true; }
            stopFlight(actor); actor.closeInventory(); actor.setItemOnCursor(null);
            builders.put(actor.getUniqueId(), actor.getInventory().getContents()); actor.getInventory().clear(); actor.setGameMode(GameMode.CREATIVE); actor.sendMessage("§aBuild enabled."); return true;
        }
        if (command.getName().equalsIgnoreCase("fly")) {
            if (donorFlight.contains(actor.getUniqueId())) { stopFlight(actor); actor.sendMessage("§cFly disabled."); return true; }
            if (!voting(actor) || !actor.hasPermission("celestia.donor.fly") || actor.getGameMode()!=GameMode.SURVIVAL) { actor.sendMessage("§cFly is available only in the voting lobby."); return true; }
            donorFlight.add(actor.getUniqueId()); actor.setAllowFlight(true); actor.sendMessage("§aFly enabled."); return true;
        }
        if (!(sender.hasPermission("opensg.admin") || sender.hasPermission("opensg.admin.maps"))) return true;
        Player p = (Player)sender;
        if (!lobby(p.getWorld())) { p.sendMessage("§cUse this in the lobby world."); return true; }
        Location l = p.getLocation();
        settings.set("world", l.getWorld().getName()); settings.set("x", l.getX()); settings.set("y", l.getY()); settings.set("z", l.getZ()); settings.set("yaw", l.getYaw()); settings.set("pitch", l.getPitch());
        try { settings.save(file); l.getWorld().setSpawnLocation(l.getBlockX(), l.getBlockY(), l.getBlockZ()); p.sendMessage("§aLobby spawn saved."); }
        catch (IOException e) { p.sendMessage("§cCould not save spawn."); plugin.getLogger().warning(e.toString()); }
        return true;
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void damage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player && safe((Player)e.getEntity())) {
            e.setCancelled(true);
            if (e.getCause() == EntityDamageEvent.DamageCause.VOID) rescue((Player)e.getEntity());
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true) public void move(PlayerMoveEvent e) {
        if (e.getTo() == null) return;
        if (!(e instanceof PlayerTeleportEvent) && (plugin.getGameHandler().getGameState() == GameState.PREGAME || plugin.getGameHandler().isDmCountdown())) {
            Location spawn = plugin.getGameHandler().assignedSpawn(e.getPlayer().getUniqueId());
            if (spawn != null && spawn.getWorld().equals(e.getFrom().getWorld())) {
                Location to = e.getTo();
                boolean pregame = plugin.getGameHandler().getGameState() == GameState.PREGAME;
                boolean inside = to.getBlockX()==spawn.getBlockX() && to.getBlockZ()==spawn.getBlockZ() && to.getY()>=spawn.getY()-0.05 && to.getY()<=spawn.getY()+1.5;
                if (pregame ? !inside : (to.getX() != spawn.getX() || to.getY() != spawn.getY() || to.getZ() != spawn.getZ())) {
                    Location locked = spawn.clone();
                    locked.setYaw(to.getYaw());
                    locked.setPitch(to.getPitch());
                    e.setTo(locked);
                }
                return;
            }
        }
        if (e.getTo().getY() < 0 && safe(e.getPlayer())) rescue(e.getPlayer());
    }
    @EventHandler public void join(PlayerJoinEvent e) { if (plugin.getGameHandler().getGameState() == GameState.LOBBY || plugin.getGameHandler().getGameState() == GameState.LOADING) returnToLobby(e.getPlayer()); }
    private boolean editor(Player p) {
        return plugin.getMapEditor() != null && plugin.getMapEditor().editing(p) && arena(p.getWorld());
    }
    private boolean arena(World w) {
        return w != null && w.equals(plugin.getArenaWorldManager().getActive());
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void breakBlock(BlockBreakEvent e) {
        if (editor(e.getPlayer()) || building(e.getPlayer())) return;
        if (safe(e.getPlayer())) { e.setCancelled(true); return; }
        if (e.getBlock().getWorld().equals(plugin.getArenaWorldManager().getActive())) {
            org.bukkit.block.Block b=e.getBlock();
            Material m=b.getType();
            boolean allowed=m==Material.LEAVES || m==Material.LEAVES_2 || m==Material.LONG_GRASS;
            if(m==Material.DOUBLE_PLANT) {
                org.bukkit.block.Block lower=(b.getData() & 8)!=0 ? b.getRelative(org.bukkit.block.BlockFace.DOWN) : b;
                int type=lower.getData() & 7;
                allowed=lower.getType()==Material.DOUBLE_PLANT && (type==2 || type==3);
            }
            if(!allowed) e.setCancelled(true);
        }
    }
    @EventHandler public void place(BlockPlaceEvent e) {
        if (editor(e.getPlayer()) || building(e.getPlayer())) return;
        Player p = e.getPlayer();
        if (safe(p)) { e.setCancelled(true); return; }
        if (arena(e.getBlock().getWorld())) {
            boolean allowedFire = e.getBlockPlaced().getType() == Material.FIRE
                && e.getItemInHand() != null && e.getItemInHand().getType() == Material.FLINT_AND_STEEL
                && plugin.getGameHandler().isCombat()
                && plugin.getGameHandler().getPlayerList().contains(p.getUniqueId());
            if (!allowedFire) e.setCancelled(true);
        }
    }
    @EventHandler public void drop(PlayerDropItemEvent e) { if (safe(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void pickup(PlayerPickupItemEvent e) { if (safe(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void hunger(FoodLevelChangeEvent e) { if (e.getEntity() instanceof Player && safe((Player)e.getEntity())) { e.setCancelled(true); if (!plugin.getGameHandler().isDmCountdown()) refill((Player)e.getEntity()); } }
    @EventHandler public void consume(PlayerItemConsumeEvent event) {
        if (plugin.getGameHandler().isDmCountdown() && event.getItem().getType().isEdible()) event.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.LOWEST) public void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (plugin.getGameHandler().isDmCountdown() && (e.getAction()==Action.RIGHT_CLICK_AIR || e.getAction()==Action.RIGHT_CLICK_BLOCK)
                && ((e.hasItem() && e.getItem().getType().isEdible()) || (e.hasBlock() && e.getClickedBlock().getType()==Material.CAKE_BLOCK))) {
            e.setCancelled(true); return;
        }
        if (e.hasItem() && e.getItem().getType()==Material.WATER_BUCKET &&
                plugin.getWaterClutch().validTarget(p,e.getClickedBlock(),e.getBlockFace())) return;
        if (editor(p) || building(p)) return;
        if (!safe(p)) {
            // Permit normal block activation in the live arena, including water.
            // Later protection/anticheat listeners can still deny the interaction.
            if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                    && arena(e.getClickedBlock().getWorld()) && plugin.getGameHandler().isCombat()
                    && plugin.getGameHandler().getPlayerList().contains(p.getUniqueId())
                    && !plugin.getGameHandler().getSpectatorList().contains(p.getUniqueId())) {
                Material type = e.getClickedBlock().getType();
                if (type == Material.CHEST || type == Material.TRAPPED_CHEST || type == Material.ENDER_CHEST
                        || type == Material.STONE_BUTTON || type == Material.WOOD_BUTTON || type == Material.LEVER) {
                    e.setUseInteractedBlock(Event.Result.ALLOW);
                }
            }
            return;
        }
        // Do not cancel the whole event before VoteListener can read the held card.
        if (e.getClickedBlock() != null) { e.setUseInteractedBlock(Event.Result.DENY); e.setUseItemInHand(Event.Result.DENY); }
    }
    @EventHandler public void bucket(PlayerBucketEmptyEvent e) { if (safe(e.getPlayer()) && !plugin.getWaterClutch().validTarget(e.getPlayer(),e.getBlockClicked(),e.getBlockFace())) e.setCancelled(true); }
    @EventHandler public void bucketFill(PlayerBucketFillEvent e) { if (safe(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void entityInteract(PlayerInteractEntityEvent e) { if (safe(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void entityDamage(EntityDamageByEntityEvent e) { if (lobby(e.getEntity().getWorld())) e.setCancelled(true); }
    @EventHandler public void explode(EntityExplodeEvent e) {
        if (lobby(e.getLocation().getWorld()) || arena(e.getLocation().getWorld())) e.blockList().clear();
    }
    @EventHandler public void blockExplode(BlockExplodeEvent e) {
        if (lobby(e.getBlock().getWorld()) || arena(e.getBlock().getWorld())) e.blockList().clear();
    }
    @EventHandler public void entityChangeBlock(EntityChangeBlockEvent e) {
        if (arena(e.getBlock().getWorld()) && plugin.getGameHandler().isCombat()
                && !plugin.getGameHandler().isDmCountdown() && e.getEntity() instanceof org.bukkit.entity.FallingBlock) {
            Material material = ((org.bukkit.entity.FallingBlock)e.getEntity()).getMaterial();
            if (material == Material.GRAVEL || material == Material.SAND) return;
        }
        if (arena(e.getBlock().getWorld()) || lobby(e.getBlock().getWorld())) e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void preventTntIgnition(PlayerInteractEvent e) {
        if (editor(e.getPlayer()) || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null
                || !arena(e.getClickedBlock().getWorld()) || e.getClickedBlock().getType() != Material.TNT || e.getItem() == null) return;
        Material held = e.getItem().getType();
        if (held == Material.FLINT_AND_STEEL || held == Material.FIREBALL) {
            e.setCancelled(true);
            e.setUseItemInHand(Event.Result.DENY);
        }
    }
    @EventHandler public void ignite(BlockIgniteEvent e) {
        World world = e.getBlock().getWorld();
        if (lobby(world)) { e.setCancelled(true); return; }
        if (arena(world)) {
            if (e.getCause() == BlockIgniteEvent.IgniteCause.SPREAD) e.setCancelled(true);
            if (e.getCause() == BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL) {
                Player p = e.getPlayer();
                if (p == null || safe(p) || !plugin.getGameHandler().isCombat()
                    || !plugin.getGameHandler().getPlayerList().contains(p.getUniqueId())) e.setCancelled(true);
            }
        }
    }
    @EventHandler public void spread(BlockSpreadEvent e) {
        if (e.getSource().getType() == Material.FIRE && (lobby(e.getBlock().getWorld()) || e.getBlock().getWorld().equals(plugin.getArenaWorldManager().getActive()))) e.setCancelled(true);
    }
    @EventHandler public void burn(BlockBurnEvent e) { if (lobby(e.getBlock().getWorld()) || e.getBlock().getWorld().equals(plugin.getArenaWorldManager().getActive())) e.setCancelled(true); }
    private boolean canArrangeDm(Player p, org.bukkit.inventory.InventoryView view) {
        return plugin.getGameHandler().isDmCountdown() && arena(p.getWorld())
            && plugin.getGameHandler().getPlayerList().contains(p.getUniqueId())
            && !plugin.getGameHandler().getSpectatorList().contains(p.getUniqueId())
            && view.getTopInventory().getType() == InventoryType.CRAFTING;
    }
    @EventHandler public void inventory(InventoryClickEvent e) { if (e.getWhoClicked() instanceof Player && canArrangeDm((Player)e.getWhoClicked(), e.getView()) && (e.getAction().name().startsWith("DROP_") || e.getRawSlot() < 0)) { e.setCancelled(true); return; } if (e.getWhoClicked() instanceof Player && !editor((Player)e.getWhoClicked()) && !building((Player)e.getWhoClicked()) && safe((Player)e.getWhoClicked()) && !canArrangeDm((Player)e.getWhoClicked(), e.getView())) e.setCancelled(true); }
    @EventHandler public void portal(PlayerPortalEvent e) { if (safe(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void fish(PlayerFishEvent e) { if (safe(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void projectile(ProjectileLaunchEvent e) { if (e.getEntity().getShooter() instanceof Player && safe((Player)e.getEntity().getShooter())) e.setCancelled(true); }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getWhoClicked() instanceof Player && !editor((Player)e.getWhoClicked()) && !building((Player)e.getWhoClicked()) && safe((Player)e.getWhoClicked()) && !canArrangeDm((Player)e.getWhoClicked(), e.getView())) e.setCancelled(true); }
    @EventHandler public void death(PlayerDeathEvent e) { if (!plugin.getGameHandler().getSpectatorList().contains(e.getEntity().getUniqueId()) && safe(e.getEntity())) { e.setKeepInventory(true); e.getDrops().clear(); } }
}

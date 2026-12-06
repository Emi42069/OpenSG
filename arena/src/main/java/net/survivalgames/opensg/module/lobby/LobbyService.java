package net.survivalgames.opensg.module.lobby;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.constants.PermissionNodes;
import net.survivalgames.opensg.module.game.enums.GameState;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class LobbyService {

    private final Map<UUID, ItemStack[]> builders = new HashMap<>();
    private final Set<UUID> donorFlight = new HashSet<>();

    private final File file;
    private final YamlConfiguration settings;

    private final OpenSG plugin;

    public LobbyService(OpenSG plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "lobby-spawn.yml");
        this.settings = YamlConfiguration.loadConfiguration(this.file);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (this.builders.containsKey(player.getUniqueId()) && !this.building(player)) {
                    this.stopBuild(player);
                }
                if (this.donorFlight.contains(player.getUniqueId()) && (!this.voting(player) || !player.hasPermission(PermissionNodes.DONOR_FLY))) {
                    this.stopFlight(player);
                }
                if (this.safe(player) && !this.plugin.getGameService().isDmCountdown()) {
                    this.refill(player);
                }
            }
        }, 1L, 5L);
    }

    private boolean voting(Player p) {
        return this.plugin.getGameService().getGameState() == GameState.LOBBY && this.lobby(p.getWorld()) && !this.arena(p.getWorld()) && !this.plugin.getGameService().getSpectatorList().contains(p.getUniqueId());
    }

    public boolean building(Player p) {
        return this.voting(p) && this.builders.containsKey(p.getUniqueId()) && p.hasPermission(PermissionNodes.BUILD);
    }

    private void stopBuild(Player p) {
        ItemStack[] items = this.builders.remove(p.getUniqueId());

        if (items == null) {
            return;
        }

        p.closeInventory();
        p.setItemOnCursor(null);
        p.setGameMode(GameMode.SURVIVAL);
        p.setFlying(false);
        p.setAllowFlight(false);
        p.getInventory().setContents(items);
        p.updateInventory();
        if (this.voting(p)) {
            this.plugin.getVoteService().giveVoteItems(p);
        }
        World w = this.lobbyWorld();
        if (w != null) {
            w.save();
        }
    }

    private void stopFlight(Player p) {
        if (this.donorFlight.remove(p.getUniqueId())) {
            p.setFlying(false);
            p.setAllowFlight(false);
            p.setFallDistance(0);
        }
    }

    public void clearLobbyModes() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            this.stopBuild(p);
            this.stopFlight(p);
        }
    }

    public void handleQuitModes(PlayerQuitEvent e) {
        this.stopBuild(e.getPlayer());
        this.stopFlight(e.getPlayer());
    }

    public void handleWorldModes(PlayerChangedWorldEvent e) {
        if (!this.voting(e.getPlayer())) {
            this.stopBuild(e.getPlayer());
            this.stopFlight(e.getPlayer());
        }
    }

    private World lobbyWorld() {
        return Bukkit.getWorld(this.settings.getString("world", Bukkit.getWorlds().get(0).getName()));
    }

    private boolean lobby(World world) {
        return world != null && world.equals(lobbyWorld());
    }

    private boolean waiting() {
        GameState s = this.plugin.getGameService().getGameState();
        return this.plugin.getGameService().isDmCountdown() || s == GameState.LOBBY || s == GameState.PREGAME || s == GameState.LOADING || s == GameState.CLEANUP || s == GameState.POSTGAME;
    }

    private boolean safe(Player p) {
        return waiting() || (lobby(p.getWorld()) && !arena(p.getWorld()));
    }

    private void refill(Player p) {
        if (p.isDead()) {
            return;
        }

        if (p.getHealth() < p.getMaxHealth()) {
            p.setHealth(p.getMaxHealth());
        }
        if (p.getFoodLevel() != 20) {
            p.setFoodLevel(20);
        }
        if (p.getSaturation() != 20F) {
            p.setSaturation(20F);
        }
        if (p.getExhaustion() != 0F) {
            p.setExhaustion(0F);
        }
    }

    public void returnToLobby(Player p) {
        World w = lobbyWorld();

        if (w == null) {
            return;
        }

        Location loc = w.getSpawnLocation();
        if (this.settings.contains("x")) {
            loc = new Location(w, this.settings.getDouble("x"), this.settings.getDouble("y"), this.settings.getDouble("z"), (float)this.settings.getDouble("yaw"), (float)this.settings.getDouble("pitch"));
        }
        p.teleport(loc);
        p.setFallDistance(0);
        p.setFireTicks(0);
        refill(p);
    }

    private void rescue(Player p) {
        if (!lobby(p.getWorld()) && this.plugin.getGameService().getGameState() == GameState.PREGAME) {
            Location assigned = this.plugin.getGameService().assignedSpawn(p.getUniqueId());
            if (assigned != null) {
                p.teleport(assigned);
                p.setFallDistance(0);
                return;
            }
        }
        returnToLobby(p);
    }

    public boolean handleCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Players only.");
            return true;
        }

        Player actor = (Player)sender;
        if (command.getName().equalsIgnoreCase("build")) {
            if (this.builders.containsKey(actor.getUniqueId())) {
                stopBuild(actor);
                actor.sendMessage(TextUtils.translate("&cBuild disabled."));
                return true;
            }

            if (!voting(actor) || !actor.hasPermission(PermissionNodes.BUILD) || this.plugin.getMapEditorService().active() || actor.getGameMode() != GameMode.SURVIVAL) {
                actor.sendMessage(TextUtils.translate("&cBuild is available only in the voting lobby."));
                return true;
            }

            stopFlight(actor);
            actor.closeInventory();
            actor.setItemOnCursor(null);
            this.builders.put(actor.getUniqueId(), actor.getInventory().getContents());
            actor.getInventory().clear();
            actor.setGameMode(GameMode.CREATIVE);
            actor.sendMessage(TextUtils.translate("&aBuild enabled."));
            return true;
        }

        if (command.getName().equalsIgnoreCase("fly")) {
            if (this.donorFlight.contains(actor.getUniqueId())) {
                stopFlight(actor);
                actor.sendMessage(TextUtils.translate("&cFly disabled."));
                return true;
            }

            if (!voting(actor) || !actor.hasPermission(PermissionNodes.DONOR_FLY) || actor.getGameMode() != GameMode.SURVIVAL) {
                actor.sendMessage(TextUtils.translate("&cFly is available only in the voting lobby."));
                return true;
            }

            this.donorFlight.add(actor.getUniqueId());
            actor.setAllowFlight(true);
            actor.sendMessage(TextUtils.translate("&aFly enabled."));
            return true;
        }

        if (!(sender.hasPermission(PermissionNodes.ADMIN) || sender.hasPermission(PermissionNodes.ADMIN_MAPS))) {
            return true;
        }

        Player p = (Player)sender;
        if (!lobby(p.getWorld())) {
            p.sendMessage(TextUtils.translate("&cUse this in the lobby world."));
            return true;
        }

        Location l = p.getLocation();
        this.settings.set("world", l.getWorld().getName());
        this.settings.set("x", l.getX());
        this.settings.set("y", l.getY());
        this.settings.set("z", l.getZ());
        this.settings.set("yaw", l.getYaw());
        this.settings.set("pitch", l.getPitch());
        try {
            this.settings.save(this.file);
            l.getWorld().setSpawnLocation(l.getBlockX(), l.getBlockY(), l.getBlockZ());
            p.sendMessage(TextUtils.translate("&aLobby spawn saved."));
        } catch (IOException exception) {
            p.sendMessage(TextUtils.translate("&cCould not save spawn."));
            this.plugin.getLogger().warning(exception.toString());
        }

        return true;
    }

    public void handleDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player && safe((Player)e.getEntity())) {
            e.setCancelled(true);
            if (e.getCause() == EntityDamageEvent.DamageCause.VOID) {
                rescue((Player)e.getEntity());
            }
        }
    }

    public void handleMove(PlayerMoveEvent e) {
        if (e.getTo() == null) {
            return;
        }

        if (!(e instanceof PlayerTeleportEvent) && (this.plugin.getGameService().getGameState() == GameState.PREGAME || this.plugin.getGameService().isDmCountdown())) {
            Location spawn = this.plugin.getGameService().assignedSpawn(e.getPlayer().getUniqueId());
            if (spawn != null && spawn.getWorld().equals(e.getFrom().getWorld())) {
                Location to = e.getTo();
                boolean pregame = this.plugin.getGameService().getGameState() == GameState.PREGAME;
                boolean inside = to.getBlockX() == spawn.getBlockX() && to.getBlockZ() == spawn.getBlockZ() && to.getY() >= spawn.getY() - 0.05 && to.getY() <= spawn.getY() + 1.5;

                if (pregame ? !inside : (to.getX() != spawn.getX() || to.getY() != spawn.getY() || to.getZ() != spawn.getZ())) {
                    Location locked = spawn.clone();

                    locked.setYaw(to.getYaw());
                    locked.setPitch(to.getPitch());
                    e.setTo(locked);
                }
                return;
            }
        }
        if (e.getTo().getY() < 0 && safe(e.getPlayer())) {
            rescue(e.getPlayer());
        }
    }

    public void handleJoin(PlayerJoinEvent e) {
        if (this.plugin.getGameService().getGameState() == GameState.LOBBY || this.plugin.getGameService().getGameState() == GameState.LOADING) {
            returnToLobby(e.getPlayer());
        }
    }

    private boolean editor(Player p) {
        return this.plugin.getMapEditorService() != null && this.plugin.getMapEditorService().editing(p) && arena(p.getWorld());
    }

    private boolean arena(World w) {
        return w != null && w.equals(this.plugin.getArenaWorldService().getActive());
    }

    public void handleBreakBlock(BlockBreakEvent e) {
        if (editor(e.getPlayer()) || building(e.getPlayer())) {
            return;
        }

        if (safe(e.getPlayer())) {
            e.setCancelled(true);
            return;
        }

        if (e.getBlock().getWorld().equals(this.plugin.getArenaWorldService().getActive())) {
            Block b = e.getBlock();
            Material m = b.getType();
            boolean allowed = m == Material.LEAVES || m == Material.LEAVES_2 || m == Material.LONG_GRASS;

            if (m == Material.DOUBLE_PLANT) {
                Block lower = (b.getData() & 8) != 0 ? b.getRelative(BlockFace.DOWN) : b;
                int type = lower.getData() & 7;
                allowed = lower.getType() == Material.DOUBLE_PLANT && (type == 2 || type == 3);
            }
            if (!allowed) {
                e.setCancelled(true);
            }
        }
    }

    public void handlePlace(BlockPlaceEvent e) {
        if (editor(e.getPlayer()) || building(e.getPlayer())) {
            return;
        }

        Player p = e.getPlayer();
        if (safe(p)) {
            e.setCancelled(true);
            return;
        }

        if (arena(e.getBlock().getWorld())) {
            boolean allowedFire = e.getBlockPlaced().getType() == Material.FIRE && e.getItemInHand() != null && e.getItemInHand().getType() == Material.FLINT_AND_STEEL && this.plugin.getGameService().isCombat() && this.plugin.getGameService().getPlayerList().contains(p.getUniqueId());
            if (!allowedFire) {
                e.setCancelled(true);
            }
        }
    }

    public void handleDrop(PlayerDropItemEvent e) {
        if (safe(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handlePickup(PlayerPickupItemEvent e) {
        if (safe(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleHunger(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player && safe((Player)e.getEntity())) {
            e.setCancelled(true);
            if (!this.plugin.getGameService().isDmCountdown()) {
                refill((Player)e.getEntity());
            }
        }
    }

    public void handleConsume(PlayerItemConsumeEvent event) {
        if (this.plugin.getGameService().isDmCountdown() && event.getItem().getType().isEdible()) {
            event.setCancelled(true);
        }
    }

    public void handleInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();

        if (this.plugin.getGameService().isDmCountdown() && (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) && ((e.hasItem() && e.getItem().getType().isEdible()) || (e.hasBlock() && e.getClickedBlock().getType() == Material.CAKE_BLOCK))) {
            e.setCancelled(true);
            return;
        }

        if (e.hasItem() && e.getItem().getType() == Material.WATER_BUCKET && this.plugin.getWaterClutchService().validTarget(p, e.getClickedBlock(), e.getBlockFace())) {
            return;
        }

        if (editor(p) || building(p)) {
            return;
        }

        if (!safe(p)) {
            if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null && arena(e.getClickedBlock().getWorld()) && this.plugin.getGameService().isCombat() && this.plugin.getGameService().getPlayerList().contains(p.getUniqueId()) && !this.plugin.getGameService().getSpectatorList().contains(p.getUniqueId())) {
                Material type = e.getClickedBlock().getType();
                if (type == Material.CHEST || type == Material.TRAPPED_CHEST || type == Material.ENDER_CHEST || type == Material.STONE_BUTTON || type == Material.WOOD_BUTTON || type == Material.LEVER) {
                    e.setUseInteractedBlock(Event.Result.ALLOW);
                }
            }
            return;
        }

        if (e.getClickedBlock() != null) {
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
        }
    }

    public void handleBucket(PlayerBucketEmptyEvent e) {
        if (safe(e.getPlayer()) && !this.plugin.getWaterClutchService().validTarget(e.getPlayer(), e.getBlockClicked(), e.getBlockFace())) {
            e.setCancelled(true);
        }
    }

    public void handleBucketFill(PlayerBucketFillEvent e) {
        if (safe(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleEntityInteract(PlayerInteractEntityEvent e) {
        if (safe(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleEntityDamage(EntityDamageByEntityEvent e) {
        if (lobby(e.getEntity().getWorld())) {
            e.setCancelled(true);
        }
    }

    public void handleExplode(EntityExplodeEvent e) {
        if (lobby(e.getLocation().getWorld()) || arena(e.getLocation().getWorld())) {
            e.blockList().clear();
        }
    }

    public void handleBlockExplode(BlockExplodeEvent e) {
        if (lobby(e.getBlock().getWorld()) || arena(e.getBlock().getWorld())) {
            e.blockList().clear();
        }
    }

    public void handleEntityChangeBlock(EntityChangeBlockEvent e) {
        if (arena(e.getBlock().getWorld()) && this.plugin.getGameService().isCombat() && !this.plugin.getGameService().isDmCountdown() && e.getEntity() instanceof FallingBlock) {
            Material material = ((FallingBlock)e.getEntity()).getMaterial();
            if (material == Material.GRAVEL || material == Material.SAND) {
                return;
            }
        }
        if (arena(e.getBlock().getWorld()) || lobby(e.getBlock().getWorld())) {
            e.setCancelled(true);
        }
    }

    public void handlePreventTntIgnition(PlayerInteractEvent e) {
        if (editor(e.getPlayer()) || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null || !arena(e.getClickedBlock().getWorld()) || e.getClickedBlock().getType() != Material.TNT || e.getItem() == null) {
            return;
        }

        Material held = e.getItem().getType();
        if (held == Material.FLINT_AND_STEEL || held == Material.FIREBALL) {
            e.setCancelled(true);
            e.setUseItemInHand(Event.Result.DENY);
        }
    }

    public void handleIgnite(BlockIgniteEvent e) {
        World world = e.getBlock().getWorld();
        if (lobby(world)) {
            e.setCancelled(true);
            return;
        }

        if (arena(world)) {
            if (e.getCause() == BlockIgniteEvent.IgniteCause.SPREAD) {
                e.setCancelled(true);
            }
            if (e.getCause() == BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL) {
                Player p = e.getPlayer();
                if (p == null || safe(p) || !this.plugin.getGameService().isCombat() || !this.plugin.getGameService().getPlayerList().contains(p.getUniqueId())) {
                    e.setCancelled(true);
                }
            }
        }
    }

    public void handleSpread(BlockSpreadEvent e) {
        if (e.getSource().getType() == Material.FIRE && (lobby(e.getBlock().getWorld()) || e.getBlock().getWorld().equals(this.plugin.getArenaWorldService().getActive()))) {
            e.setCancelled(true);
        }
    }

    public void handleBurn(BlockBurnEvent e) {
        if (lobby(e.getBlock().getWorld()) || e.getBlock().getWorld().equals(this.plugin.getArenaWorldService().getActive())) {
            e.setCancelled(true);
        }
    }

    private boolean canArrangeDm(Player p, InventoryView view) {
        return this.plugin.getGameService().isDmCountdown() && arena(p.getWorld()) && this.plugin.getGameService().getPlayerList().contains(p.getUniqueId()) && !this.plugin.getGameService().getSpectatorList().contains(p.getUniqueId()) && view.getTopInventory().getType() == InventoryType.CRAFTING;
    }

    public void handleInventory(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player && canArrangeDm((Player)e.getWhoClicked(), e.getView()) && (e.getAction().name().startsWith("DROP_") || e.getRawSlot() < 0)) {
            e.setCancelled(true);
            return;
        }

        if (e.getWhoClicked() instanceof Player && !editor((Player)e.getWhoClicked()) && !building((Player)e.getWhoClicked()) && safe((Player)e.getWhoClicked()) && !canArrangeDm((Player)e.getWhoClicked(), e.getView())) {
            e.setCancelled(true);
        }
    }

    public void handlePortal(PlayerPortalEvent e) {
        if (safe(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleFish(PlayerFishEvent e) {
        if (safe(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleProjectile(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Player && safe((Player)e.getEntity().getShooter())) {
            e.setCancelled(true);
        }
    }

    public void handleDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player && !editor((Player)e.getWhoClicked()) && !building((Player)e.getWhoClicked()) && safe((Player)e.getWhoClicked()) && !canArrangeDm((Player)e.getWhoClicked(), e.getView())) {
            e.setCancelled(true);
        }
    }

    public void handleDeath(PlayerDeathEvent e) {
        if (!this.plugin.getGameService().getSpectatorList().contains(e.getEntity().getUniqueId()) && safe(e.getEntity())) {
            e.setKeepInventory(true);
            e.getDrops().clear();
        }
    }
}

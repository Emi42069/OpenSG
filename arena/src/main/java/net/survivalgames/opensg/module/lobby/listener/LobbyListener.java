package net.survivalgames.opensg.module.lobby.listener;

import net.survivalgames.opensg.module.lobby.LobbyService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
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

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class LobbyListener implements Listener {

    private final LobbyService lobbyService;

    public LobbyListener(LobbyService lobbyService) {
        this.lobbyService = lobbyService;
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.lobbyService.handleQuitModes(event);
    }

    @EventHandler
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        this.lobbyService.handleWorldModes(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityDamage(EntityDamageEvent event) {
        this.lobbyService.handleDamage(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        this.lobbyService.handleMove(event);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        this.lobbyService.handleJoin(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockBreak(BlockBreakEvent event) {
        this.lobbyService.handleBreakBlock(event);
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        this.lobbyService.handlePlace(event);
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        this.lobbyService.handleDrop(event);
    }

    @EventHandler
    public void onPlayerPickupItem(PlayerPickupItemEvent event) {
        this.lobbyService.handlePickup(event);
    }

    @EventHandler
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        this.lobbyService.handleHunger(event);
    }

    @EventHandler
    public void onPlayerItemConsume(PlayerItemConsumeEvent event) {
        this.lobbyService.handleConsume(event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerInteract(PlayerInteractEvent event) {
        this.lobbyService.handleInteract(event);
    }

    @EventHandler
    public void onPlayerBucketEmpty(PlayerBucketEmptyEvent event) {
        this.lobbyService.handleBucket(event);
    }

    @EventHandler
    public void onPlayerBucketFill(PlayerBucketFillEvent event) {
        this.lobbyService.handleBucketFill(event);
    }

    @EventHandler
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        this.lobbyService.handleEntityInteract(event);
    }

    @EventHandler
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        this.lobbyService.handleEntityDamage(event);
    }

    @EventHandler
    public void onEntityExplode(EntityExplodeEvent event) {
        this.lobbyService.handleExplode(event);
    }

    @EventHandler
    public void onBlockExplode(BlockExplodeEvent event) {
        this.lobbyService.handleBlockExplode(event);
    }

    @EventHandler
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        this.lobbyService.handleEntityChangeBlock(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerInteractPreventTntIgnition(PlayerInteractEvent event) {
        this.lobbyService.handlePreventTntIgnition(event);
    }

    @EventHandler
    public void onBlockIgnite(BlockIgniteEvent event) {
        this.lobbyService.handleIgnite(event);
    }

    @EventHandler
    public void onBlockSpread(BlockSpreadEvent event) {
        this.lobbyService.handleSpread(event);
    }

    @EventHandler
    public void onBlockBurn(BlockBurnEvent event) {
        this.lobbyService.handleBurn(event);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        this.lobbyService.handleInventory(event);
    }

    @EventHandler
    public void onPlayerPortal(PlayerPortalEvent event) {
        this.lobbyService.handlePortal(event);
    }

    @EventHandler
    public void onPlayerFish(PlayerFishEvent event) {
        this.lobbyService.handleFish(event);
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        this.lobbyService.handleProjectile(event);
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        this.lobbyService.handleDrag(event);
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        this.lobbyService.handleDeath(event);
    }
}

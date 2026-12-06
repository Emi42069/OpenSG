package net.survivalgames.opensg.module.spectator.listener;

import net.survivalgames.opensg.module.spectator.SpectatorService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class GhostProtectionListener implements Listener {

    private final SpectatorService spectatorService;

    public GhostProtectionListener(SpectatorService spectatorService) {
        this.spectatorService = spectatorService;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onVehicleDestroy(VehicleDestroyEvent event) {
        this.spectatorService.handleVehicleDestroy(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onVehicleDamage(VehicleDamageEvent event) {
        this.spectatorService.handleVehicleDamage(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onVehicleEnter(VehicleEnterEvent event) {
        this.spectatorService.handleVehicleEnter(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onHangingBreakByEntity(HangingBreakByEntityEvent event) {
        this.spectatorService.handleHangingBreak(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockIgnite(BlockIgniteEvent event) {
        this.spectatorService.handleIgnite(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityDamage(EntityDamageEvent event) {
        this.spectatorService.handleDamage(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        this.spectatorService.handleAttack(event);
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        this.spectatorService.handleInteract(event);
    }

    @EventHandler
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        this.spectatorService.handleInteractEntity(event);
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        this.spectatorService.handleBreakBlock(event);
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        this.spectatorService.handlePlace(event);
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        this.spectatorService.handleDrop(event);
    }

    @EventHandler
    public void onPlayerPickupItem(PlayerPickupItemEvent event) {
        this.spectatorService.handlePickup(event);
    }

    @EventHandler
    public void onPlayerBucketEmpty(PlayerBucketEmptyEvent event) {
        this.spectatorService.handleBucket(event);
    }

    @EventHandler
    public void onPlayerBucketFill(PlayerBucketFillEvent event) {
        this.spectatorService.handleBucketFill(event);
    }

    @EventHandler
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        this.spectatorService.handleHunger(event);
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        this.spectatorService.handleProjectile(event);
    }

    @EventHandler
    public void onPlayerArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
        this.spectatorService.handleArmorStand(event);
    }

    @EventHandler
    public void onPlayerFish(PlayerFishEvent event) {
        this.spectatorService.handleFish(event);
    }

    @EventHandler
    public void onPlayerItemConsume(PlayerItemConsumeEvent event) {
        this.spectatorService.handleConsume(event);
    }

    @EventHandler
    public void onPlayerPortal(PlayerPortalEvent event) {
        this.spectatorService.handlePortal(event);
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        this.spectatorService.handleOpen(event);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        this.spectatorService.handleClick(event);
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        this.spectatorService.handleDrag(event);
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        this.spectatorService.handleMove(event);
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        this.spectatorService.handleRespawn(event);
    }
}

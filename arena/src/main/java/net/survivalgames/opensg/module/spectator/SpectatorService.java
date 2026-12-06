package net.survivalgames.opensg.module.spectator;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.ItemBuilder;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.module.disguise.DisguiseService;
import net.survivalgames.opensg.module.spectator.menu.SpectatorTargets;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.block.Action;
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
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

import java.util.UUID;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class SpectatorService {

    private final OpenSG plugin;

    public SpectatorService(OpenSG plugin) {
        this.plugin = plugin;
    }

    private boolean ghost(Player p) {
        return this.plugin.getGameService().getSpectatorList().contains(p.getUniqueId());
    }

    public void reset(Player p) {
        p.closeInventory();
        p.setItemOnCursor(null);
        p.getInventory().clear();
        p.getInventory().setArmorContents(new ItemStack[4]);
        p.getEnderChest().clear();
        p.setGameMode(GameMode.SURVIVAL);
        p.setFlying(false);
        p.setAllowFlight(false);
        p.spigot().setCollidesWithEntities(true);
        for (PotionEffect effect : p.getActivePotionEffects()) {
            p.removePotionEffect(effect.getType());
        }

        p.setFireTicks(0);
        p.setFallDistance(0);
        p.setFoodLevel(20);
        p.setSaturation(20);
        p.setExhaustion(0);
        p.setTotalExperience(0);
        p.setLevel(0);
        p.setExp(0);
        p.setNoDamageTicks(0);
        p.setVelocity(new Vector());
        if (!p.isDead()) {
            p.setHealth(p.getMaxHealth());
        }
        for (Player other : this.plugin.getServer().getOnlinePlayers()) {
            other.showPlayer(p);
        }

        p.updateInventory();
    }

    public void enter(Player p) {
        reset(p);
        p.setAllowFlight(true);
        p.setFlying(true);
        p.getInventory().setItem(0, new ItemBuilder(Material.COMPASS).name("&bTeleport to player").build());
        p.spigot().setCollidesWithEntities(false);
        for (Player other : this.plugin.getServer().getOnlinePlayers()) {
            if (!other.equals(p)) {
                other.hidePlayer(p);
            }
        }
    }

    private boolean ghostEntity(Entity entity) {
        if (entity instanceof Player) {
            return ghost((Player)entity);
        }

        if (entity instanceof Projectile && ((Projectile)entity).getShooter() instanceof Player) {
            return ghost((Player)((Projectile)entity).getShooter());
        }

        return false;
    }

    public void handleVehicleDestroy(VehicleDestroyEvent e) {
        if (ghostEntity(e.getAttacker())) {
            e.setCancelled(true);
        }
    }

    public void handleVehicleDamage(VehicleDamageEvent e) {
        if (ghostEntity(e.getAttacker())) {
            e.setCancelled(true);
        }
    }

    public void handleVehicleEnter(VehicleEnterEvent e) {
        if (ghostEntity(e.getEntered())) {
            e.setCancelled(true);
        }
    }

    public void handleHangingBreak(HangingBreakByEntityEvent e) {
        if (ghostEntity(e.getRemover())) {
            e.setCancelled(true);
        }
    }

    public void handleIgnite(BlockIgniteEvent e) {
        if (ghostEntity(e.getIgnitingEntity())) {
            e.setCancelled(true);
        }
    }

    public void handleDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player && ghost((Player)e.getEntity())) {
            e.setCancelled(true);
        }
    }

    public void handleAttack(EntityDamageByEntityEvent e) {
        Entity d = e.getDamager();
        if (d instanceof Player && ghost((Player)d)) {
            e.setCancelled(true);
        }
        if (d instanceof Projectile && ((Projectile)d).getShooter() instanceof Player && ghost((Player)((Projectile)d).getShooter())) {
            e.setCancelled(true);
        }
    }

    public void handleInteract(PlayerInteractEvent e) {
        if (ghost(e.getPlayer()) && !this.plugin.getWaterClutchService().jumping(e.getPlayer())) {
            e.setCancelled(true);
            if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
                ItemStack held = e.getPlayer().getItemInHand();
                if (held != null && held.getType() == Material.COMPASS) {
                    openSpectators(e.getPlayer());
                }
            }
        }
    }

    public void handleInteractEntity(PlayerInteractEntityEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleBreakBlock(BlockBreakEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handlePlace(BlockPlaceEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleDrop(PlayerDropItemEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handlePickup(PlayerPickupItemEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleBucket(PlayerBucketEmptyEvent e) {
        if (ghost(e.getPlayer()) && !this.plugin.getWaterClutchService().jumping(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleBucketFill(PlayerBucketFillEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleHunger(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player && ghost((Player)e.getEntity())) {
            e.setCancelled(true);
        }
    }

    public void handleProjectile(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Player && ghost((Player)e.getEntity().getShooter())) {
            e.setCancelled(true);
        }
    }

    public void handleArmorStand(PlayerArmorStandManipulateEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleFish(PlayerFishEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleConsume(PlayerItemConsumeEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handlePortal(PlayerPortalEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    public void handleOpen(InventoryOpenEvent e) {
        if (e.getPlayer() instanceof Player && ghost((Player)e.getPlayer()) && !TextUtils.translate("&bAlive players").equals(e.getInventory().getTitle())) {
            e.setCancelled(true);
        }
    }

    public void handleClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player && ghost((Player)e.getWhoClicked())) {
            e.setCancelled(true);
            if (!TextUtils.translate("&bAlive players").equals(e.getInventory().getTitle())) {
                return;
            }

            ItemStack item = e.getCurrentItem();
            if (item == null || item.getType() != Material.SKULL_ITEM || !item.hasItemMeta()) {
                return;
            }

            if (!(e.getInventory().getHolder() instanceof SpectatorTargets)) {
                return;
            }

            SpectatorTargets menu = (SpectatorTargets)e.getInventory().getHolder();
            UUID id = menu.get(e.getRawSlot());
            Player target = id == null ? null : Bukkit.getPlayer(id);
            if (target != null && this.plugin.getGameService().getPlayerList().contains(target.getUniqueId())) {
                Player spectator = (Player)e.getWhoClicked();
                spectator.closeInventory();
                spectator.teleport(target.getLocation());
            }
        }
    }

    public void handleDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player && ghost((Player)e.getWhoClicked())) {
            e.setCancelled(true);
        }
    }

    private void openSpectators(Player spectator) {
        SpectatorTargets menu = new SpectatorTargets();
        Inventory inv = Bukkit.createInventory(menu, 54, TextUtils.translate("&bAlive players"));

        menu.setInventory(inv);
        for (UUID id : this.plugin.getGameService().getPlayerList()) {
            Player target = Bukkit.getPlayer(id);

            if (target == null) {
                continue;
            }

            String name = DisguiseService.name(target);
            ItemStack head = new ItemBuilder(Material.SKULL_ITEM)
                    .data(3)
                    .name("&f" + name)
                    .meta(SkullMeta.class, meta -> meta.setOwner(name))
                    .build();
            int slot = inv.firstEmpty();
            if (slot < 0) {
                break;
            }

            menu.put(slot, id);
            inv.setItem(slot, head);
        }

        spectator.openInventory(inv);
    }

    public void handleMove(PlayerMoveEvent e) {
        if (ghost(e.getPlayer()) && e.getTo() != null && e.getTo().getY() < 1) {
            World w = this.plugin.getArenaWorldService().getActive();
            if (w != null) {
                e.setTo(w.getSpawnLocation().add(0, 2, 0));
            }
        }
    }

    public void handleRespawn(PlayerRespawnEvent e) {
        if (ghost(e.getPlayer())) {
            World w = this.plugin.getArenaWorldService().getActive();
            if (w != null) {
                e.setRespawnLocation(w.getSpawnLocation().add(0, 2, 0));
            }
        }
    }
}

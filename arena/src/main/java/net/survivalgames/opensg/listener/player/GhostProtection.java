package net.survivalgames.opensg.listener.player;
import net.survivalgames.opensg.SGPlugin;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
public final class GhostProtection implements Listener {
    private final SGPlugin plugin;
    public GhostProtection(SGPlugin plugin){this.plugin=plugin;}
    private boolean ghost(Player p){return plugin.getGameHandler().getSpectatorList().contains(p.getUniqueId());}
    public static void reset(Player p){
        p.closeInventory(); p.setItemOnCursor(null); p.getInventory().clear(); p.getInventory().setArmorContents(new ItemStack[4]); p.getEnderChest().clear();
        p.setGameMode(GameMode.SURVIVAL); p.setFlying(false); p.setAllowFlight(false);
        p.spigot().setCollidesWithEntities(true);
        for(PotionEffect effect:p.getActivePotionEffects()) p.removePotionEffect(effect.getType());
        p.setFireTicks(0); p.setFallDistance(0); p.setFoodLevel(20); p.setSaturation(20); p.setExhaustion(0); p.setTotalExperience(0); p.setLevel(0); p.setExp(0); p.setNoDamageTicks(0); p.setVelocity(new org.bukkit.util.Vector());
        if(!p.isDead()) p.setHealth(p.getMaxHealth());
        for(Player other:Bukkit.getOnlinePlayers())other.showPlayer(p); p.updateInventory();
    }
    public static void enter(Player p){reset(p);p.setAllowFlight(true);p.setFlying(true);
        ItemStack compass=new ItemStack(Material.COMPASS); ItemMeta meta=compass.getItemMeta();
        meta.setDisplayName("§bTeleport to player"); compass.setItemMeta(meta);
        p.getInventory().setItem(0,compass);p.spigot().setCollidesWithEntities(false);for(Player other:Bukkit.getOnlinePlayers()) if(!other.equals(p)) other.hidePlayer(p);}
    private boolean ghostEntity(Entity entity) {
        if(entity instanceof Player) return ghost((Player)entity);
        if(entity instanceof Projectile && ((Projectile)entity).getShooter() instanceof Player)
            return ghost((Player)((Projectile)entity).getShooter());
        return false;
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void vehicleDestroy(org.bukkit.event.vehicle.VehicleDestroyEvent e){if(ghostEntity(e.getAttacker()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void vehicleDamage(org.bukkit.event.vehicle.VehicleDamageEvent e){if(ghostEntity(e.getAttacker()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void vehicleEnter(org.bukkit.event.vehicle.VehicleEnterEvent e){if(ghostEntity(e.getEntered()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void hangingBreak(org.bukkit.event.hanging.HangingBreakByEntityEvent e){if(ghostEntity(e.getRemover()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void ignite(BlockIgniteEvent e){if(ghostEntity(e.getIgnitingEntity()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void damage(EntityDamageEvent e){if(e.getEntity() instanceof Player && ghost((Player)e.getEntity())) e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST) public void attack(EntityDamageByEntityEvent e){Entity d=e.getDamager();if(d instanceof Player && ghost((Player)d))e.setCancelled(true);if(d instanceof Projectile && ((Projectile)d).getShooter() instanceof Player && ghost((Player)((Projectile)d).getShooter()))e.setCancelled(true);}
    @EventHandler public void interact(PlayerInteractEvent e){if(ghost(e.getPlayer()) && !plugin.getWaterClutch().jumping(e.getPlayer())) {e.setCancelled(true); if(e.getAction()==Action.RIGHT_CLICK_AIR || e.getAction()==Action.RIGHT_CLICK_BLOCK) {
        ItemStack held=e.getPlayer().getItemInHand(); if(held!=null && held.getType()==Material.COMPASS) openSpectators(e.getPlayer());
    }}}
    @EventHandler public void interactEntity(PlayerInteractEntityEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void breakBlock(BlockBreakEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void place(BlockPlaceEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void drop(PlayerDropItemEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void pickup(PlayerPickupItemEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void bucket(PlayerBucketEmptyEvent e){if(ghost(e.getPlayer()) && !plugin.getWaterClutch().jumping(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void bucketFill(PlayerBucketFillEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void hunger(FoodLevelChangeEvent e){if(e.getEntity() instanceof Player && ghost((Player)e.getEntity()))e.setCancelled(true);}
    @EventHandler public void projectile(ProjectileLaunchEvent e){if(e.getEntity().getShooter() instanceof Player && ghost((Player)e.getEntity().getShooter()))e.setCancelled(true);}
    @EventHandler public void armorStand(PlayerArmorStandManipulateEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void fish(PlayerFishEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void consume(PlayerItemConsumeEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void portal(PlayerPortalEvent e){if(ghost(e.getPlayer()))e.setCancelled(true);}
    @EventHandler public void open(InventoryOpenEvent e){if(e.getPlayer() instanceof Player && ghost((Player)e.getPlayer()) && !"§bAlive players".equals(e.getInventory().getTitle()))e.setCancelled(true); }
    @EventHandler public void click(InventoryClickEvent e){if(e.getWhoClicked() instanceof Player && ghost((Player)e.getWhoClicked())) {
        e.setCancelled(true); if(!"§bAlive players".equals(e.getInventory().getTitle()))return;
        ItemStack item=e.getCurrentItem(); if(item==null || item.getType()!=Material.SKULL_ITEM || !item.hasItemMeta())return;
        if(!(e.getInventory().getHolder() instanceof Targets))return;
        java.util.UUID id=((Targets)e.getInventory().getHolder()).players.get(e.getRawSlot());
        Player target=id==null?null:Bukkit.getPlayer(id);
        if(target!=null && plugin.getGameHandler().getPlayerList().contains(target.getUniqueId())) {
            Player spectator=(Player)e.getWhoClicked(); spectator.closeInventory(); spectator.teleport(target.getLocation());
        }
    }}
    @EventHandler public void drag(InventoryDragEvent e){if(e.getWhoClicked() instanceof Player && ghost((Player)e.getWhoClicked()))e.setCancelled(true);}
    private static final class Targets implements org.bukkit.inventory.InventoryHolder {
        final java.util.Map<Integer,java.util.UUID> players=new java.util.HashMap<>();
        Inventory inventory;
        public Inventory getInventory(){return inventory;}
    }
    private void openSpectators(Player spectator) {
        Targets menu=new Targets(); Inventory inv=Bukkit.createInventory(menu,54,"§bAlive players"); menu.inventory=inv;
        for(java.util.UUID id:plugin.getGameHandler().getPlayerList()) {
            Player target=Bukkit.getPlayer(id); if(target==null)continue;
            ItemStack head=new ItemStack(Material.SKULL_ITEM,1,(short)3);
            org.bukkit.inventory.meta.SkullMeta meta=(org.bukkit.inventory.meta.SkullMeta)head.getItemMeta();
            String name=net.survivalgames.opensg.DisguiseRenderer.name(target);meta.setOwner(name);meta.setDisplayName("§f"+name);head.setItemMeta(meta);
            int slot=inv.firstEmpty();if(slot<0)break;menu.players.put(slot,id);inv.setItem(slot,head);
        }
        spectator.openInventory(inv);
    }
    @EventHandler public void move(PlayerMoveEvent e){if(ghost(e.getPlayer()) && e.getTo()!=null && e.getTo().getY()<1){World w=plugin.getArenaWorldManager().getActive();if(w!=null)e.setTo(w.getSpawnLocation().add(0,2,0));}}
    @EventHandler public void respawn(PlayerRespawnEvent e){if(ghost(e.getPlayer())){World w=plugin.getArenaWorldManager().getActive();if(w!=null)e.setRespawnLocation(w.getSpawnLocation().add(0,2,0));}}
}

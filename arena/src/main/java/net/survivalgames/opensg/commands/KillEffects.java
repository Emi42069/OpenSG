package net.survivalgames.opensg.commands;

import net.survivalgames.opensg.SGPlugin;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.*;

public final class KillEffects implements CommandExecutor, Listener {
 private final SGPlugin plugin;
 private final Map<UUID,String> preferences = new HashMap<>();
 private final Set<UUID> pending = new HashSet<>();
 private static KillEffects instance;
 private void load(Player p) {
  UUID id=p.getUniqueId();
  if(!pending.add(id))return;
  String legacy=plugin.getConfig().getString("kill-effects."+id,"none");
  plugin.getStatsHandler().queueRating(() -> {
   try {
    String stored=plugin.getStatsHandler().getKillEffect(id);
    String effect=stored==null?legacy:stored;
    if(!Arrays.asList(EFFECTS).contains(effect))effect="none";
    if(stored==null && !effect.equals("none")) plugin.getStatsHandler().setKillEffect(id,effect);
    final String value=effect;
    Bukkit.getScheduler().runTask(plugin,()->{pending.remove(id); Player current=Bukkit.getPlayer(id); if(current!=null)preferences.put(id,value);});
   } catch(java.sql.SQLException ex){plugin.getLogger().warning("Kill effect load failed: "+ex); Bukkit.getScheduler().runTask(plugin,()->pending.remove(id));}
  });
 }
 @EventHandler public void join(org.bukkit.event.player.PlayerJoinEvent e){load(e.getPlayer());}
 @EventHandler public void quit(org.bukkit.event.player.PlayerQuitEvent e){preferences.remove(e.getPlayer().getUniqueId());}

 private static final String TITLE = "Kill Effects";
 private static final String[] EFFECTS = {"none","lightning","flame","smoke","blood","hearts","explosion"};
 private static final Material[] ICONS = {Material.BARRIER,Material.GOLD_AXE,Material.BLAZE_POWDER,Material.COAL,Material.REDSTONE,Material.RED_ROSE,Material.TNT};
 public KillEffects(SGPlugin plugin) { this.plugin=plugin; instance=this; plugin.getServer().getPluginManager().registerEvents(this,plugin); for(Player p:Bukkit.getOnlinePlayers())load(p); }
 private void select(Player p,String effect) {
  UUID id=p.getUniqueId();
  if(!pending.add(id)){p.sendMessage("§7Please wait.");return;}
  plugin.getStatsHandler().queueRating(()->{
   try {plugin.getStatsHandler().setKillEffect(id,effect);
    Bukkit.getScheduler().runTask(plugin,()->{pending.remove(id);Player current=Bukkit.getPlayer(id);if(current!=null){preferences.put(id,effect);current.sendMessage("§dKill effect: §f"+effect);}});
   }catch(java.sql.SQLException ex){plugin.getLogger().warning("Kill effect save failed: "+ex);Bukkit.getScheduler().runTask(plugin,()->{pending.remove(id);if(p.isOnline())p.sendMessage("§cCould not save kill effect.");});}
  });
 }
 public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
  if (!(sender instanceof Player)) return true;
  Player p=(Player)sender;
  if (!p.hasPermission("celestia.donor.killeffects")) {p.sendMessage("§cThis is a Donor perk.");return true;}
  if(!preferences.containsKey(p.getUniqueId())){load(p);p.sendMessage("§7Loading preferences. Try again shortly.");return true;}
  if(args.length==1 && Arrays.asList(EFFECTS).contains(args[0].toLowerCase(Locale.ROOT))) {select(p,args[0].toLowerCase(Locale.ROOT));return true;}
  Inventory inv=Bukkit.createInventory(null,27,TITLE);
  for(int i=0;i<EFFECTS.length;i++) {
   ItemStack item=new ItemStack(ICONS[i]); ItemMeta meta=item.getItemMeta();
   meta.setDisplayName("§d"+EFFECTS[i]);
   meta.setLore(Arrays.asList("§7Left click to select", "§7Right click to preview", EFFECTS[i].equals(preferences.getOrDefault(p.getUniqueId(),"none"))?"§aSelected":"§8Not selected"));
   item.setItemMeta(meta);inv.setItem(10+i,item);
  }
  p.openInventory(inv);return true;
 }
 @EventHandler public void click(InventoryClickEvent e) {
  if(!TITLE.equals(e.getView().getTitle()))return; e.setCancelled(true);
  if(!(e.getWhoClicked() instanceof Player))return;
  Player p=(Player)e.getWhoClicked(); int i=e.getRawSlot()-10;
  if(i<0||i>=EFFECTS.length||!p.hasPermission("celestia.donor.killeffects"))return;
  p.closeInventory(); if(e.isRightClick()) render(EFFECTS[i],p.getLocation().add(0,1,0),p); else select(p,EFFECTS[i]);
 }
 @EventHandler public void drag(InventoryDragEvent e) {if(TITLE.equals(e.getView().getTitle()))e.setCancelled(true);}
 public static void play(SGPlugin plugin, Player killer, Location loc) {
  if(instance!=null && killer.hasPermission("celestia.donor.killeffects"))render(instance.preferences.getOrDefault(killer.getUniqueId(),"none"),loc,null);
 }
 private static void render(String effect,Location loc,Player preview) {
  if(effect.equals("none"))return;
  Effect particle; int data=0;
  switch(effect){
   case "lightning": if(preview==null)loc.getWorld().strikeLightningEffect(loc);else preview.playSound(loc,Sound.AMBIENCE_THUNDER,1,1);return;
   case "flame":particle=Effect.MOBSPAWNER_FLAMES;break;
   case "blood":particle=Effect.STEP_SOUND;data=Material.REDSTONE_BLOCK.getId();break;
   case "hearts":particle=Effect.HEART;break;
   case "explosion":particle=Effect.EXPLOSION_LARGE;break;
   default:particle=Effect.SMOKE;data=4;
  }
  for(int i=0;i<12;i++){double a=i*Math.PI/6;Location at=loc.clone().add(Math.cos(a)*0.65,0.7,Math.sin(a)*0.65);if(preview==null)at.getWorld().playEffect(at,particle,data);else preview.playEffect(at,particle,data);}
 }
}

package net.survivalgames.opensg.admin;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.settings.GameSettings;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.map.SGMap;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import java.io.*;
import java.util.*;

/** Reconstructed from the SG-1 bytecode; no external dependencies. */
public final class AdminPanel implements Listener, CommandExecutor {
    private final SGPlugin plugin;
    private final File file;
    private final YamlConfiguration config;
    private final Set<String> disabled;
    private long liveSince;
    private static final String MAIN="SG Admin | Main", MAPS="SG Admin | Maps", TIMERS="SG Admin | Timers", DM="SG Admin | Deathmatch", CONFIRM="SG Admin | Confirm start";
    private final Map<UUID,Integer> pages = new HashMap<>();
    public AdminPanel(SGPlugin plugin) {
        this.plugin=plugin;
        file=new File(plugin.getDataFolder(),"admin-settings.yml");
        config=YamlConfiguration.loadConfiguration(file);
        disabled=new HashSet<>(config.getStringList("maps.disabled"));
        if(!config.contains("deathmatch.players-remaining"))config.set("deathmatch.players-remaining",4);
        if(!config.contains("deathmatch.time-limit-seconds"))config.set("deathmatch.time-limit-seconds",1200);
        if(!config.contains("deathmatch.countdown-seconds"))config.set("deathmatch.countdown-seconds",60);
        save();
        Bukkit.getPluginManager().registerEvents(this,plugin);
        plugin.getCommand("sgadmin").setExecutor(this);
    }
    public void onStateChange(GameState state) { if(state==GameState.LIVEGAME) liveSince=System.currentTimeMillis(); }
    public int getGraceRemainingSeconds() {
        if (plugin.getGameHandler().getGameState() != GameState.LIVEGAME) return 0;
        long remaining = getGraceSeconds() * 1000L - (System.currentTimeMillis() - liveSince);
        return (int) Math.max(0L, (remaining + 999L) / 1000L);
    }
    private int number(String key,int fallback,int min,int max) { return Math.max(min,Math.min(max,config.getInt(key,fallback))); }
    public int getMinimumPlayers(){return number("minimum-players",6,1,100);}
    public int getMaximumPlayers(){return number("maximum-players",24,getMinimumPlayers(),100);}
    public int getPoolSize(){return number("maps.pool-size",8,1,8);}
    public int getGraceSeconds(){return number("grace-seconds",30,0,600);}
    public int getDMPlayers(){return number("deathmatch.players-remaining",4,2,100);}
    public int getDMTime(){return number("deathmatch.time-limit-seconds",1200,60,7200);}
    public int getDMCountdown(){return number("deathmatch.countdown-seconds",60,5,300);}
    private boolean allowed(Player p,String permission){return p.hasPermission("opensg.admin")||p.hasPermission(permission);}
    public boolean anyAdmin(Player p){return allowed(p,"opensg.admin.start")||allowed(p,"opensg.admin.timers")||allowed(p,"opensg.admin.maps");}
    public boolean isMapEnabled(String id){return !disabled.contains(id);}
    public void applySettings(GameSettings s){
        s.setMinimumPlayers(number("minimum-players",6,1,100));
        s.setMaximumPlayers(number("maximum-players",24,s.getMinimumPlayers(),100));
        s.setLobbyLength(number("lobby-seconds",60,10,3600));
        s.setPreGameLength(number("pregame-seconds",30,5,300));
        s.setLiveGameLength(getDMTime());
        s.setPreDeathmatchTime(getDMCountdown());
    }
    private void save(){config.set("maps.disabled",new ArrayList<>(disabled));try{file.getParentFile().mkdirs();config.save(file);}catch(IOException e){plugin.getLogger().warning("Cannot save admin settings: "+e.getMessage());}}
    private ItemStack item(Material material,String name,String... lore){ItemStack i=new ItemStack(material);ItemMeta m=i.getItemMeta();m.setDisplayName(name);if(lore.length>0)m.setLore(Arrays.asList(lore));i.setItemMeta(m);return i;}
    private ItemStack timerItem(String name,int seconds,String description,String range){
        return item(Material.WATCH,"§f"+name+": "+String.format("%d:%02d",seconds/60,seconds%60),"§7"+description,"§7Range: "+range,"","§aLeft click: +5s","§cRight click: -5s","§fShift click: +/-25s","§7Active lobby/pregame timer restarts when changed.");
    }
    private void show(Player p,String title){
        Bukkit.getScheduler().runTask(plugin, () -> { if(p.isOnline() && anyAdmin(p) && (!(title.equals(MAPS)) || allowed(p,"opensg.admin.maps")) && (!(title.equals(TIMERS)||title.equals(DM)) || allowed(p,"opensg.admin.timers")) && (!title.equals(CONFIRM) || allowed(p,"opensg.admin.start"))) open(p,title); });
    }
    private void open(Player p,String title){
        Inventory inv=Bukkit.createInventory(null,title.equals(MAPS)?54:27,title);
        GameSettings s=plugin.getGameHandler().getGameSettings();
        if(title.equals(MAIN)){
            if(allowed(p,"opensg.admin.timers"))inv.setItem(10,item(Material.PAPER,"§fMinimum players: "+s.getMinimumPlayers()));
            if(allowed(p,"opensg.admin.timers"))inv.setItem(12,item(Material.PAPER,"§fMaximum players: "+s.getMaximumPlayers()));
            if(allowed(p,"opensg.admin.maps"))inv.setItem(14,item(Material.MAP,"§aMaps"));
            if(allowed(p,"opensg.admin.timers")){inv.setItem(16,item(Material.WATCH,"§aTimers"));inv.setItem(18,item(Material.DIAMOND_SWORD,"§dDeathmatch settings"));}
            if(allowed(p,"opensg.admin.start"))inv.setItem(22,item(Material.EMERALD,"§aForce start"));
        } else if(title.equals(MAPS)){
            List<SGMap> maps=plugin.getMapHandler().getAllMaps();int page=pages.getOrDefault(p.getUniqueId(),0);
            for(int i=0;i<45&&page*45+i<maps.size();i++){SGMap m=maps.get(page*45+i);String status=plugin.getMapHandler().status(m); inv.setItem(i,item(status.equals("READY")?Material.EMERALD:Material.REDSTONE,"§f"+m.getId(),"§7"+m.getDisplayName(),"§7Status: "+status,"§7Spawns: "+m.getSpawnPoints().size(),"§7Click to toggle"));}
            inv.setItem(46,item(Material.COMPASS,"§aScan maps","§7Discover new arena folders"));inv.setItem(45,item(Material.ARROW,"§fPrevious"));inv.setItem(49,item(Material.MAP,"§fPool size: "+getPoolSize()));inv.setItem(53,item(Material.ARROW,"§fNext"));inv.setItem(48,item(Material.BARRIER,"§cBack"));
        } else if(title.equals(TIMERS)){
            inv.setItem(10,timerItem("Lobby",s.getLobbyLength(),"Voting countdown before teleport.","10–3600 seconds"));inv.setItem(13,timerItem("Pregame",s.getPreGameLength(),"Countdown at arena spawns before play.","5–300 seconds"));inv.setItem(16,timerItem("Grace",getGraceSeconds(),"PvP protection after the game starts.","0–600 seconds"));inv.setItem(22,item(Material.BARRIER,"§cBack"));
        } else if(title.equals(DM)){
            inv.setItem(10,item(Material.SKULL_ITEM,"§dDM Starts At: §f"+getDMPlayers()+" players","§7First condition reached wins","§aLeft click +1 | §cRight click -1","§7Shift: +/-5 players"));
            inv.setItem(13,item(Material.WATCH,"§dTime Limit: §f"+(getDMTime()/60)+" minutes","§7Elapsed since live game begins","§aLeft click +1m | §cRight click -1m","§7Shift: +/-5m"));
            inv.setItem(16,item(Material.REDSTONE,"§dDM Countdown: §f"+getDMCountdown()+" seconds","§7Before teleport to DM","§aLeft click +5s | §cRight click -5s","§7Shift: +/-25s"));
            inv.setItem(22,item(Material.BARRIER,"§cBack"));
        } else {inv.setItem(11,item(Material.EMERALD,"§aConfirm"));inv.setItem(15,item(Material.BARRIER,"§cCancel"));}
        p.openInventory(inv);
    }
    public boolean onCommand(CommandSender s,Command c,String label,String[] args){if(!(s instanceof Player)){s.sendMessage("In-game command only.");return true;}if(!anyAdmin((Player)s)){s.sendMessage("§cNo permission.");return true;}show((Player)s,MAIN);return true;}
    private boolean menu(String t){return MAIN.equals(t)||MAPS.equals(t)||TIMERS.equals(t)||DM.equals(t)||CONFIRM.equals(t);}
    @EventHandler public void onDrag(InventoryDragEvent e){if(menu(e.getInventory().getTitle()))e.setCancelled(true);}
    @EventHandler public void onClick(InventoryClickEvent e){
        String t=e.getInventory().getTitle();if(!menu(t))return;e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player))return;Player p=(Player)e.getWhoClicked();if(!anyAdmin(p)){p.closeInventory();return;}
        if((t.equals(MAPS)&&!allowed(p,"opensg.admin.maps")) || ((t.equals(TIMERS)||t.equals(DM))&&!allowed(p,"opensg.admin.timers")) || (t.equals(CONFIRM)&&!allowed(p,"opensg.admin.start"))){p.closeInventory();return;}
        int slot=e.getRawSlot();if(slot<0||slot>=e.getInventory().getSize())return;
        if(!e.isLeftClick()&&!e.isRightClick())return;int delta=e.isRightClick()?-1:1; if(e.isShiftClick())delta*=5;
        GameSettings s=plugin.getGameHandler().getGameSettings();boolean lobby=plugin.getGameHandler().getGameState()==GameState.LOBBY;
        if(t.equals(MAIN)){
            if(slot==14 && allowed(p,"opensg.admin.maps")){pages.put(p.getUniqueId(),0);show(p,MAPS);return;}if(slot==16 && allowed(p,"opensg.admin.timers")){show(p,TIMERS);return;}if(slot==18 && allowed(p,"opensg.admin.timers")){show(p,DM);return;}if(slot==22 && allowed(p,"opensg.admin.start")){show(p,CONFIRM);return;}
            if(slot==10)config.set("minimum-players",Math.max(1,Math.min(s.getMaximumPlayers(),s.getMinimumPlayers()+delta)));
            else if(slot==12)config.set("maximum-players",Math.max(s.getMinimumPlayers(),Math.min(100,s.getMaximumPlayers()+delta)));else return;
            if(!allowed(p,"opensg.admin.timers"))return;applySettings(s);save();if(lobby && !plugin.getMapEditor().active()) plugin.getMapHandler().refreshPool();show(p,MAIN);
        } else if(t.equals(MAPS)){
            if(slot==48){show(p,MAIN);return;}int page=pages.getOrDefault(p.getUniqueId(),0);List<SGMap> maps=plugin.getMapHandler().getAllMaps();
            if(slot==45||slot==53){pages.put(p.getUniqueId(),Math.max(0,Math.min(Math.max(0,(maps.size()-1)/45),page+(slot==45?-1:1))));show(p,MAPS);return;}
            if(!lobby || plugin.getMapEditor().active()){p.sendMessage("§cMap changes are only allowed in lobby.");return;}
            if(slot==46){try{int n=plugin.getMapHandler().scan();plugin.getMapHandler().refreshPool();p.sendMessage("§aImported "+n+" maps.");}catch(RuntimeException ex){p.sendMessage("§cScan failed: "+ex.getMessage());}show(p,MAPS);return;}
            if(slot==49)config.set("maps.pool-size",Math.max(1,Math.min(8,getPoolSize()+delta)));
            else if(slot<45&&page*45+slot<maps.size()){String id=maps.get(page*45+slot).getId();if(disabled.contains(id))disabled.remove(id);else {disabled.add(id);}}else return;
            save();plugin.getMapHandler().buildPool();Bukkit.getOnlinePlayers().forEach(q->{plugin.getVoteManager().clearVoteItems(q);plugin.getVoteManager().giveVoteItems(q);});show(p,MAPS);
        } else if(t.equals(TIMERS)){
            if(slot==22){show(p,MAIN);return;}if(slot==10)config.set("lobby-seconds",Math.max(10,Math.min(3600,s.getLobbyLength()+delta*5)));else if(slot==13)config.set("pregame-seconds",Math.max(5,Math.min(300,s.getPreGameLength()+delta*5)));else if(slot==16)config.set("grace-seconds",Math.max(0,Math.min(600,getGraceSeconds()+delta*5)));else return;
            int oldLobby=s.getLobbyLength(), oldPregame=s.getPreGameLength();
            applySettings(s);
            GameState state=plugin.getGameHandler().getGameState();
            if(state==GameState.LOBBY && oldLobby!=s.getLobbyLength()) plugin.getGameHandler().getGameTimer().setTime(s.getLobbyLength());
            if(state==GameState.PREGAME && oldPregame!=s.getPreGameLength()) plugin.getGameHandler().getGameTimer().setTime(s.getPreGameLength());
            save();show(p,TIMERS);
        } else if(t.equals(DM)){
            if(slot==22){show(p,MAIN);return;}
            if(slot==10)config.set("deathmatch.players-remaining",Math.max(2,Math.min(100,getDMPlayers()+delta)));
            else if(slot==13)config.set("deathmatch.time-limit-seconds",Math.max(60,Math.min(7200,getDMTime()+delta*60)));
            else if(slot==16)config.set("deathmatch.countdown-seconds",Math.max(5,Math.min(300,getDMCountdown()+delta*5)));
            else return;
            save();p.sendMessage("§d" + network.settings.NetworkBrand.NAME + " §7» §fDeathmatch settings saved for next game.");show(p,DM);
        } else if(slot==15){show(p,MAIN);}else if(slot==11){Bukkit.getScheduler().runTask(plugin, () -> { p.closeInventory(); if(p.isOnline() && allowed(p,"opensg.admin.start") && !plugin.getGameHandler().forceStart()) p.sendMessage("§cCannot start: must be in lobby with players and a playable map."); });}
    }
    @EventHandler(ignoreCancelled=true) public void onDamage(EntityDamageByEntityEvent e){
        if(!(e.getEntity() instanceof Player))return;
        boolean pvp=e.getDamager() instanceof Player || (e.getDamager() instanceof Projectile && ((Projectile)e.getDamager()).getShooter() instanceof Player);
        if(pvp&&getGraceRemainingSeconds()>0)e.setCancelled(true);
    }
}

package net.survivalgames.opensg.editor;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.map.SGMap;
import net.survivalgames.opensg.game.state.GameState;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.ArmorStand;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.io.*;
import java.util.*;

public final class MapEditor implements Listener, CommandExecutor {
    private final SGPlugin plugin;
    private Player owner;
    private final Map<UUID, PlayerSnapshot> participants = new LinkedHashMap<>();
    private static final class PlayerSnapshot {
        final ItemStack[] contents, armor; final Location previous; final GameMode mode; final boolean flight, flying;
        PlayerSnapshot(Player p) { contents=p.getInventory().getContents(); armor=p.getInventory().getArmorContents(); previous=p.getLocation().clone(); mode=p.getGameMode(); flight=p.getAllowFlight(); flying=p.isFlying(); }
    }
    private boolean preparing;
    private final Set<UUID> builders = new HashSet<>();
    private YamlConfiguration buildBlocks;
    private boolean building(Player p) { return editing(p) && builders.contains(p.getUniqueId()) && p.hasPermission("opensg.editor") && p.hasPermission("opensg.editor.build") && p.getWorld().equals(plugin.getArenaWorldManager().getActive()); }
    private void toggleBuild(Player p) {
        if (!p.hasPermission("opensg.editor.build") || !p.hasPermission("opensg.editor")) { p.sendMessage("§cNo permission."); return; }
        if (!builders.remove(p.getUniqueId())) builders.add(p.getUniqueId());
        buildTool(p); p.sendMessage("§fBuild Mode: " + (building(p) ? "§aON" : "§cOFF"));
    }
    private void buildTool(Player p) {
        if (!p.hasPermission("opensg.editor.build")) return;
        ItemStack item=tool(Material.INK_SACK, building(p)?"§aBuild Mode: ON":"§cBuild Mode: OFF");
        item.setDurability((short)(building(p)?10:8)); p.getInventory().setItem(8,item);
    }
    private void recordBuild(Block b, Material type, byte data) {
        String k=key(b); buildBlocks.set(k+".type",type.name()); buildBlocks.set(k+".data",data & 255);
        chestBlocks.set(k,null);
        if(type!=Material.CHEST && type!=Material.TRAPPED_CHEST && type!=Material.ENDER_CHEST) tiers.set(k,null);
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void buildPlace(org.bukkit.event.block.BlockPlaceEvent e) {
        if (!building(e.getPlayer())) return;
        if(e instanceof org.bukkit.event.block.BlockMultiPlaceEvent) {
            for(org.bukkit.block.BlockState old:((org.bukkit.event.block.BlockMultiPlaceEvent)e).getReplacedBlockStates()) {
                Block b=old.getBlock(); recordBuild(b,b.getType(),b.getData());
            }
        } else { Block b=e.getBlockPlaced(); recordBuild(b,b.getType(),b.getData()); }
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void buildBreak(org.bukkit.event.block.BlockBreakEvent e) {
        if (!building(e.getPlayer())) return;
        Block b=e.getBlock(); recordBuild(b,Material.AIR,(byte)0);
    }

    private SGMap map;
    private ItemStack[] contents, armor;
    private Location previous;
    private GameMode mode;
    private boolean flight, flying;
    private YamlConfiguration tiers;
    private YamlConfiguration chestBlocks;
    private final List<Location> spawns = new ArrayList<>();
    private final List<ArmorStand> spawnMarkers = new ArrayList<>();
    private boolean showingSpawns;
    private void clearMarkers() {
        for (ArmorStand marker : spawnMarkers) marker.remove();
        spawnMarkers.clear();
    }
    private void refreshMarkers() {
        clearMarkers();
        if (!showingSpawns) return;
        int index = 0;
        for (Location location : spawns) {
            ArmorStand marker = location.getWorld().spawn(location, ArmorStand.class);
            spawnMarkers.add(marker);
            marker.setGravity(false);
            marker.setBasePlate(false);
            marker.setArms(true);
            marker.setCustomName("§fSpawn #" + (++index));
            marker.setCustomNameVisible(true);
        }
    }
    @EventHandler public void protectMarker(EntityDamageEvent e) {
        if (spawnMarkers.contains(e.getEntity())) e.setCancelled(true);
    }
    @EventHandler public void protectMarker(PlayerArmorStandManipulateEvent e) {
        if (spawnMarkers.contains(e.getRightClicked())) e.setCancelled(true);
    }
    @EventHandler public void interactMarker(PlayerInteractEntityEvent e) {
        if (spawnMarkers.contains(e.getRightClicked())) e.setCancelled(true);
    }
    public MapEditor(SGPlugin plugin) { this.plugin = plugin; plugin.getCommand("sgedit").setExecutor(this); }
    public boolean active() { return owner != null || preparing; }
    public boolean editing(Player p) { return participants.containsKey(p.getUniqueId()); }
    private ItemStack tool(Material m, String name) { ItemStack i = new ItemStack(m); ItemMeta meta = i.getItemMeta(); meta.setDisplayName(name); i.setItemMeta(meta); return i; }
    public static String key(Block b) { return b.getX()+"_"+b.getY()+"_"+b.getZ(); }
    public static boolean chest(Block b) { return b != null && (b.getType()==Material.CHEST || b.getType()==Material.TRAPPED_CHEST || b.getType()==Material.ENDER_CHEST); }
    public static String chestKey(Block b) {
        String k=key(b);
        if (b.getType()==Material.ENDER_CHEST) return k;
        for (org.bukkit.block.BlockFace f : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.NORTH,org.bukkit.block.BlockFace.SOUTH,org.bukkit.block.BlockFace.EAST,org.bukkit.block.BlockFace.WEST}) { Block n=b.getRelative(f); if(n.getType()==b.getType() && key(n).compareTo(k)<0) k=key(n); }
        return k;
    }
    public File file(SGMap m) { return new File(new File(plugin.getDataFolder(),"chests"),m.getId()+".yml"); }
    @Override public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player) || !sender.hasPermission("opensg.editor")) return true;
        Player p=(Player)sender;
        if(args.length==0 || args[0].equalsIgnoreCase("help")) {
            for(String line : new String[]{"§d§lArena editor", "§f/sgedit <map> §7- Open arena", "§f/sgedit info §7- Draft details", "§f/sgedit showspawns §7- Toggle markers", "§f/sgedit tpspawn <number> §7- Teleport to spawn", "§f/sgedit clearspawns §7- Clear all spawns", "§f/sgedit undospawn §7- Remove last spawn", "§f/sgedit save | exit | ready | cancel", "§f/sgedit build §7- Toggle permanent building", "§aTier I §7/ §dTier II §7- Right click chest with rod", "§fInspector §7- Right click chest; sneak to reset", "§fCompass §7- Add spawn; sneak to remove nearest", "§dPhase-Thru §7- Right click to pass through obstacles", "§fLeaves §7- Left click to temporarily remove"}) p.sendMessage(line);
            return true;
        }
        if (editing(p) && args.length == 2 && args[0].equalsIgnoreCase("tpspawn")) {
            try {
                int n = Integer.parseInt(args[1]);
                if (n < 1 || n > spawns.size()) throw new IllegalArgumentException();
                p.teleport(spawns.get(n - 1));
                p.sendMessage("§fSpawn #" + n);
            } catch (IllegalArgumentException ex) { p.sendMessage("§cInvalid spawn number."); }
            return true;
        }
        if(args.length!=1) { p.sendMessage("§f/sgedit <map> | info | save | ready | exit | cancel | showspawns | clearspawns | undospawn | tpspawn <number>"); return true; }
        String a=args[0];
        if(editing(p)) {
            if(a.equalsIgnoreCase("build")) toggleBuild(p);
            else if(a.equalsIgnoreCase("info")) p.sendMessage("§fAssigned chests: "+tiers.getKeys(false).size()+" | Spawns: "+spawns.size());
            else if(a.equalsIgnoreCase("showspawns")) {
                showingSpawns = !showingSpawns; refreshMarkers();
                p.sendMessage("§fSpawn markers: " + (showingSpawns ? "ON" : "OFF"));
                if (showingSpawns) {
                    int n = 0;
                    for (Location l : spawns) p.sendMessage("§fSpawn #" + (++n) + " §7(" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ() + ")");
                }
            } else if(a.equalsIgnoreCase("clearspawns")) {
                spawns.clear(); refreshMarkers(); p.sendMessage("§aAll spawns removed from draft.");
            } else if(a.equalsIgnoreCase("undospawn")) {
                if(spawns.isEmpty()) p.sendMessage("§cNo spawns to remove.");
                else { spawns.remove(spawns.size()-1); refreshMarkers(); p.sendMessage("§fSpawns: "+spawns.size()); }
            }
            else if(a.equalsIgnoreCase("save")) save(p,false);
            else if(a.equalsIgnoreCase("ready")) { if(spawns.size()<plugin.getAdminPanel().getMaximumPlayers()) p.sendMessage("§cNot enough spawns."); else if(save(p,true)) close(); }
            else if(a.equalsIgnoreCase("exit")) { if(save(p,false)) leaveEditor(p); }
            else if(a.equalsIgnoreCase("cancel")) leaveEditor(p);
            else p.sendMessage("§cFinish the current session first.");
            return true;
        }
        if(active()) {
            if(owner!=null && map!=null && map.getId().equalsIgnoreCase(a)) { joinEditor(p); return true; }
            p.sendMessage("§cAnother map is being edited. Join that map or wait until the session ends."); return true;
        }
        if(plugin.getArenaWorldManager().getActive()!=null || plugin.getGameHandler().getGameState()!=GameState.LOBBY) { p.sendMessage("§cEditor requires the game lobby."); return true; }
        SGMap target=null;
        for(SGMap m:plugin.getMapHandler().getAllMaps()) if(m.getId().equalsIgnoreCase(a)) target=m;
        if(target==null || !target.getId().matches("[A-Za-z0-9_-]+")) { p.sendMessage("§cUnknown or invalid map ID."); return true; }
        final SGMap selected=target;
        if(!plugin.getMapHandler().validFolder(selected.getWorldName())) { p.sendMessage("§cInvalid arena folder."); return true; }
        final java.nio.file.Path source=plugin.getMapHandler().source(selected);
        preparing=true;
        p.sendMessage("§fPreparing editor arena...");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            java.nio.file.Path copy=null;
            try { copy=plugin.getArenaWorldManager().copy(source); }
            catch(Exception ex) { plugin.getLogger().warning("Editor copy failed: "+ex); }
            final java.nio.file.Path ready=copy;
            if(!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                preparing=false;
                if(ready==null || !p.isOnline() || !p.hasPermission("opensg.editor") || plugin.getGameHandler().getGameState()!=GameState.LOBBY || plugin.getArenaWorldManager().getActive()!=null) {
                    if(ready!=null) Bukkit.getScheduler().runTaskAsynchronously(plugin,()->plugin.getArenaWorldManager().discard(ready));
                    if(p.isOnline()) p.sendMessage("§cEditor preparation cancelled or failed.");
                    return;
                }
                try {
                    World w=plugin.getArenaWorldManager().activate(ready);
                    ChestBlocks.apply(plugin,selected,w);
                    BuildBlocks.apply(plugin,selected,w);
                    open(p,selected,w);
                } catch(RuntimeException ex) {
                    plugin.getLogger().warning("Editor activation failed: "+ex);
                    if(owner!=null) close();
                    else if(plugin.getArenaWorldManager().getActive()!=null) plugin.getArenaWorldManager().release();
                    else Bukkit.getScheduler().runTaskAsynchronously(plugin,()->plugin.getArenaWorldManager().discard(ready));
                    p.sendMessage("§cEditor activation failed.");
                }
            });
        });
        return true;
    }
    private void open(Player p, SGMap target, World w) {
        showingSpawns=true; clearMarkers(); map=target; tiers=YamlConfiguration.loadConfiguration(file(map)); chestBlocks=ChestBlocks.load(plugin,map); buildBlocks=BuildBlocks.load(plugin,map); builders.clear(); spawns.clear();
        for(Location l:map.getSpawnPoints()) spawns.add(new Location(w,l.getX(),l.getY(),l.getZ(),l.getYaw(),l.getPitch()));
        owner=p;
        participants.put(p.getUniqueId(), new PlayerSnapshot(p));
        if(!p.teleport(w.getSpawnLocation())) { close(); return; }
        refreshMarkers();
        for(org.bukkit.Chunk chunk:w.getLoadedChunks()) convertChunk(chunk);
        equip(p);

        p.sendMessage("§aEditor: left click leaves or use Phase-Thru to pass through obstacles. Right click chest; inspector + sneak removes. Compass: right click adds your location; sneak removes nearest spawn within 3 blocks. /sgedit exit saves as draft; /sgedit ready confirms and exits.");
    }
    private void equip(Player p) {
        p.setGameMode(GameMode.CREATIVE); p.getInventory().clear(); p.getInventory().setArmorContents(new ItemStack[4]);
        p.getInventory().setItem(0,tool(Material.BLAZE_ROD,"§aTier I")); p.getInventory().setItem(1,tool(Material.BLAZE_ROD,"§dTier II")); p.getInventory().setItem(2,tool(Material.STICK,"§fInspector")); p.getInventory().setItem(3,tool(Material.COMPASS,"§fSpawn Tool")); p.getInventory().setItem(4,tool(Material.ENDER_PEARL,"§dPhase-Thru")); buildTool(p);
    }
    private void joinEditor(Player p) {
        if(editing(p)) return;
        if(!p.hasPermission("opensg.editor")) return;
        World w=plugin.getArenaWorldManager().getActive();
        if(w==null) { p.sendMessage("§cArena not ready."); return; }
        PlayerSnapshot snapshot=new PlayerSnapshot(p);
        if(!p.teleport(w.getSpawnLocation())) { p.sendMessage("§cTeleport failed."); return; }
        participants.put(p.getUniqueId(),snapshot); equip(p);
        for(UUID id:participants.keySet()) { Player member=Bukkit.getPlayer(id); if(member!=null) member.sendMessage("§a"+p.getName()+" joined the shared editor for "+map.getId()); }
    }
    private void leaveEditor(Player p) {
        builders.remove(p.getUniqueId());
        PlayerSnapshot snapshot=participants.remove(p.getUniqueId());
        if(snapshot==null) return;
        p.closeInventory(); p.setItemOnCursor(null);
        p.setGameMode(snapshot.mode);
        p.getInventory().setContents(snapshot.contents); p.getInventory().setArmorContents(snapshot.armor); p.setAllowFlight(snapshot.flight); p.setFlying(snapshot.flying);
        if(p.isOnline()) p.teleport(snapshot.previous); p.updateInventory();
        if(owner!=null && owner.getUniqueId().equals(p.getUniqueId())) {
            owner=null;
            for(UUID id:participants.keySet()) { Player member=Bukkit.getPlayer(id); if(member!=null) {owner=member;break;} }
        }
        if(participants.isEmpty()) {
            owner=null; showingSpawns=false; clearMarkers(); map=null;
            if(!plugin.getArenaWorldManager().release()) plugin.getLogger().warning("Editor runtime still loaded");
            if(plugin.isEnabled() && plugin.getGameHandler().getGameState()==GameState.LOBBY) plugin.getMapHandler().reloadSaved();
        }
    }
    private boolean save(Player p, boolean ready) {
        try {
            File f=file(map); f.getParentFile().mkdirs(); tiers.save(f); ChestBlocks.save(plugin,map,chestBlocks); BuildBlocks.save(plugin,map,buildBlocks);
            File mf=new File(plugin.getDataFolder(),"maps.yml"); YamlConfiguration cfg=YamlConfiguration.loadConfiguration(mf); List<Map<String,Object>> list=new ArrayList<>();
            for(Location l:spawns) { Map<String,Object> v=new LinkedHashMap<>(); v.put("x",l.getX()); v.put("y",l.getY()); v.put("z",l.getZ()); v.put("yaw",l.getYaw()); v.put("pitch",l.getPitch()); list.add(v); }
            cfg.set("maps."+map.getId()+".spawns",list); cfg.set("maps."+map.getId()+".configured",ready); cfg.save(mf); map.getSpawnPoints().clear(); map.getSpawnPoints().addAll(spawns); p.sendMessage("§aArena saved."); return true;
        } catch(IOException ex) { p.sendMessage("§cSave failed; check console."); plugin.getLogger().warning(ex.toString()); return false; }
    }
    public void close() {
        if(owner==null && participants.isEmpty()) return;
        showingSpawns=false; clearMarkers();
        for(UUID id:new ArrayList<>(participants.keySet())) { Player member=Bukkit.getPlayer(id); if(member!=null) leaveEditor(member); else participants.remove(id); }
        owner=null; map=null;
        if(!plugin.getArenaWorldManager().release()) plugin.getLogger().warning("Editor runtime still loaded");
        if(plugin.isEnabled() && plugin.getGameHandler().getGameState()==GameState.LOBBY) plugin.getMapHandler().reloadSaved();
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void click(PlayerInteractEvent e) {
        Player p=e.getPlayer(); if(!editing(p)) return;
        if(e.getAction()==org.bukkit.event.block.Action.PHYSICAL) return;
        Block redstone=e.getClickedBlock();
        ItemStack held=p.getItemInHand();
        if(e.getAction()==org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK && redstone!=null &&
            (redstone.getType()==Material.STONE_BUTTON || redstone.getType()==Material.WOOD_BUTTON || redstone.getType()==Material.LEVER) &&
            (held==null || held.getType()==Material.AIR)) return;
        // Creative building and redstone tests are allowed in disposable editor worlds.
        // Only editor tool interactions are intercepted below.
        if(!p.getWorld().equals(plugin.getArenaWorldManager().getActive())) return;
        if(held==null || !held.hasItemMeta()) return;
        String editorTool=held.getItemMeta().getDisplayName();
        if(held.getType()==Material.INK_SACK && ("§aBuild Mode: ON".equals(editorTool)||"§cBuild Mode: OFF".equals(editorTool))) {
            e.setCancelled(true);
            if(e.getAction()==org.bukkit.event.block.Action.RIGHT_CLICK_AIR || e.getAction()==org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) toggleBuild(p);
            return;
        }
        if(!("§aTier I".equals(editorTool) || "§dTier II".equals(editorTool) ||
             "§fInspector".equals(editorTool) || "§fSpawn Tool".equals(editorTool) ||
             "§dPhase-Thru".equals(editorTool))) return;
        e.setCancelled(true);
        Block clicked = e.getClickedBlock();
        if (e.getAction() == org.bukkit.event.block.Action.LEFT_CLICK_BLOCK && clicked != null) {
            if (clicked.getType() == Material.LEAVES || clicked.getType() == Material.LEAVES_2)
                clicked.setTypeIdAndData(0, (byte)0, false);
            return;
        }
        if(e.getAction()!=org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK && e.getAction()!=org.bukkit.event.block.Action.RIGHT_CLICK_AIR) return;
        ItemStack i=p.getItemInHand(); if(i==null || !i.hasItemMeta()) return; String name=i.getItemMeta().getDisplayName();
        if (i.getType() == Material.ENDER_PEARL && "§dPhase-Thru".equals(name)) {
            phaseThrough(p);
            return;
        }
        if("§fSpawn Tool".equals(name)) { Location l=p.getLocation(); if(p.isSneaking()) { Location nearest=null; double d=9; for(Location s:spawns) if(s.distanceSquared(l)<=d) { nearest=s; d=s.distanceSquared(l); } if(nearest!=null) spawns.remove(nearest); } else { for(Location s:spawns) if(s.distanceSquared(l)<0.25) return; spawns.add(l); } refreshMarkers(); p.sendMessage("§fSpawns: "+spawns.size()); return; }
        Block b=e.getClickedBlock(); if(!chest(b)) return; String k=chestKey(b);
        int oldTier=tiers.getInt(k,1);
        String action;
        if("§aTier I".equals(name)) { tiers.set(k,1); ChestBlocks.record(chestBlocks,b); action="Assigned"; }
        else if("§dTier II".equals(name)) { tiers.set(k,2); ChestBlocks.record(chestBlocks,b); action="Assigned"; }
        else if("§fInspector".equals(name) && p.isSneaking()) { tiers.set(k,null); action="Reset"; }
        else if("§fInspector".equals(name)) action="Inspected";
        else return;
        int tier=tiers.getInt(k,1);
        p.sendMessage("§8[§fEditor§8] §7"+action+" §f"+(b.getType()==Material.ENDER_CHEST?"Ender Chest ":"Chest ")+map.getId()+" §7("+b.getX()+", "+b.getY()+", "+b.getZ()+") §8» "+(tier==2?"§dTier II":"§aTier I")+(tiers.contains(k)?"":" §7(default)")+(oldTier!=tier?" §7(previous: Tier "+oldTier+")":""));
        if(!action.equals("Inspected")) plugin.getLogger().info("[Editor] "+p.getName()+" "+action+" chest "+map.getId()+"/"+k+" Tier "+tier+(tiers.contains(k)?"":" (default)"));
    }
    private boolean phaseClear(Location feet) {
        World world = feet.getWorld();
        if (feet.getY() < 0 || feet.getY() + 1.8 >= world.getMaxHeight()) return false;
        for (double x : new double[]{-0.31, 0.31}) {
            for (double z : new double[]{-0.31, 0.31}) {
                for (double y : new double[]{0.01, 0.91, 1.79}) {
                    Block block = feet.clone().add(x, y, z).getBlock();
                    if (block.getType() != Material.AIR) return false;
                }
            }
        }
        return true;
    }
    private void phaseThrough(Player p) {
        Location origin = p.getLocation();
        org.bukkit.util.Vector direction = origin.getDirection();
        boolean obstacle = false;
        // Sweep the player's standing volume along the look direction.
        for (int step = 1; step <= 96; step++) {
            Location candidate = origin.clone().add(direction.clone().multiply(step * 0.25));
            if (!phaseClear(candidate)) {
                obstacle = true;
                if (candidate.getY() < 0 || candidate.getY() + 1.8 >= origin.getWorld().getMaxHeight()) break;
            } else if (obstacle) {
                if (p.teleport(candidate)) p.sendMessage("§dPhase-Thru §8» §aPassed through.");
                return;
            } else if (step >= 24) break;
        }
        p.sendMessage("§dPhase-Thru §8» §7No clear exit found.");
    }
    @EventHandler public void convertEnderChests(org.bukkit.event.world.ChunkLoadEvent event) {
        if(!event.getWorld().equals(plugin.getArenaWorldManager().getActive())) return;
        convertChunk(event.getChunk());
    }
    public static void convertChunk(org.bukkit.Chunk chunk) {
        for(org.bukkit.block.BlockState state:chunk.getTileEntities()) {
            if(state.getType()!=Material.ENDER_CHEST) continue;
            Block block=state.getBlock();
            byte facing=block.getData();
            block.setTypeIdAndData(Material.CHEST.getId(),facing,false);
        }
    }
    @EventHandler public void quit(PlayerQuitEvent e) { if(editing(e.getPlayer())) leaveEditor(e.getPlayer()); }
    @EventHandler public void join(PlayerLoginEvent e) {  }

}

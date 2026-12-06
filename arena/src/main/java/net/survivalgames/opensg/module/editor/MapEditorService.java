package net.survivalgames.opensg.module.editor;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.BlockUtils;
import net.survivalgames.opensg.common.ItemBuilder;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.constants.PermissionNodes;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.map.BuildBlockUtils;
import net.survivalgames.opensg.module.map.ChestBlockUtils;
import net.survivalgames.opensg.module.map.SGMap;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class MapEditorService {

    private final OpenSG plugin;

    private Player owner;
    private final Map<UUID, MapEditorSnapshot> participants = new LinkedHashMap<>();
    private boolean preparing;
    private final Set<UUID> builders = new HashSet<>();
    private YamlConfiguration buildBlocks;

    private boolean building(Player p) {
        return editing(p) && this.builders.contains(p.getUniqueId()) && p.hasPermission(PermissionNodes.EDITOR) && p.hasPermission(PermissionNodes.EDITOR_BUILD) && p.getWorld().equals(this.plugin.getArenaWorldService().getActive());
    }

    private void toggleBuild(Player p) {
        if (!p.hasPermission(PermissionNodes.EDITOR_BUILD) || !p.hasPermission(PermissionNodes.EDITOR)) {
            p.sendMessage(TextUtils.translate("&cNo permission."));
            return;
        }

        if (!this.builders.remove(p.getUniqueId())) {
            this.builders.add(p.getUniqueId());
        }
        buildTool(p);
        p.sendMessage(TextUtils.translate("&fBuild Mode: " + (building(p) ? "&aON" : "&cOFF")));
    }

    private void buildTool(Player p) {
        if (!p.hasPermission(PermissionNodes.EDITOR_BUILD)) {
            return;
        }

        ItemStack item = tool(Material.INK_SACK, building(p) ? "&aBuild Mode: ON" : "&cBuild Mode: OFF");
        item.setDurability((short)(building(p) ? 10 : 8));
        p.getInventory().setItem(8, item);
    }

    private void recordBuild(Block b, Material type, byte data) {
        String k = BlockUtils.key(b);

        this.buildBlocks.set(k + ".type", type.name());
        this.buildBlocks.set(k + ".data", data & 255);
        this.chestBlocks.set(k, null);
        if (type != Material.CHEST && type != Material.TRAPPED_CHEST && type != Material.ENDER_CHEST) {
            this.tiers.set(k, null);
        }
    }

    public void handleBuildPlace(BlockPlaceEvent e) {
        if (!building(e.getPlayer())) {
            return;
        }

        if (e instanceof BlockMultiPlaceEvent) {
            for (BlockState old : ((BlockMultiPlaceEvent)e).getReplacedBlockStates()) {
                Block b = old.getBlock();
                recordBuild(b, b.getType(), b.getData());
            }
        } else {
            Block b = e.getBlockPlaced();
            recordBuild(b, b.getType(), b.getData());
        }
    }

    public void handleBuildBreak(BlockBreakEvent e) {
        if (!building(e.getPlayer())) {
            return;
        }

        Block b = e.getBlock();
        recordBuild(b, Material.AIR, (byte)0);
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
        for (ArmorStand marker : this.spawnMarkers) {
            marker.remove();
        }

        this.spawnMarkers.clear();
    }

    private void refreshMarkers() {
        clearMarkers();
        if (!this.showingSpawns) {
            return;
        }

        int index = 0;
        for (Location location : this.spawns) {
            ArmorStand marker = location.getWorld().spawn(location, ArmorStand.class);

            this.spawnMarkers.add(marker);
            marker.setGravity(false);
            marker.setBasePlate(false);
            marker.setArms(true);
            marker.setCustomName(TextUtils.translate("&fSpawn #" + (++index)));
            marker.setCustomNameVisible(true);
        }
    }

    public void handleProtectMarker(EntityDamageEvent e) {
        if (this.spawnMarkers.contains(e.getEntity())) {
            e.setCancelled(true);
        }
    }

    public void handleProtectMarker(PlayerArmorStandManipulateEvent e) {
        if (this.spawnMarkers.contains(e.getRightClicked())) {
            e.setCancelled(true);
        }
    }

    public void handleInteractMarker(PlayerInteractEntityEvent e) {
        if (this.spawnMarkers.contains(e.getRightClicked())) {
            e.setCancelled(true);
        }
    }

    public MapEditorService(OpenSG plugin) {
        this.plugin = plugin;
    }

    public boolean active() {
        return this.owner != null || this.preparing;
    }

    public boolean editing(Player p) {
        return this.participants.containsKey(p.getUniqueId());
    }

    private ItemStack tool(Material m, String name) {
        return new ItemBuilder(m).name(name).build();
    }

    public boolean handleCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player) || !sender.hasPermission(PermissionNodes.EDITOR)) {
            return true;
        }

        Player p = (Player)sender;
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            for (String line : Arrays.asList(
                    "&d&lArena editor",
                    "&f/sgedit <map> &7- Open arena",
                    "&f/sgedit info &7- Draft details",
                    "&f/sgedit showspawns &7- Toggle markers",
                    "&f/sgedit tpspawn <number> &7- Teleport to spawn",
                    "&f/sgedit clearspawns &7- Clear all spawns",
                    "&f/sgedit undospawn &7- Remove last spawn",
                    "&f/sgedit save | exit | ready | cancel",
                    "&f/sgedit build &7- Toggle permanent building",
                    "&aTier I &7/ &dTier II &7- Right click chest with rod",
                    "&fInspector &7- Right click chest; sneak to reset",
                    "&fCompass &7- Add spawn; sneak to remove nearest",
                    "&dPhase-Thru &7- Right click to pass through obstacles",
                    "&fLeaves &7- Left click to temporarily remove"
            )) {
                p.sendMessage(TextUtils.translate(line));
            }

            return true;
        }

        if (editing(p) && args.length == 2 && args[0].equalsIgnoreCase("tpspawn")) {
            try {
                int n = Integer.parseInt(args[1]);

                if (n < 1 || n > this.spawns.size()) {
                    throw new IllegalArgumentException();
                }

                p.teleport(this.spawns.get(n - 1));
                p.sendMessage(TextUtils.translate("&fSpawn #" + n));
            } catch (IllegalArgumentException exception) {
                p.sendMessage(TextUtils.translate("&cInvalid spawn number."));
            }
            return true;
        }

        if (args.length != 1) {
            p.sendMessage(TextUtils.translate("&f/sgedit <map> | info | save | ready | exit | cancel | showspawns | clearspawns | undospawn | tpspawn <number>"));
            return true;
        }

        String a = args[0];
        if (editing(p)) {
            if (a.equalsIgnoreCase("build")) {
                toggleBuild(p);
            } else if (a.equalsIgnoreCase("info")) {
                p.sendMessage(TextUtils.translate("&fAssigned chests: " + this.tiers.getKeys(false).size() + " | Spawns: " + this.spawns.size()));
            } else if (a.equalsIgnoreCase("showspawns")) {
                this.showingSpawns = !this.showingSpawns;
                refreshMarkers();
                p.sendMessage(TextUtils.translate("&fSpawn markers: " + (this.showingSpawns ? "ON" : "OFF")));
                if (this.showingSpawns) {
                    int n = 0;
                    for (Location l : this.spawns) {
                        p.sendMessage(TextUtils.translate("&fSpawn #" + (++n) + " &7(" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ() + ")"));
                    }
                }
            } else if (a.equalsIgnoreCase("clearspawns")) {
                this.spawns.clear();
                refreshMarkers();
                p.sendMessage(TextUtils.translate("&aAll spawns removed from draft."));
            } else if (a.equalsIgnoreCase("undospawn")) {
                if (this.spawns.isEmpty()) {
                    p.sendMessage(TextUtils.translate("&cNo spawns to remove."));
                } else {
                    this.spawns.remove(this.spawns.size() - 1);
                    refreshMarkers();
                    p.sendMessage(TextUtils.translate("&fSpawns: " + this.spawns.size()));
                }
            } else if (a.equalsIgnoreCase("save")) {
                save(p, false);
            } else if (a.equalsIgnoreCase("ready")) {
                if (this.spawns.size() < this.plugin.getAdminService().getMaximumPlayers()) {
                    p.sendMessage(TextUtils.translate("&cNot enough spawns."));
                } else if (save(p, true)) {
                    close();
                }
            } else if (a.equalsIgnoreCase("exit")) {
                if (save(p, false)) {
                    leaveEditor(p);
                }
            } else if (a.equalsIgnoreCase("cancel")) {
                leaveEditor(p);
            } else {
                p.sendMessage(TextUtils.translate("&cFinish the current session first."));
            }
            return true;
        }

        if (active()) {
            if (this.owner != null && this.map != null && this.map.getId().equalsIgnoreCase(a)) {
                joinEditor(p);
                return true;
            }

            p.sendMessage(TextUtils.translate("&cAnother map is being edited. Join that map or wait until the session ends."));
            return true;
        }

        if (this.plugin.getArenaWorldService().getActive() != null || this.plugin.getGameService().getGameState() != GameState.LOBBY) {
            p.sendMessage(TextUtils.translate("&cEditor requires the game lobby."));
            return true;
        }

        SGMap target = null;
        for (SGMap m : this.plugin.getMapService().getAllMaps()) {
            if (m.getId().equalsIgnoreCase(a)) {
                target = m;
            }
        }

        if (target == null || !target.getId().matches("[A-Za-z0-9_-]+")) {
            p.sendMessage(TextUtils.translate("&cUnknown or invalid map ID."));
            return true;
        }

        SGMap selected = target;
        if (!this.plugin.getMapService().validFolder(selected.getWorldName())) {
            p.sendMessage(TextUtils.translate("&cInvalid arena folder."));
            return true;
        }

        Path source = this.plugin.getMapService().source(selected);
        this.preparing = true;
        p.sendMessage(TextUtils.translate("&fPreparing editor arena..."));
        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            Path copy = null;

            try {
                copy = this.plugin.getArenaWorldService().copy(source);
            } catch (Exception exception) {
                this.plugin.getLogger().warning("Editor copy failed: " + exception);
            }
            Path ready = copy;
            if (!this.plugin.isEnabled()) {
                return;
            }

            Bukkit.getScheduler().runTask(this.plugin, () -> {
                this.preparing = false;
                if (ready == null || !p.isOnline() || !p.hasPermission(PermissionNodes.EDITOR) || this.plugin.getGameService().getGameState() != GameState.LOBBY || this.plugin.getArenaWorldService().getActive() != null) {
                    if (ready != null) {
                        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> this.plugin.getArenaWorldService().discard(ready));
                    }
                    if (p.isOnline()) {
                        p.sendMessage(TextUtils.translate("&cEditor preparation cancelled or failed."));
                    }
                    return;
                }

                try {
                    World w = this.plugin.getArenaWorldService().activate(ready);

                    ChestBlockUtils.apply(this.plugin, selected, w);
                    BuildBlockUtils.apply(this.plugin, selected, w);
                    open(p, selected, w);
                } catch (RuntimeException exception) {
                    this.plugin.getLogger().warning("Editor activation failed: " + exception);
                    if (this.owner != null) {
                        close();
                    } else if (this.plugin.getArenaWorldService().getActive() != null) {
                        this.plugin.getArenaWorldService().release();
                    } else {
                        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> this.plugin.getArenaWorldService().discard(ready));
                    }
                    p.sendMessage(TextUtils.translate("&cEditor activation failed."));
                }
            });
        });

        return true;
    }

    private void open(Player p, SGMap target, World w) {
        this.showingSpawns = true;
        clearMarkers();
        this.map = target;
        this.tiers = YamlConfiguration.loadConfiguration(ChestBlockUtils.tierFile(this.plugin, this.map));
        this.chestBlocks = ChestBlockUtils.load(this.plugin, this.map);
        this.buildBlocks = BuildBlockUtils.load(this.plugin, this.map);
        this.builders.clear();
        this.spawns.clear();
        for (Location l : this.map.getSpawnPoints()) {
            this.spawns.add(new Location(w, l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()));
        }

        this.owner = p;
        this.participants.put(p.getUniqueId(), new MapEditorSnapshot(p));
        if (!p.teleport(w.getSpawnLocation())) {
            close();
            return;
        }

        refreshMarkers();
        for (Chunk chunk : w.getLoadedChunks()) {
            BlockUtils.convertChunk(chunk);
        }

        equip(p);
        p.sendMessage(TextUtils.translate("&aEditor: left click leaves or use Phase-Thru to pass through obstacles. Right click chest; inspector + sneak removes. Compass: right click adds your location; sneak removes nearest spawn within 3 blocks. /sgedit exit saves as draft; /sgedit ready confirms and exits."));
    }

    private void equip(Player p) {
        p.setGameMode(GameMode.CREATIVE);
        p.getInventory().clear();
        p.getInventory().setArmorContents(new ItemStack[4]);
        p.getInventory().setItem(0, tool(Material.BLAZE_ROD, "&aTier I"));
        p.getInventory().setItem(1, tool(Material.BLAZE_ROD, "&dTier II"));
        p.getInventory().setItem(2, tool(Material.STICK, "&fInspector"));
        p.getInventory().setItem(3, tool(Material.COMPASS, "&fSpawn Tool"));
        p.getInventory().setItem(4, tool(Material.ENDER_PEARL, "&dPhase-Thru"));
        buildTool(p);
    }

    private void joinEditor(Player p) {
        if (editing(p)) {
            return;
        }

        if (!p.hasPermission(PermissionNodes.EDITOR)) {
            return;
        }

        World w = this.plugin.getArenaWorldService().getActive();
        if (w == null) {
            p.sendMessage(TextUtils.translate("&cArena not ready."));
            return;
        }

        MapEditorSnapshot snapshot = new MapEditorSnapshot(p);
        if (!p.teleport(w.getSpawnLocation())) {
            p.sendMessage(TextUtils.translate("&cTeleport failed."));
            return;
        }

        this.participants.put(p.getUniqueId(), snapshot);
        equip(p);
        for (UUID id : this.participants.keySet()) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) {
                member.sendMessage(TextUtils.translate("&a" + p.getName() + " joined the shared editor for " + this.map.getId()));
            }
        }
    }

    private void leaveEditor(Player p) {
        this.builders.remove(p.getUniqueId());
        MapEditorSnapshot snapshot = this.participants.remove(p.getUniqueId());
        if (snapshot == null) {
            return;
        }

        p.closeInventory();
        p.setItemOnCursor(null);
        p.setGameMode(snapshot.mode);
        p.getInventory().setContents(snapshot.contents);
        p.getInventory().setArmorContents(snapshot.armor);
        p.setAllowFlight(snapshot.flight);
        p.setFlying(snapshot.flying);
        if (p.isOnline()) {
            p.teleport(snapshot.previous);
        }
        p.updateInventory();
        if (this.owner != null && this.owner.getUniqueId().equals(p.getUniqueId())) {
            this.owner = null;
            for (UUID id : this.participants.keySet()) {
                Player member = Bukkit.getPlayer(id);
                if (member != null) {
                    this.owner = member;
                    break;
                }
            }
        }
        if (this.participants.isEmpty()) {
            this.owner = null;
            this.showingSpawns = false;
            clearMarkers();
            this.map = null;
            if (!this.plugin.getArenaWorldService().release()) {
                this.plugin.getLogger().warning("Editor runtime still loaded");
            }
            if (this.plugin.isEnabled() && this.plugin.getGameService().getGameState() == GameState.LOBBY) {
                this.plugin.getMapService().reloadSaved();
            }
        }
    }

    private boolean save(Player p, boolean ready) {
        try {
            File f = ChestBlockUtils.tierFile(this.plugin, this.map);

            f.getParentFile().mkdirs();
            this.tiers.save(f);
            ChestBlockUtils.save(this.plugin, this.map, this.chestBlocks);
            BuildBlockUtils.save(this.plugin, this.map, this.buildBlocks);
            File mf = new File(this.plugin.getDataFolder(), "maps.yml");
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(mf);
            List<Map<String, Object>> list = new ArrayList<>();
            for (Location l : this.spawns) {
                Map<String, Object> v = new LinkedHashMap<>();

                v.put("x", l.getX());
                v.put("y", l.getY());
                v.put("z", l.getZ());
                v.put("yaw", l.getYaw());
                v.put("pitch", l.getPitch());
                list.add(v);
            }

            cfg.set("maps." + this.map.getId() + ".spawns", list);
            cfg.set("maps." + this.map.getId() + ".configured", ready);
            cfg.save(mf);
            this.map.getSpawnPoints().clear();
            this.map.getSpawnPoints().addAll(this.spawns);
            p.sendMessage(TextUtils.translate("&aArena saved."));
            return true;
        } catch (IOException exception) {
            p.sendMessage(TextUtils.translate("&cSave failed; check console."));
            this.plugin.getLogger().warning(exception.toString());
            return false;
        }
    }

    public void close() {
        if (this.owner == null && this.participants.isEmpty()) {
            return;
        }

        this.showingSpawns = false;
        clearMarkers();
        for (UUID id : new ArrayList<>(this.participants.keySet())) {
            Player member = Bukkit.getPlayer(id);
            if (member != null) {
                leaveEditor(member);
            } else {
                this.participants.remove(id);
            }
        }

        this.owner = null;
        this.map = null;
        if (!this.plugin.getArenaWorldService().release()) {
            this.plugin.getLogger().warning("Editor runtime still loaded");
        }
        if (this.plugin.isEnabled() && this.plugin.getGameService().getGameState() == GameState.LOBBY) {
            this.plugin.getMapService().reloadSaved();
        }
    }

    public void handleClick(PlayerInteractEvent e) {
        Player p = e.getPlayer();

        if (!editing(p)) {
            return;
        }

        if (e.getAction() == Action.PHYSICAL) {
            return;
        }

        Block redstone = e.getClickedBlock();
        ItemStack held = p.getItemInHand();
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && redstone != null && (redstone.getType() == Material.STONE_BUTTON || redstone.getType() == Material.WOOD_BUTTON || redstone.getType() == Material.LEVER) && (held == null || held.getType() == Material.AIR)) {
            return;
        }

        if (!p.getWorld().equals(this.plugin.getArenaWorldService().getActive())) {
            return;
        }

        if (held == null || !held.hasItemMeta()) {
            return;
        }

        String editorTool = held.getItemMeta().getDisplayName();
        if (held.getType() == Material.INK_SACK && (TextUtils.translate("&aBuild Mode: ON").equals(editorTool) || TextUtils.translate("&cBuild Mode: OFF").equals(editorTool))) {
            e.setCancelled(true);
            if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
                toggleBuild(p);
            }
            return;
        }

        if (!(TextUtils.translate("&aTier I").equals(editorTool) || TextUtils.translate("&dTier II").equals(editorTool) || TextUtils.translate("&fInspector").equals(editorTool) || TextUtils.translate("&fSpawn Tool").equals(editorTool) || TextUtils.translate("&dPhase-Thru").equals(editorTool))) {
            return;
        }

        e.setCancelled(true);
        Block clicked = e.getClickedBlock();
        if (e.getAction() == Action.LEFT_CLICK_BLOCK && clicked != null) {
            if (clicked.getType() == Material.LEAVES || clicked.getType() == Material.LEAVES_2) {
                clicked.setTypeIdAndData(0, (byte)0, false);
            }
            return;
        }

        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.RIGHT_CLICK_AIR) {
            return;
        }

        ItemStack i = p.getItemInHand();
        if (i == null || !i.hasItemMeta()) {
            return;
        }

        String name = i.getItemMeta().getDisplayName();
        if (i.getType() == Material.ENDER_PEARL && TextUtils.translate("&dPhase-Thru").equals(name)) {
            phaseThrough(p);
            return;
        }

        if (TextUtils.translate("&fSpawn Tool").equals(name)) {
            Location l = p.getLocation();

            if (p.isSneaking()) {
                Location nearest = null;
                double d = 9;

                for (Location s : this.spawns) {
                    if (s.distanceSquared(l) <= d) {
                        nearest = s;
                        d = s.distanceSquared(l);
                    }
                }

                if (nearest != null) {
                    this.spawns.remove(nearest);
                }
            } else {
                for (Location s : this.spawns) {
                    if (s.distanceSquared(l) < 0.25) {
                        return;
                    }
                }

                this.spawns.add(l);
            }
            refreshMarkers();
            p.sendMessage(TextUtils.translate("&fSpawns: " + this.spawns.size()));
            return;
        }

        Block b = e.getClickedBlock();
        if (!BlockUtils.chest(b)) {
            return;
        }

        String k = BlockUtils.chestKey(b);
        int oldTier = this.tiers.getInt(k, 1);
        String action;
        if (TextUtils.translate("&aTier I").equals(name)) {
            this.tiers.set(k, 1);
            ChestBlockUtils.record(this.chestBlocks, b);
            action = "Assigned";
        } else if (TextUtils.translate("&dTier II").equals(name)) {
            this.tiers.set(k, 2);
            ChestBlockUtils.record(this.chestBlocks, b);
            action = "Assigned";
        } else if (TextUtils.translate("&fInspector").equals(name) && p.isSneaking()) {
            this.tiers.set(k, null);
            action = "Reset";
        } else if (TextUtils.translate("&fInspector").equals(name)) {
            action = "Inspected";
        } else {
            return;
        }
        int tier = this.tiers.getInt(k, 1);
        p.sendMessage(TextUtils.translate("&8[&fEditor&8] &7" + action + " &f" + (b.getType() == Material.ENDER_CHEST ? "Ender Chest " : "Chest ") + this.map.getId() + " &7(" + b.getX() + ", " + b.getY() + ", " + b.getZ() + ") &8» " + (tier == 2 ? "&dTier II" : "&aTier I") + (this.tiers.contains(k) ? "" : " &7(default)") + (oldTier != tier ? " &7(previous: Tier " + oldTier + ")" : "")));
        if (!action.equals("Inspected")) {
            this.plugin.getLogger().info("[Editor] " + p.getName() + " " + action + " chest " + this.map.getId() + "/" + k + " Tier " + tier + (this.tiers.contains(k) ? "" : " (default)"));
        }
    }

    private boolean phaseClear(Location feet) {
        World world = feet.getWorld();

        if (feet.getY() < 0 || feet.getY() + 1.8 >= world.getMaxHeight()) {
            return false;
        }

        for (double x : new double[] {-0.31, 0.31}) {
            for (double z : new double[] {-0.31, 0.31}) {
                for (double y : new double[] {0.01, 0.91, 1.79}) {
                    Block block = feet.clone().add(x, y, z).getBlock();
                    if (block.getType() != Material.AIR) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    private void phaseThrough(Player p) {
        Location origin = p.getLocation();
        Vector direction = origin.getDirection();
        boolean obstacle = false;

        for (int step = 1; step <= 96; step++) {
            Location candidate = origin.clone().add(direction.clone().multiply(step * 0.25));
            if (!phaseClear(candidate)) {
                obstacle = true;
                if (candidate.getY() < 0 || candidate.getY() + 1.8 >= origin.getWorld().getMaxHeight()) {
                    break;
                }
            } else if (obstacle) {
                if (p.teleport(candidate)) {
                    p.sendMessage(TextUtils.translate("&dPhase-Thru &8» &aPassed through."));
                }
                return;
            } else if (step >= 24) {
                break;
            }
        }

        p.sendMessage(TextUtils.translate("&dPhase-Thru &8» &7No clear exit found."));
    }

    public void handleConvertEnderChests(ChunkLoadEvent event) {
        if (!event.getWorld().equals(this.plugin.getArenaWorldService().getActive())) {
            return;
        }

        BlockUtils.convertChunk(event.getChunk());
    }

    public void handleQuit(PlayerQuitEvent e) {
        if (editing(e.getPlayer())) {
            leaveEditor(e.getPlayer());
        }
    }

    public void handleJoin(PlayerLoginEvent e) {
    }
}

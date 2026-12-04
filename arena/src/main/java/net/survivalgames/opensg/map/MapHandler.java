package net.survivalgames.opensg.map;

import net.survivalgames.opensg.SGPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.*;

public class MapHandler {

    private final SGPlugin plugin;
    private final List<SGMap> allMaps = new ArrayList<>();

    // up to 8 maps in rotation for this game cycle
    private List<SGMap> poolMaps = new ArrayList<>();

    // uuid -> mapId
    private final Map<UUID, String> playerVotes = new HashMap<>();

    private SGMap selectedMap = null;
    private final Set<String> confirmed = new HashSet<>();

    public MapHandler(SGPlugin plugin) {
        this.plugin = plugin;
        scan();
    }

    // ── load ───────────────────────────────────────────────────────────────

    private void loadMaps() {
        allMaps.clear(); confirmed.clear();
        File file = new File(plugin.getDataFolder(), "maps.yml");
        if (!file.exists()) {
            plugin.saveResource("maps.yml", false);
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection maps = cfg.getConfigurationSection("maps");
        if (maps == null) {
            plugin.getLogger().warning("maps.yml has no 'maps' section.");
            return;
        }

        for (String id : maps.getKeys(false)) {
            ConfigurationSection s = maps.getConfigurationSection(id);
            if (s == null) continue;
            if (s.getBoolean("configured", false)) confirmed.add(id);

            String displayName = s.getString("display-name", id);
            String author      = s.getString("author", "Unknown");
            String worldName   = s.getString("world", id);

            List<Location> spawns = new ArrayList<>();
            World world = Bukkit.getWorld(worldName);
            List<?> spawnList = s.getList("spawns", Collections.emptyList());
            for (Object obj : spawnList) {
                if (!(obj instanceof Map)) continue;
                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>) obj;
                try {
                    double x = ((Number) m.get("x")).doubleValue();
                    double y = ((Number) m.get("y")).doubleValue();
                    double z = ((Number) m.get("z")).doubleValue();
                    float yaw   = m.containsKey("yaw")   ? ((Number) m.get("yaw")).floatValue()   : 0f;
                    float pitch = m.containsKey("pitch") ? ((Number) m.get("pitch")).floatValue() : 0f;
                    spawns.add(new Location(world, x, y, z, yaw, pitch));
                } catch (Exception e) {
                    plugin.getLogger().warning("Bad spawn entry in map " + id);
                }
            }

            allMaps.add(new SGMap(id, displayName, author, worldName, spawns));
        }
        plugin.getLogger().info("Loaded " + allMaps.size() + " maps.");
    }

    public int scan() {
        File root = new File(Bukkit.getWorldContainer(), "maps");
        if (!root.isDirectory() && !root.mkdirs()) throw new IllegalStateException("Cannot create maps folder");
        File file = new File(plugin.getDataFolder(), "maps.yml");
        YamlConfiguration cfg = new YamlConfiguration();
        try { if (file.exists()) cfg.load(file); } catch (Exception e) { throw new IllegalStateException("Cannot read maps.yml", e); }
        if (!cfg.isConfigurationSection("maps")) cfg.createSection("maps");
        ConfigurationSection section = cfg.getConfigurationSection("maps");
        Set<String> used = new HashSet<>(); Set<String> worlds = new HashSet<>();
        for (String id : section.getKeys(false)) { used.add(id.toLowerCase(Locale.ROOT)); worlds.add(section.getString(id+".world", id)); }
        File[] dirs = root.listFiles();
        if (dirs == null) throw new IllegalStateException("Cannot list maps folder");
        Arrays.sort(dirs, Comparator.comparing(File::getName));
        int count = 0;
        for (File dir : dirs) {
            String world = "maps/"+dir.getName();
            if (!validFolder(world) || worlds.contains(world)) continue;
            String base = java.text.Normalizer.normalize(dir.getName(), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
            if (base.isEmpty()) base = "arena";
            if (Arrays.asList("info","save","ready","exit","cancel").contains(base)) base = "map_"+base;
            String id = base; int suffix = 2;
            while (used.contains(id)) id = base+"_"+suffix++;
            used.add(id); worlds.add(world);
            section.set(id+".display-name", dir.getName()); section.set(id+".author", "Unknown"); section.set(id+".world", world); section.set(id+".spawns", Collections.emptyList());
            count++;
        }
        try { if (count > 0 || !file.exists() || !YamlConfiguration.loadConfiguration(file).isConfigurationSection("maps")) { plugin.getDataFolder().mkdirs(); cfg.save(file); } } catch (java.io.IOException e) { throw new IllegalStateException("Cannot save maps.yml", e); }
        loadMaps(); buildPool(); return count;
    }
    public boolean validFolder(String name) {
        try {
            File base = Bukkit.getWorldContainer().getCanonicalFile();
            File folder = new File(base,name).getCanonicalFile();
            if (!folder.toPath().startsWith(base.toPath()) || folder.equals(base) || folder.toPath().startsWith(base.toPath().resolve("sg-runtime"))) return false;
            if (!Bukkit.getWorlds().isEmpty() && folder.equals(Bukkit.getWorlds().get(0).getWorldFolder().getCanonicalFile())) return false;
            return new File(folder,"level.dat").isFile() && new File(folder,"region").isDirectory();
        } catch (java.io.IOException e) { return false; }
    }
    public boolean configured(SGMap map) { return confirmed.contains(map.getId()) && map.getSpawnPoints().size() >= plugin.getAdminPanel().getMaximumPlayers() && validFolder(map.getWorldName()); }
    public String status(SGMap map) { return !validFolder(map.getWorldName()) ? "MISSING" : !configured(map) ? "UNCONFIGURED" : !plugin.getAdminPanel().isMapEnabled(map.getId()) ? "DISABLED" : "READY"; }
    public java.nio.file.Path source(SGMap map) { return new File(Bukkit.getWorldContainer(),map.getWorldName()).toPath().toAbsolutePath().normalize(); }
    public int remove(String id, boolean missingOnly) throws java.io.IOException {
        File file=new File(plugin.getDataFolder(),"maps.yml"); YamlConfiguration cfg=new YamlConfiguration();
        try {cfg.load(file);} catch(org.bukkit.configuration.InvalidConfigurationException e){throw new java.io.IOException(e);}
        int n=0;
        for(SGMap m:allMaps) if((id==null || m.getId().equalsIgnoreCase(id)) && (!missingOnly || !validFolder(m.getWorldName()))) {cfg.set("maps."+m.getId(),null);n++;}
        cfg.save(file); loadMaps(); refreshPool(); return n;
    }
    public void reloadSaved() {loadMaps(); refreshPool();}
    public void refreshPool() {
        buildPool();
        for (org.bukkit.entity.Player p : Bukkit.getOnlinePlayers()) { plugin.getVoteManager().clearVoteItems(p); plugin.getVoteManager().giveVoteItems(p); }
    }

    /** Pick up to 8 maps at random for this cycle. */
    public void buildPool() {
        List<SGMap> copy = new ArrayList<>(allMaps);
        copy.removeIf(m -> !configured(m) || !plugin.getAdminPanel().isMapEnabled(m.getId()));
        Collections.shuffle(copy);
        poolMaps = new ArrayList<>(copy.subList(0, Math.min(plugin.getAdminPanel().getPoolSize(), copy.size())));
        poolMaps.forEach(SGMap::resetVotes);
        playerVotes.clear();
        selectedMap = null;
    }

    // ── voting ─────────────────────────────────────────────────────────────

    /** Register or switch a player's vote. Returns false for invalid or unchanged votes. */
    public boolean vote(UUID player, String mapId) {
        SGMap map = getPoolMapById(mapId);
        if (map == null) return false;

        String prev = playerVotes.get(player);
        if (map.getId().equals(prev)) return false;
        if (prev != null) {
            SGMap prevMap = getPoolMapById(prev);
            if (prevMap != null && prevMap.getVotes() > 0)
                prevMap.setVotes(prevMap.getVotes() - 1);
        }

        playerVotes.put(player, map.getId());
        map.addVote();
        return true;
    }

    /** Remove a departing player's vote. */
    public boolean removeVote(UUID player) {
        String previous = playerVotes.remove(player);
        if (previous == null) return false;
        SGMap map = getPoolMapById(previous);
        if (map != null && map.getVotes() > 0) map.setVotes(map.getVotes() - 1);
        return true;
    }

    /** Most votes wins; ties broken randomly. Sets and returns selectedMap. */
    public List<SGMap> getAllMaps() { return Collections.unmodifiableList(allMaps); }
    public SGMap resolveWinner() {
        selectedMap = null;
        int players = plugin.getGameHandler().getPlayerList().size();
        List<SGMap> eligible = new ArrayList<>(poolMaps);
        eligible.removeIf(m -> !configured(m) || !plugin.getAdminPanel().isMapEnabled(m.getId()) || m.getSpawnPoints().size() < players);
        Collections.shuffle(eligible);
        eligible.sort(Comparator.comparingInt(SGMap::getVotes).reversed());
        if (!eligible.isEmpty()) selectedMap=eligible.get(0);
        return selectedMap;
    }

    // ── getters ────────────────────────────────────────────────────────────

    public List<SGMap> getPoolMaps()          { return Collections.unmodifiableList(poolMaps); }
    public SGMap getSelectedMap()             { return selectedMap; }
    public SGMap getPoolMapById(String id)    {
        for (SGMap m : poolMaps)
            if (m.getId().equalsIgnoreCase(id)) return m;
        return null;
    }
    public SGMap getPoolMapByIndex(int i) {
        if (i < 0 || i >= poolMaps.size()) return null;
        return poolMaps.get(i);
    }
}

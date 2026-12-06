package net.survivalgames.opensg.module.map;

import lombok.Getter;
import net.survivalgames.opensg.OpenSG;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * @author EthsMC
 * @since 11/12/2024
 */
public class MapService {

    private final OpenSG plugin;

    private final List<SGMap> allMaps = new ArrayList<>();
    private List<SGMap> poolMaps = new ArrayList<>();
    private final Map<UUID, String> playerVotes = new HashMap<>();

    @Getter
    private SGMap selectedMap = null;

    private final Set<String> confirmed = new HashSet<>();

    public MapService(OpenSG plugin) {
        this.plugin = plugin;
        scan();
    }

    private void loadMaps() {
        this.allMaps.clear();
        this.confirmed.clear();
        File file = new File(this.plugin.getDataFolder(), "maps.yml");
        if (!file.exists()) {
            this.plugin.saveResource("maps.yml", false);
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection maps = cfg.getConfigurationSection("maps");
        if (maps == null) {
            this.plugin.getLogger().warning("maps.yml has no 'maps' section.");
            return;
        }

        for (String id : maps.getKeys(false)) {
            ConfigurationSection s = maps.getConfigurationSection(id);

            if (s == null) {
                continue;
            }

            if (s.getBoolean("configured", false)) {
                this.confirmed.add(id);
            }
            String displayName = s.getString("display-name", id);
            String author = s.getString("author", "Unknown");
            String worldName = s.getString("world", id);
            List<Location> spawns = new ArrayList<>();
            World world = Bukkit.getWorld(worldName);
            List<?> spawnList = s.getList("spawns", Collections.emptyList());
            for (Object obj : spawnList) {
                if (!(obj instanceof Map)) {
                    continue;
                }

                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>)obj;
                try {
                    double x = ((Number)m.get("x")).doubleValue();
                    double y = ((Number)m.get("y")).doubleValue();
                    double z = ((Number)m.get("z")).doubleValue();
                    float yaw = m.containsKey("yaw") ? ((Number)m.get("yaw")).floatValue() : 0f;
                    float pitch = m.containsKey("pitch") ? ((Number)m.get("pitch")).floatValue() : 0f;

                    spawns.add(new Location(world, x, y, z, yaw, pitch));
                } catch (Exception exception) {
                    this.plugin.getLogger().warning("Bad spawn entry in map " + id);
                }
            }

            this.allMaps.add(new SGMap(id, displayName, author, worldName, spawns));
        }

        this.plugin.getLogger().info("Loaded " + this.allMaps.size() + " maps.");
    }

    public int scan() {
        File root = new File(Bukkit.getWorldContainer(), "maps");

        if (!root.isDirectory() && !root.mkdirs()) {
            throw new IllegalStateException("Cannot create maps folder");
        }

        File file = new File(this.plugin.getDataFolder(), "maps.yml");
        YamlConfiguration cfg = new YamlConfiguration();
        try {
            if (file.exists()) {
                cfg.load(file);
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot read maps.yml", exception);
        }
        if (!cfg.isConfigurationSection("maps")) {
            cfg.createSection("maps");
        }
        ConfigurationSection section = cfg.getConfigurationSection("maps");
        Set<String> used = new HashSet<>();
        Set<String> worlds = new HashSet<>();
        for (String id : section.getKeys(false)) {
            used.add(id.toLowerCase(Locale.ROOT));
            worlds.add(section.getString(id + ".world", id));
        }

        File[] dirs = root.listFiles();
        if (dirs == null) {
            throw new IllegalStateException("Cannot list maps folder");
        }

        Arrays.sort(dirs, Comparator.comparing(File::getName));
        int count = 0;
        for (File dir : dirs) {
            String world = "maps/" + dir.getName();

            if (!validFolder(world) || worlds.contains(world)) {
                continue;
            }

            String base = Normalizer.normalize(dir.getName(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
            if (base.isEmpty()) {
                base = "arena";
            }
            if (Arrays.asList("info", "save", "ready", "exit", "cancel").contains(base)) {
                base = "map_" + base;
            }
            String id = base;
            int suffix = 2;
            while (used.contains(id)) {
                id = base + "_" + suffix++;
            }

            used.add(id);
            worlds.add(world);
            section.set(id + ".display-name", dir.getName());
            section.set(id + ".author", "Unknown");
            section.set(id + ".world", world);
            section.set(id + ".spawns", Collections.emptyList());
            count++;
        }

        try {
            if (count > 0 || !file.exists() || !YamlConfiguration.loadConfiguration(file).isConfigurationSection("maps")) {
                this.plugin.getDataFolder().mkdirs();
                cfg.save(file);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot save maps.yml", exception);
        }
        loadMaps();
        buildPool();

        return count;
    }

    public boolean validFolder(String name) {
        try {
            File base = Bukkit.getWorldContainer().getCanonicalFile();
            File folder = new File(base, name).getCanonicalFile();

            if (!folder.toPath().startsWith(base.toPath()) || folder.equals(base) || folder.toPath().startsWith(base.toPath().resolve("sg-runtime"))) {
                return false;
            }

            if (!Bukkit.getWorlds().isEmpty() && folder.equals(Bukkit.getWorlds().get(0).getWorldFolder().getCanonicalFile())) {
                return false;
            }

            return new File(folder, "level.dat").isFile() && new File(folder, "region").isDirectory();
        } catch (IOException exception) {
            return false;
        }
    }

    public boolean configured(SGMap map) {
        return this.confirmed.contains(map.getId()) && map.getSpawnPoints().size() >= this.plugin.getAdminService().getMaximumPlayers() && validFolder(map.getWorldName());
    }

    public String status(SGMap map) {
        return !validFolder(map.getWorldName()) ? "MISSING" : !configured(map) ? "UNCONFIGURED"
                : !this.plugin.getAdminService().isMapEnabled(map.getId())       ? "DISABLED"
                                                                               : "READY";
    }

    public Path source(SGMap map) {
        return new File(Bukkit.getWorldContainer(), map.getWorldName()).toPath().toAbsolutePath().normalize();
    }

    public int remove(String id, boolean missingOnly) throws IOException {
        File file = new File(this.plugin.getDataFolder(), "maps.yml");
        YamlConfiguration cfg = new YamlConfiguration();

        try {
            cfg.load(file);
        } catch (InvalidConfigurationException exception) {
            throw new IOException(exception);
        }
        int n = 0;
        for (SGMap m : this.allMaps) {
            if ((id == null || m.getId().equalsIgnoreCase(id)) && (!missingOnly || !validFolder(m.getWorldName()))) {
                cfg.set("maps." + m.getId(), null);
                n++;
            }
        }

        cfg.save(file);
        loadMaps();
        refreshPool();

        return n;
    }

    public void reloadSaved() {
        loadMaps();
        refreshPool();
    }

    public void refreshPool() {
        buildPool();
        for (Player p : Bukkit.getOnlinePlayers()) {
            this.plugin.getVoteService().clearVoteItems(p);
            this.plugin.getVoteService().giveVoteItems(p);
        }
    }

    public void buildPool() {
        List<SGMap> copy = new ArrayList<>(this.allMaps);

        copy.removeIf(m -> !configured(m) || !this.plugin.getAdminService().isMapEnabled(m.getId()));
        Collections.shuffle(copy);
        this.poolMaps = new ArrayList<>(copy.subList(0, Math.min(this.plugin.getAdminService().getPoolSize(), copy.size())));
        this.poolMaps.forEach(SGMap::resetVotes);
        this.playerVotes.clear();
        this.selectedMap = null;
    }

    public boolean vote(UUID player, String mapId) {
        SGMap map = getPoolMapById(mapId);

        if (map == null) {
            return false;
        }

        String prev = this.playerVotes.get(player);
        if (map.getId().equals(prev)) {
            return false;
        }

        if (prev != null) {
            SGMap prevMap = getPoolMapById(prev);
            if (prevMap != null && prevMap.getVotes() > 0) {
                prevMap.setVotes(prevMap.getVotes() - 1);
            }
        }
        this.playerVotes.put(player, map.getId());
        map.addVote();

        return true;
    }

    public boolean removeVote(UUID player) {
        String previous = this.playerVotes.remove(player);

        if (previous == null) {
            return false;
        }

        SGMap map = getPoolMapById(previous);
        if (map != null && map.getVotes() > 0) {
            map.setVotes(map.getVotes() - 1);
        }

        return true;
    }

    public List<SGMap> getAllMaps() {
        return Collections.unmodifiableList(this.allMaps);
    }

    public SGMap resolveWinner() {
        this.selectedMap = null;
        int players = this.plugin.getGameService().getPlayerList().size();
        List<SGMap> eligible = new ArrayList<>(this.poolMaps);
        eligible.removeIf(m -> !configured(m) || !this.plugin.getAdminService().isMapEnabled(m.getId()) || m.getSpawnPoints().size() < players);
        Collections.shuffle(eligible);
        eligible.sort(Comparator.comparingInt(SGMap::getVotes).reversed());
        if (!eligible.isEmpty()) {
            this.selectedMap = eligible.get(0);
        }

        return this.selectedMap;
    }

    public List<SGMap> getPoolMaps() {
        return Collections.unmodifiableList(this.poolMaps);
    }

    public SGMap getPoolMapById(String id) {
        for (SGMap m : this.poolMaps) {
            if (m.getId().equalsIgnoreCase(id)) {
                return m;
            }
        }

        return null;
    }

    public SGMap getPoolMapByIndex(int i) {
        if (i < 0 || i >= this.poolMaps.size()) {
            return null;
        }

        return this.poolMaps.get(i);
    }
}

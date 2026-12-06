package net.survivalgames.opensg.module.map;

import lombok.experimental.UtilityClass;
import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.BlockUtils;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
@UtilityClass
public class ChestBlockUtils {

    public File tierFile(OpenSG plugin, SGMap map) {
        return new File(new File(plugin.getDataFolder(), "chests"), map.getId() + ".yml");
    }

    private File file(OpenSG plugin, SGMap map) {
        return new File(new File(plugin.getDataFolder(), "chest-blocks"), map.getId() + ".yml");
    }

    public YamlConfiguration load(OpenSG plugin, SGMap map) {
        return YamlConfiguration.loadConfiguration(file(plugin, map));
    }

    public void save(OpenSG plugin, SGMap map, YamlConfiguration cfg) throws IOException {
        File f = file(plugin, map);

        Files.createDirectories(f.getParentFile().toPath());
        File tmp = File.createTempFile("chests-", ".tmp", f.getParentFile());
        try {
            cfg.save(tmp);
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tmp.toPath());
        }
    }

    private void recordOne(YamlConfiguration cfg, Block b) {
        String key = BlockUtils.key(b);
        cfg.set(key + ".type", b.getType().name());
        cfg.set(key + ".data", (int)b.getData() & 255);
    }

    public void record(YamlConfiguration cfg, Block b) {
        if (!BlockUtils.chest(b)) {
            return;
        }

        recordOne(cfg, b);
        if (b.getType() == Material.ENDER_CHEST) {
            return;
        }

        for (BlockFace face : new BlockFace[] {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block adjacent = b.getRelative(face);
            if (adjacent.getType() == b.getType()) {
                recordOne(cfg, adjacent);
            }
        }
    }

    public void apply(OpenSG plugin, SGMap map, World world) {
        YamlConfiguration cfg = load(plugin, map);
        for (String key : cfg.getKeys(false)) {
            try {
                String[] xyz = key.split("_");

                if (xyz.length != 3) {
                    throw new IllegalArgumentException("coordinates");
                }

                int x = Integer.parseInt(xyz[0]), y = Integer.parseInt(xyz[1]), z = Integer.parseInt(xyz[2]);
                Material type = Material.valueOf(cfg.getString(key + ".type", ""));
                int data = cfg.getInt(key + ".data", 2);
                if (y < 0 || y >= world.getMaxHeight() || data < 2 || data > 5 || (type != Material.CHEST && type != Material.TRAPPED_CHEST && type != Material.ENDER_CHEST)) {
                    throw new IllegalArgumentException("chest state");
                }

                if (type == Material.ENDER_CHEST) {
                    type = Material.CHEST;
                }
                Block b = world.getBlockAt(x, y, z);
                if (b.getType() != type || b.getData() != (byte)data) {
                    b.setTypeIdAndData(type.getId(), (byte)data, false);
                }
            } catch (IllegalArgumentException exception) {
                plugin.getLogger().warning("Invalid chest overlay entry: " + map.getId() + "/" + key);
            }
        }
    }
}

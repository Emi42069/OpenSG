package net.survivalgames.opensg.module.map;

import lombok.experimental.UtilityClass;
import net.survivalgames.opensg.OpenSG;
import org.bukkit.Material;
import org.bukkit.World;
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
public class BuildBlockUtils {

    private File file(OpenSG p, SGMap m) {
        return new File(new File(p.getDataFolder(), "build-blocks"), m.getId() + ".yml");
    }

    public YamlConfiguration load(OpenSG p, SGMap m) {
        return YamlConfiguration.loadConfiguration(file(p, m));
    }

    public void save(OpenSG p, SGMap m, YamlConfiguration cfg) throws IOException {
        File f = file(p, m);

        Files.createDirectories(f.getParentFile().toPath());
        if (f.exists()) {
            Files.copy(f.toPath(), new File(f.getPath() + ".bak").toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        File tmp = File.createTempFile("build-", ".tmp", f.getParentFile());
        try {
            cfg.save(tmp);
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tmp.toPath());
        }
    }

    public void apply(OpenSG p, SGMap m, World w) {
        YamlConfiguration cfg = load(p, m);
        for (String k : cfg.getKeys(false)) {
            try {
                String[] xyz = k.split("_");

                if (xyz.length != 3) {
                    throw new IllegalArgumentException();
                }

                int x = Integer.parseInt(xyz[0]), y = Integer.parseInt(xyz[1]), z = Integer.parseInt(xyz[2]);
                Material type = Material.valueOf(cfg.getString(k + ".type", ""));
                int data = cfg.getInt(k + ".data", 0);
                if (y < 0 || y >= w.getMaxHeight() || data < 0 || data > 15 || !type.isBlock()) {
                    throw new IllegalArgumentException();
                }

                w.getBlockAt(x, y, z).setTypeIdAndData(type.getId(), (byte)data, false);
            } catch (IllegalArgumentException exception) {
                p.getLogger().warning("Invalid build overlay: " + m.getId() + "/" + k);
            }
        }
    }
}

package net.survivalgames.opensg.editor;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.map.SGMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Persistent, selective chest overlay; never saves the disposable arena world. */
public final class ChestBlocks {
    private ChestBlocks() {}
    private static File file(SGPlugin plugin, SGMap map) {
        return new File(new File(plugin.getDataFolder(), "chest-blocks"), map.getId()+".yml");
    }
    public static YamlConfiguration load(SGPlugin plugin, SGMap map) {
        return YamlConfiguration.loadConfiguration(file(plugin,map));
    }
    public static void save(SGPlugin plugin, SGMap map, YamlConfiguration cfg) throws IOException {
        File f=file(plugin,map);
        Files.createDirectories(f.getParentFile().toPath());
        File tmp=File.createTempFile("chests-", ".tmp", f.getParentFile());
        try {
            cfg.save(tmp);
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(tmp.toPath()); }
    }
    private static void recordOne(YamlConfiguration cfg, Block b) {
        String key=MapEditor.key(b);
        cfg.set(key+".type",b.getType().name());
        cfg.set(key+".data",(int)b.getData() & 255);
    }
    public static void record(YamlConfiguration cfg, Block b) {
        if(!MapEditor.chest(b)) return;
        recordOne(cfg,b);
        if(b.getType()==Material.ENDER_CHEST) return;
        for(BlockFace face:new BlockFace[]{BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST}) {
            Block adjacent=b.getRelative(face);
            if(adjacent.getType()==b.getType()) recordOne(cfg,adjacent);
        }
    }
    public static void apply(SGPlugin plugin, SGMap map, World world) {
        YamlConfiguration cfg=load(plugin,map);
        for(String key:cfg.getKeys(false)) {
            try {
                String[] xyz=key.split("_");
                if(xyz.length!=3) throw new IllegalArgumentException("coordinates");
                int x=Integer.parseInt(xyz[0]), y=Integer.parseInt(xyz[1]), z=Integer.parseInt(xyz[2]);
                Material type=Material.valueOf(cfg.getString(key+".type",""));
                int data=cfg.getInt(key+".data",2);
                if(y<0 || y>=world.getMaxHeight() || data<2 || data>5 || (type!=Material.CHEST && type!=Material.TRAPPED_CHEST && type!=Material.ENDER_CHEST)) throw new IllegalArgumentException("chest state");
                // OpenSG treats ender chests as ordinary loot chests in runtime worlds.
                if(type==Material.ENDER_CHEST) type=Material.CHEST;
                Block b=world.getBlockAt(x,y,z);
                if(b.getType()!=type || b.getData()!=(byte)data) b.setTypeIdAndData(type.getId(),(byte)data,false);
            } catch(IllegalArgumentException ex) { plugin.getLogger().warning("Invalid chest overlay entry: "+map.getId()+"/"+key); }
        }
    }
}

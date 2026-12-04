package net.survivalgames.opensg.loot.tables;
import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.listener.game.FlintAndSteelListener;
import net.survivalgames.opensg.util.ItemBuilder;
import net.survivalgames.opensg.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import java.io.File;
import java.util.*;

public class MCSGLootTable {
    private int averageItemCount=6;
    private double tier2SwordChance=20;
    private List<ItemStack> tier1Items, tier2Items;
    public int getAverageItemCount(){return averageItemCount;}
    public double getTier2SwordChance(){return tier2SwordChance;}
    public List<ItemStack> getTier1Items(){return tier1Items;}
    public List<ItemStack> getTier2Items(){return tier2Items;}
    public MCSGLootTable(SGPlugin plugin){
        File file=new File(plugin.getDataFolder(),"loot.yml");
        if(!file.exists()) plugin.saveResource("loot.yml",false);
        YamlConfiguration yaml=new YamlConfiguration();
        try { yaml.load(file); } catch(Exception ex){throw new IllegalArgumentException("Invalid loot.yml",ex);}
        averageItemCount=Math.max(0,Math.min(54,yaml.getInt("average-item-count",6)));
        tier2SwordChance=Math.max(0,Math.min(100,yaml.getDouble("tier2-sword-chance",20)));
        tier1Items=read(plugin,yaml.getConfigurationSection("tier1"));
        tier2Items=read(plugin,yaml.getConfigurationSection("tier2"));
    }
    private List<ItemStack> read(SGPlugin plugin,ConfigurationSection section){
        List<ItemStack> result=new ArrayList<>();
        if(section==null) throw new IllegalArgumentException("Missing loot tier");
        for(String key:section.getKeys(false)){
            Material material=Material.matchMaterial(key);
            if(material==null || material==Material.AIR){plugin.getLogger().warning("Invalid loot material: "+key);continue;}
            int weight=Math.max(0,Math.min(1000,section.getInt(key+".weight",1)));
            int amount=Math.max(1,Math.min(material.getMaxStackSize(),section.getInt(key+".amount",1)));
            String lore=section.getString(key+".lore");
            ItemStack item=lore==null?new ItemStack(material):new ItemBuilder(material).lore(Collections.singletonList(TextUtil.translate(lore))).build();
            item.setAmount(amount);
            if(material==Material.FLINT_AND_STEEL) item=FlintAndSteelListener.limit(item);
            for(int i=0;i<weight;i++) result.add(item);
        }
        return result;
    }
}

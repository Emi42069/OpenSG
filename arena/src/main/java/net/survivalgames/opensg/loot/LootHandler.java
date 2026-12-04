package net.survivalgames.opensg.loot;
import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.editor.MapEditor;
import net.survivalgames.opensg.map.SGMap;
import net.survivalgames.opensg.loot.tables.MCSGLootTable;
import org.bukkit.block.Block;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Chest;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.*;
import java.util.*;
public final class LootHandler implements Listener {
    private final SGPlugin plugin;
    private MCSGLootTable table;
    private final Set<String> filled=new HashSet<>();
    private final Map<String, Inventory> enderInventories=new HashMap<>();
    private final Random random=new Random();
    private YamlConfiguration tiers;
    private final Map<Inventory,Block> enderBlocks=new HashMap<>();
    private boolean animationWarning;
    private final Set<String> diamondChests = new HashSet<>();
    private int diamondsAssigned;
    private int goldenApplesAssigned;
    private void animate(Block b, boolean open) {
        try {
            Object world=b.getWorld().getClass().getMethod("getHandle").invoke(b.getWorld());
            String pkg=world.getClass().getPackage().getName();
            Class<?> pos=Class.forName(pkg+".BlockPosition"), block=Class.forName(pkg+".Block");
            Object location=pos.getConstructor(int.class,int.class,int.class).newInstance(b.getX(),b.getY(),b.getZ());
            Object nmsBlock=block.getMethod("getById",int.class).invoke(null,130);
            world.getClass().getMethod("playBlockAction",pos,block,int.class,int.class).invoke(world,location,nmsBlock,1,open?1:0);
        } catch(ReflectiveOperationException | RuntimeException ex) { if(!animationWarning){animationWarning=true;plugin.getLogger().warning("Ender chest animation unavailable: "+ex);} }
        b.getWorld().playSound(b.getLocation().add(.5,.5,.5),open?org.bukkit.Sound.CHEST_OPEN:org.bukkit.Sound.CHEST_CLOSE,.5F,1F);
    }
    @EventHandler public void close(org.bukkit.event.inventory.InventoryCloseEvent e){
        Block b=enderBlocks.get(e.getInventory());
        if(b!=null && e.getInventory().getViewers().size()<=1) animate(b,false);
    }
    public LootHandler(SGPlugin plugin) { this.plugin=plugin; this.table=new MCSGLootTable(plugin); }
    public void begin(SGMap map) {
        end(); try { table=new MCSGLootTable(plugin); } catch(RuntimeException ex){plugin.getLogger().warning("Keeping previous loot table: "+ex.getMessage());} tiers=YamlConfiguration.loadConfiguration(plugin.getMapEditor().file(map));
        // Reserve four distinct configured chests for one diamond each.
        // This guarantees four diamonds in the full chest pool, provided at least four
        // configured chests exist and players open them. Never create extra diamonds.
        List<String> keys = new ArrayList<>(tiers.getKeys(false));
        Collections.shuffle(keys, random);
        for (int i=0; i<Math.min(4,keys.size()); i++) diamondChests.add(keys.get(i));
        if(keys.size()<4) plugin.getLogger().warning("Only "+keys.size()+" configured chests: cannot reserve 4 diamonds");
    }
    public void end() { filled.clear(); enderInventories.clear(); enderBlocks.clear(); diamondChests.clear(); diamondsAssigned=0; goldenApplesAssigned=0; tiers=null; }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void open(PlayerInteractEvent e) {
        if(e.getAction()!=Action.RIGHT_CLICK_BLOCK || plugin.getGameHandler().getSpectatorList().contains(e.getPlayer().getUniqueId())) return;
        Block clicked=e.getClickedBlock();
        if(clicked==null || !clicked.getWorld().equals(plugin.getArenaWorldManager().getActive())) return;
        if(!plugin.getGameHandler().isCombat() || plugin.getGameHandler().isDmCountdown() || !plugin.getGameHandler().getPlayerList().contains(e.getPlayer().getUniqueId()) || tiers==null) {
            if(clicked.getType()==Material.ENDER_CHEST) e.setCancelled(true);
            return;
        }
        SGMap map=plugin.getMapHandler().getSelectedMap(); Block b=e.getClickedBlock();
        if(map==null || !MapEditor.chest(b) || !b.getWorld().equals(plugin.getArenaWorldManager().getActive())) return;
        String k=MapEditor.chestKey(b);
        if(b.getType()==Material.ENDER_CHEST) {
            e.setCancelled(true);
            Inventory inv=enderInventories.get(k);
            if(inv==null) {
                inv=Bukkit.createInventory(null,27,"Ender Chest");
                populate(inv,k); enderInventories.put(k,inv); enderBlocks.put(inv,b);
            }
            if(e.getPlayer().getOpenInventory().getTopInventory().equals(inv)) return;
            boolean first=inv.getViewers().isEmpty();
            if(e.getPlayer().openInventory(inv)!=null && first) animate(b,true);
            return;
        }
        // A double chest has one shared inventory; initialize it only once.
        Inventory inv=((Chest)b.getState()).getInventory();
        if(inv instanceof DoubleChestInventory) {
            DoubleChestInventory pair=(DoubleChestInventory)inv;
            String left=MapEditor.key(((Chest)pair.getLeftSide().getHolder()).getBlock());
            String right=MapEditor.key(((Chest)pair.getRightSide().getHolder()).getBlock());
            if(filled.contains(left) || filled.contains(right)) return;
            filled.add(left); filled.add(right);
            boolean tier2=tiers.getInt(left,1)==2 || tiers.getInt(right,1)==2;
            Set<String> armorSlots=new HashSet<>();
            populate(pair.getLeftSide(),left,tier2,armorSlots);
            populate(pair.getRightSide(),right,tier2,armorSlots);
            return;
        } else if(!filled.add(k)) return;
        populate(inv,k);
    }
    private static boolean sword(Material material) { return material.name().endsWith("_SWORD"); }
    private static boolean armor(Material material) {
        String name = material.name();
        return name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE") || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS");
    }
    private void populate(Inventory inv,String k) {
        populate(inv,k,tiers.getInt(k,1)==2,new HashSet<String>());
    }
    private static String armorSlot(Material material) {
        return armor(material) ? material.name().substring(material.name().lastIndexOf('_')+1) : "";
    }
    private void populate(Inventory inv,String k,boolean tier2,Set<String> armorSlots) {
        inv.clear(); List<ItemStack> items=tier2?table.getTier2Items():table.getTier1Items();
        List<Integer> slots=new ArrayList<>(); for(int n=0;n<inv.getSize();n++) slots.add(n); Collections.shuffle(slots,random);
        // Guaranteed diamonds are reserved per match, not rolled independently per chest.
        if (diamondChests.remove(k) && diamondsAssigned < 4 && !slots.isEmpty()) {
            inv.setItem(slots.remove(0), new ItemStack(Material.DIAMOND));
            diamondsAssigned++;
        }
        // Sample without replacement by material, retaining the table's initial weights.
        List<ItemStack> candidates=new ArrayList<>(items);
        candidates.removeIf(item -> item.getType()==Material.DIAMOND || armorSlots.contains(armorSlot(item.getType())));
        if(goldenApplesAssigned>=2) candidates.removeIf(item -> item.getType()==Material.GOLDEN_APPLE);
        // Roll sword presence once per inventory, independently of normal loot weights.
        List<ItemStack> swords=new ArrayList<>();
        for(ItemStack item:candidates) if(sword(item.getType())) swords.add(item);
        if(tier2) candidates.removeIf(item -> sword(item.getType()));
        int used=0;
        if(tier2 && !swords.isEmpty() && !slots.isEmpty() && table.getAverageItemCount()>0 && random.nextDouble()*100<table.getTier2SwordChance()) {
            inv.setItem(slots.get(0),swords.get(random.nextInt(swords.size())).clone()); used=1;
        }
        int armorPieces=0;
        for(int n=used;n<Math.min(table.getAverageItemCount(),slots.size()) && !candidates.isEmpty();n++) {
            ItemStack chosen=candidates.get(random.nextInt(candidates.size()));
            if (chosen.getType()==Material.GOLDEN_APPLE) {
                // At most two golden apples in the match, and a rare 1-in-4 roll.
                if (goldenApplesAssigned>=2 || random.nextInt(4)!=0) {
                    candidates.removeIf(item -> item.getType()==Material.GOLDEN_APPLE);
                    n--; continue;
                }
                goldenApplesAssigned++;
            }
            inv.setItem(slots.get(n),chosen.clone());
            candidates.removeIf(item -> item.getType()==chosen.getType());
            if(sword(chosen.getType())) candidates.removeIf(item -> sword(item.getType()));
            if (armor(chosen.getType())) {
                String slot=armorSlot(chosen.getType());
                armorSlots.add(slot);
                candidates.removeIf(item -> slot.equals(armorSlot(item.getType())));
                if (++armorPieces >= 2) candidates.removeIf(item -> armor(item.getType()));
            }
        }
    }
}

package net.survivalgames.opensg.module.loot;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.BlockUtils;
import net.survivalgames.opensg.module.loot.table.MCSGLootTable;
import net.survivalgames.opensg.module.map.ChestBlockUtils;
import net.survivalgames.opensg.module.map.SGMap;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.DoubleChestInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
public class LootService {

    private final OpenSG plugin;

    private MCSGLootTable table;
    private final Set<String> filled = new HashSet<>();
    private final Map<String, Inventory> enderInventories = new HashMap<>();
    private final Random random = new Random();
    private YamlConfiguration tiers;
    private final Map<Inventory, Block> enderBlocks = new HashMap<>();
    private boolean animationWarning;
    private final Set<String> diamondChests = new HashSet<>();
    private int diamondsAssigned;
    private int goldenApplesAssigned;

    private void animate(Block b, boolean open) {
        try {
            Object world = b.getWorld().getClass().getMethod("getHandle").invoke(b.getWorld());
            String pkg = world.getClass().getPackage().getName();
            Class<?> pos = Class.forName(pkg + ".BlockPosition"), block = Class.forName(pkg + ".Block");
            Object location = pos.getConstructor(int.class, int.class, int.class).newInstance(b.getX(), b.getY(), b.getZ());
            Object nmsBlock = block.getMethod("getById", int.class).invoke(null, 130);

            world.getClass().getMethod("playBlockAction", pos, block, int.class, int.class).invoke(world, location, nmsBlock, 1, open ? 1 : 0);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            if (!this.animationWarning) {
                this.animationWarning = true;
                this.plugin.getLogger().warning("Ender chest animation unavailable: " + exception);
            }
        }
        b.getWorld().playSound(b.getLocation().add(.5, .5, .5), open ? Sound.CHEST_OPEN : Sound.CHEST_CLOSE, .5F, 1F);
    }

    public void handleClose(InventoryCloseEvent e) {
        Block b = this.enderBlocks.get(e.getInventory());
        if (b != null && e.getInventory().getViewers().size() <= 1) {
            animate(b, false);
        }
    }

    public LootService(OpenSG plugin) {
        this.plugin = plugin;
        this.table = new MCSGLootTable(plugin);
    }

    public void begin(SGMap map) {
        end();
        try {
            this.table = new MCSGLootTable(this.plugin);
        } catch (RuntimeException exception) {
            this.plugin.getLogger().warning("Keeping previous loot table: " + exception.getMessage());
        }
        this.tiers = YamlConfiguration.loadConfiguration(ChestBlockUtils.tierFile(this.plugin, map));
        List<String> keys = new ArrayList<>(this.tiers.getKeys(false));
        Collections.shuffle(keys, this.random);
        for (int i = 0; i < Math.min(4, keys.size()); i++) {
            this.diamondChests.add(keys.get(i));
        }

        if (keys.size() < 4) {
            this.plugin.getLogger().warning("Only " + keys.size() + " configured chests: cannot reserve 4 diamonds");
        }
    }

    public void end() {
        this.filled.clear();
        this.enderInventories.clear();
        this.enderBlocks.clear();
        this.diamondChests.clear();
        this.diamondsAssigned = 0;
        this.goldenApplesAssigned = 0;
        this.tiers = null;
    }

    public void handleOpen(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || this.plugin.getGameService().getSpectatorList().contains(e.getPlayer().getUniqueId())) {
            return;
        }

        Block clicked = e.getClickedBlock();
        if (clicked == null || !clicked.getWorld().equals(this.plugin.getArenaWorldService().getActive())) {
            return;
        }

        if (!this.plugin.getGameService().isCombat() || this.plugin.getGameService().isDmCountdown() || !this.plugin.getGameService().getPlayerList().contains(e.getPlayer().getUniqueId()) || this.tiers == null) {
            if (clicked.getType() == Material.ENDER_CHEST) {
                e.setCancelled(true);
            }
            return;
        }

        SGMap map = this.plugin.getMapService().getSelectedMap();
        Block b = e.getClickedBlock();
        if (map == null || !BlockUtils.chest(b) || !b.getWorld().equals(this.plugin.getArenaWorldService().getActive())) {
            return;
        }

        String k = BlockUtils.chestKey(b);
        if (b.getType() == Material.ENDER_CHEST) {
            e.setCancelled(true);
            Inventory inv = this.enderInventories.get(k);
            if (inv == null) {
                inv = Bukkit.createInventory(null, 27, "Ender Chest");
                populate(inv, k);
                this.enderInventories.put(k, inv);
                this.enderBlocks.put(inv, b);
            }
            if (e.getPlayer().getOpenInventory().getTopInventory().equals(inv)) {
                return;
            }

            boolean first = inv.getViewers().isEmpty();
            if (e.getPlayer().openInventory(inv) != null && first) {
                animate(b, true);
            }
            return;
        }

        Inventory inv = ((Chest)b.getState()).getInventory();
        if (inv instanceof DoubleChestInventory) {
            DoubleChestInventory pair = (DoubleChestInventory)inv;
            String left = BlockUtils.key(((Chest)pair.getLeftSide().getHolder()).getBlock());
            String right = BlockUtils.key(((Chest)pair.getRightSide().getHolder()).getBlock());

            if (this.filled.contains(left) || this.filled.contains(right)) {
                return;
            }

            this.filled.add(left);
            this.filled.add(right);
            boolean tier2 = this.tiers.getInt(left, 1) == 2 || this.tiers.getInt(right, 1) == 2;
            Set<String> armorSlots = new HashSet<>();
            populate(pair.getLeftSide(), left, tier2, armorSlots);
            populate(pair.getRightSide(), right, tier2, armorSlots);
            return;
        } else if (!this.filled.add(k)) {
            return;
        }
        populate(inv, k);
    }

    private static boolean sword(Material material) {
        return material.name().endsWith("_SWORD");
    }

    private static boolean armor(Material material) {
        String name = material.name();
        return name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE") || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS");
    }

    private void populate(Inventory inv, String k) {
        populate(inv, k, this.tiers.getInt(k, 1) == 2, new HashSet<String>());
    }

    private static String armorSlot(Material material) {
        return armor(material) ? material.name().substring(material.name().lastIndexOf('_') + 1) : "";
    }

    private void populate(Inventory inv, String k, boolean tier2, Set<String> armorSlots) {
        inv.clear();
        List<ItemStack> items = tier2 ? this.table.getTier2Items() : this.table.getTier1Items();
        List<Integer> slots = new ArrayList<>();
        for (int n = 0; n < inv.getSize(); n++) {
            slots.add(n);
        }

        Collections.shuffle(slots, this.random);
        if (this.diamondChests.remove(k) && this.diamondsAssigned < 4 && !slots.isEmpty()) {
            inv.setItem(slots.remove(0), new ItemStack(Material.DIAMOND));
            this.diamondsAssigned++;
        }
        List<ItemStack> candidates = new ArrayList<>(items);
        candidates.removeIf(item -> item.getType() == Material.DIAMOND || armorSlots.contains(armorSlot(item.getType())));
        if (this.goldenApplesAssigned >= 2) {
            candidates.removeIf(item -> item.getType() == Material.GOLDEN_APPLE);
        }
        List<ItemStack> swords = new ArrayList<>();
        for (ItemStack item : candidates) {
            if (sword(item.getType())) {
                swords.add(item);
            }
        }

        if (tier2) {
            candidates.removeIf(item -> sword(item.getType()));
        }
        int used = 0;
        if (tier2 && !swords.isEmpty() && !slots.isEmpty() && this.table.getAverageItemCount() > 0 && this.random.nextDouble() * 100 < this.table.getTier2SwordChance()) {
            inv.setItem(slots.get(0), swords.get(this.random.nextInt(swords.size())).clone());
            used = 1;
        }
        int armorPieces = 0;
        for (int n = used; n < Math.min(this.table.getAverageItemCount(), slots.size()) && !candidates.isEmpty(); n++) {
            ItemStack chosen = candidates.get(this.random.nextInt(candidates.size()));

            if (chosen.getType() == Material.GOLDEN_APPLE) {
                if (this.goldenApplesAssigned >= 2 || this.random.nextInt(4) != 0) {
                    candidates.removeIf(item -> item.getType() == Material.GOLDEN_APPLE);
                    n--;
                    continue;
                }

                this.goldenApplesAssigned++;
            }
            inv.setItem(slots.get(n), chosen.clone());
            candidates.removeIf(item -> item.getType() == chosen.getType());
            if (sword(chosen.getType())) {
                candidates.removeIf(item -> sword(item.getType()));
            }
            if (armor(chosen.getType())) {
                String slot = armorSlot(chosen.getType());

                armorSlots.add(slot);
                candidates.removeIf(item -> slot.equals(armorSlot(item.getType())));
                if (++armorPieces >= 2) {
                    candidates.removeIf(item -> armor(item.getType()));
                }
            }
        }
    }
}

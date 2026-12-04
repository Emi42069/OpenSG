package net.survivalgames.opensg.vote;

import net.survivalgames.opensg.map.SGMap;
import net.survivalgames.opensg.util.TextUtil;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.List;

public class VoteItem {

    // Keep the identifier separate from the visible title. Lore is supported by 1.7 clients.
    private static final String ID_PREFIX = ChatColor.DARK_GRAY + "Map ID: ";

    public static ItemStack build(SGMap map, int votes) {
        ItemStack item = new ItemStack(Material.PAPER, stackAmount(votes));
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatColor.WHITE + TextUtil.translate(map.getDisplayName()));

        meta.setLore(buildLore(map, votes));

        // enchant glow
        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);

        item.setItemMeta(meta);
        return item;
    }

    /** Update stack amount and lore (title unchanged). */
    public static ItemStack updateVotes(ItemStack item, SGMap map, int votes) {
        if (item == null || item.getType() != Material.PAPER) return item;
        item.setAmount(stackAmount(votes));
        ItemMeta meta = item.getItemMeta();
        meta.setLore(buildLore(map, votes));
        item.setItemMeta(meta);
        return item;
    }

    private static int stackAmount(int votes) {
        return Math.max(1, Math.min(Material.PAPER.getMaxStackSize(), votes));
    }

    private static List<String> buildLore(SGMap map, int votes) {
        return Arrays.asList(
                ChatColor.GRAY + "Author: " + ChatColor.WHITE + map.getAuthor(),
                "",
                ChatColor.YELLOW + "Votes: " + ChatColor.GREEN + votes,
                "",
                ChatColor.GRAY + "Right-click to vote!",
                ID_PREFIX + map.getId()
        );
    }

    /** Extract mapId from an item built by VoteItem.build(), or null if not a vote item. */
    public static String extractMapId(ItemStack item) {
        if (item == null || item.getType() != Material.PAPER) return null;
        if (!item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        if (!meta.hasLore()) return null;
        for (String line : meta.getLore()) {
            if (line.startsWith(ID_PREFIX)) {
                String id = line.substring(ID_PREFIX.length());
                return id.isEmpty() ? null : id;
            }
        }
        return null;
    }
}

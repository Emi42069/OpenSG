package net.survivalgames.opensg.module.vote.menu;

import net.survivalgames.opensg.common.ItemBuilder;
import net.survivalgames.opensg.module.map.SGMap;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;
import java.util.List;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class VoteItem {

    private static final String ID_PREFIX = ChatColor.DARK_GRAY + "Map ID: ";

    public static ItemStack build(SGMap map, int votes) {
        return new ItemBuilder(Material.PAPER)
                .amount(stackAmount(votes))
                .name("&f" + map.getDisplayName())
                .lore(buildLore(map, votes))
                .enchant(Enchantment.DURABILITY, 1)
                .flags(ItemFlag.HIDE_ENCHANTS)
                .build();
    }

    public static ItemStack updateVotes(ItemStack item, SGMap map, int votes) {
        if (item == null || item.getType() != Material.PAPER) {
            return item;
        }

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
        return Arrays.asList(ChatColor.GRAY + "Author: " + ChatColor.WHITE + map.getAuthor(), "", ChatColor.YELLOW + "Votes: " + ChatColor.GREEN + votes, "", ChatColor.GRAY + "Right-click to vote!", ID_PREFIX + map.getId());
    }

    public static String extractMapId(ItemStack item) {
        if (item == null || item.getType() != Material.PAPER) {
            return null;
        }

        if (!item.hasItemMeta()) {
            return null;
        }

        ItemMeta meta = item.getItemMeta();
        if (!meta.hasLore()) {
            return null;
        }

        for (String line : meta.getLore()) {
            if (line.startsWith(ID_PREFIX)) {
                String id = line.substring(ID_PREFIX.length());
                return id.isEmpty() ? null : id;
            }
        }

        return null;
    }
}

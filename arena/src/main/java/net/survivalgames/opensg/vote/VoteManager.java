package net.survivalgames.opensg.vote;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.map.MapHandler;
import net.survivalgames.opensg.map.SGMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

public class VoteManager {

    // how many hotbar slots to use for vote items (max 8, we have slots 0-7)
    public static final int MAX_VOTE_SLOTS = 8;

    private final SGPlugin plugin;

    public VoteManager(SGPlugin plugin) {
        this.plugin = plugin;
    }

    public static ItemStack adminItem() {
        ItemStack item = new ItemStack(org.bukkit.Material.NETHER_STAR);
        org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§d§lSG Admin");
        meta.setLore(java.util.Collections.singletonList("§7Right click to open"));
        item.setItemMeta(meta);
        return item;
    }

    /** Give all pool maps as vote items in hotbar slots 0..N-1 */
    public void giveVoteItems(Player player) {
        MapHandler mh = plugin.getMapHandler();
        List<SGMap> pool = mh.getPoolMaps();
        for (int i = 0; i < pool.size() && i < MAX_VOTE_SLOTS; i++) {
            SGMap map = pool.get(i);
            player.getInventory().setItem(i, VoteItem.build(map, map.getVotes()));
        }
        player.getInventory().setItem(8, plugin.getAdminPanel().anyAdmin(player) ? adminItem() : null);
        player.updateInventory();
    }

    /** Clear only the vote slots */
    public void clearVoteItems(Player player) {
        for (int i = 0; i < MAX_VOTE_SLOTS; i++)
            player.getInventory().setItem(i, null);
        if (player.getInventory().getItem(8) != null && adminItem().isSimilar(player.getInventory().getItem(8))) player.getInventory().setItem(8, null);
        player.updateInventory();
    }

    /**
     * Rebuild vote items for every online player to reflect current vote counts.
     * Called after any vote change.
     */
    public void refreshAllHotbars() {
        MapHandler mh = plugin.getMapHandler();
        List<SGMap> pool = mh.getPoolMaps();

        for (Player player : Bukkit.getOnlinePlayers()) {
            for (int slot = 0; slot < pool.size() && slot < MAX_VOTE_SLOTS; slot++) {
                SGMap map = pool.get(slot);
                ItemStack current = player.getInventory().getItem(slot);
                String id = VoteItem.extractMapId(current);
                if (map.getId().equals(id)) {
                    // update amount and lore, don't replace the whole stack (avoids flicker)
                    VoteItem.updateVotes(current, map, map.getVotes());
                    player.getInventory().setItem(slot, current);
                }
            }
            player.updateInventory();
        }
    }
}

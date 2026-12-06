package net.survivalgames.opensg.module.vote;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.ItemBuilder;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.module.game.GameService;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.map.MapService;
import net.survivalgames.opensg.module.map.SGMap;
import net.survivalgames.opensg.module.vote.menu.VoteItem;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class VoteService {

    public static final int MAX_VOTE_SLOTS = 8;

    private final OpenSG plugin;

    public VoteService(OpenSG plugin) {
        this.plugin = plugin;
    }

    public ItemStack adminItem() {
        return new ItemBuilder(Material.NETHER_STAR)
                .name("&d&lSG Admin")
                .lore("&7Right click to open")
                .build();
    }

    public void handleInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        GameService gameService = this.plugin.getGameService();
        if (gameService.getGameState() != GameState.LOBBY) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack item = player.getItemInHand();
        if (player.getInventory().getHeldItemSlot() == 8 && adminItem().isSimilar(item)) {
            event.setCancelled(true);
            if (this.plugin.getAdminService().anyAdmin(player) && !this.plugin.getMapEditorService().editing(player)) {
                player.performCommand("sgadmin");
            }
            return;
        }

        String mapId = VoteItem.extractMapId(item);
        if (mapId == null) {
            return;
        }

        event.setCancelled(true);
        MapService mapService = this.plugin.getMapService();
        SGMap map = mapService.getPoolMapById(mapId);
        if (map == null) {
            return;
        }

        boolean changed = mapService.vote(player.getUniqueId(), mapId);
        if (!changed) {
            return;
        }

        player.sendMessage(TextUtils.translate("&aVoted for &f" + map.getDisplayName() + "&a! &7(" + map.getVotes() + " votes)"));
        refreshAllHotbars();
    }

    public void giveVoteItems(Player player) {
        MapService mh = this.plugin.getMapService();
        List<SGMap> pool = mh.getPoolMaps();

        for (int i = 0; i < pool.size() && i < MAX_VOTE_SLOTS; i++) {
            SGMap map = pool.get(i);
            player.getInventory().setItem(i, VoteItem.build(map, map.getVotes()));
        }

        player.getInventory().setItem(8, this.plugin.getAdminService().anyAdmin(player) ? adminItem() : null);
        player.updateInventory();
    }

    public void clearVoteItems(Player player) {
        for (int i = 0; i < MAX_VOTE_SLOTS; i++) {
            player.getInventory().setItem(i, null);
        }

        if (player.getInventory().getItem(8) != null && adminItem().isSimilar(player.getInventory().getItem(8))) {
            player.getInventory().setItem(8, null);
        }
        player.updateInventory();
    }

    public void refreshAllHotbars() {
        MapService mh = this.plugin.getMapService();
        List<SGMap> pool = mh.getPoolMaps();
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (int slot = 0; slot < pool.size() && slot < MAX_VOTE_SLOTS; slot++) {
                SGMap map = pool.get(slot);
                ItemStack current = player.getInventory().getItem(slot);
                String id = VoteItem.extractMapId(current);

                if (map.getId().equals(id)) {
                    VoteItem.updateVotes(current, map, map.getVotes());
                    player.getInventory().setItem(slot, current);
                }
            }

            player.updateInventory();
        }
    }
}

package net.survivalgames.opensg.listener.game;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.game.state.GameState;
import net.survivalgames.opensg.map.MapHandler;
import net.survivalgames.opensg.map.SGMap;
import net.survivalgames.opensg.vote.VoteItem;
import net.survivalgames.opensg.vote.VoteManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public class VoteListener implements Listener {

    private final SGPlugin plugin;

    public VoteListener(SGPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        GameHandler gh = plugin.getGameHandler();
        if (gh.getGameState() != GameState.LOBBY) return;

        Player player = event.getPlayer();
        ItemStack item = player.getItemInHand();

        if (player.getInventory().getHeldItemSlot() == 8 && VoteManager.adminItem().isSimilar(item)) {
            event.setCancelled(true);
            if (plugin.getAdminPanel().anyAdmin(player) && !plugin.getMapEditor().editing(player)) player.performCommand("sgadmin");
            return;
        }

        String mapId = VoteItem.extractMapId(item);
        if (mapId == null) return;

        event.setCancelled(true);

        MapHandler mh = plugin.getMapHandler();
        SGMap map = mh.getPoolMapById(mapId);
        if (map == null) return;

        boolean changed = mh.vote(player.getUniqueId(), mapId);
        if (!changed) return;

        player.sendMessage("§aVoted for §f" + map.getDisplayName().replace("&", "§") + "§a! §7(" + map.getVotes() + " votes)");

        // refresh vote items in all online lobby players' hotbars
        plugin.getVoteManager().refreshAllHotbars();
    }
}

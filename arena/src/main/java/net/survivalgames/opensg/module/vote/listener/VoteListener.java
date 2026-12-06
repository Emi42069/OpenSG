package net.survivalgames.opensg.module.vote.listener;

import net.survivalgames.opensg.OpenSG;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class VoteListener implements Listener {

    private final OpenSG plugin;

    public VoteListener(OpenSG plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        this.plugin.getVoteService().handleInteract(event);
    }
}

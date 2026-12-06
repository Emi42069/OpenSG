package net.survivalgames.opensg.module.profile.listener;

import net.survivalgames.opensg.module.profile.ProfileService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * @author EthsMC
 * @since 11/12/2024
 */
public class PlayerQuitListener implements Listener {

    private final ProfileService profileService;

    public PlayerQuitListener(ProfileService profileService) {
        this.profileService = profileService;
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.profileService.handleQuit(event);
    }
}

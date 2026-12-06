package net.survivalgames.opensg.module.profile.listener;

import net.survivalgames.opensg.module.profile.ProfileService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * @author EthsMC
 * @since 11/12/2024
 */
public class PlayerJoinListener implements Listener {

    private final ProfileService profileService;

    public PlayerJoinListener(ProfileService profileService) {
        this.profileService = profileService;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        this.profileService.handleJoin(event);
    }
}

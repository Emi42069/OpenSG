package net.survivalgames.opensg.module.profile;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.User;
import lombok.Getter;
import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.module.sidebar.Sidebar;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
@Getter
public class Profile {

    private final OpenSG plugin;
    private final UUID uuid;
    private final User user;

    private String name;
    private String timeZone;

    private final Sidebar sidebar;

    public Profile(Player player, OpenSG plugin) {
        this.plugin = plugin;
        this.uuid = player.getUniqueId();
        this.name = player.getName();
        this.user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        this.timeZone = plugin.getTimeService().getCachedTimeZone(this.uuid);
        this.sidebar = new Sidebar(this);
        plugin.getTimeService().retrieveTimeZoneAsync(player, tz -> this.timeZone = tz);
    }
}

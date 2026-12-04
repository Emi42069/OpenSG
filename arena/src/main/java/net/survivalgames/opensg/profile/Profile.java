package net.survivalgames.opensg.profile;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.User;
import lombok.Getter;
import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.design.sidebar.SidebarImpl;
import org.bukkit.entity.Player;

import java.util.UUID;

@Getter
public class Profile {

    private final SGPlugin plugin;
    private final UUID uuid;
    private final User user;
    private String name;
    private String timeZone;
    private final SidebarImpl sidebar;

    public Profile(Player player, SGPlugin plugin) {
        this.plugin = plugin;
        this.uuid = player.getUniqueId();
        this.name = player.getName();
        this.user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        this.timeZone = plugin.getTimeHandler().getCachedTimeZone(uuid); // default while async runs
        this.sidebar = new SidebarImpl(this);

        // kick off async tz fetch, update when ready
        plugin.getTimeHandler().retrieveTimeZoneAsync(player, tz -> this.timeZone = tz);
    }
}

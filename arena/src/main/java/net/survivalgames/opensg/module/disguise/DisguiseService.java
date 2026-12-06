package net.survivalgames.opensg.module.disguise;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo;
import net.kyori.adventure.text.Component;
import net.survivalgames.opensg.common.network.PublicAliases;
import net.survivalgames.opensg.module.disguise.listener.DisguiseListener;
import net.survivalgames.opensg.module.disguise.packet.DisguisePacketAdapter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class DisguiseService {

    private static final String CHANNEL = "CelestiaNick";
    private static final Map<UUID, DisguiseAlias> aliases = new ConcurrentHashMap<>();

    private final Map<UUID, Long> last = new HashMap<>();

    private final JavaPlugin plugin;

    private final String secret = System.getenv("ZENA_PROTOCOL_SECRET");

    public DisguiseService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public static String name(Player p) {
        DisguiseAlias a = aliases.get(p.getUniqueId());
        return a == null ? p.getName() : a.name;
    }

    public static boolean disguised(Player p) {
        return aliases.containsKey(p.getUniqueId());
    }

    public void register() {
        if (this.secret == null || this.secret.length() < 32) {
            return;
        }

        Bukkit.getMessenger().registerIncomingPluginChannel(this.plugin, PublicAliases.CHANNEL, (channel, p, data) -> PublicAliases.receive(data, this.secret));
        Bukkit.getPluginManager().registerEvents(new DisguiseListener(this), this.plugin);
        PacketEvents.getAPI().getEventManager().registerListener(new DisguisePacketAdapter(this), PacketListenerPriority.HIGH);
        Bukkit.getMessenger().registerIncomingPluginChannel(this.plugin, CHANNEL, (channel, p, data) -> this.handleMessage(p, data));
    }

    public void handleMessage(Player p, byte[] data) {
        try {
            if (data.length < 57 || data.length > 16000) {
                return;
            }

            byte[] body = Arrays.copyOf(data, data.length - 32);
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(this.secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            if (!MessageDigest.isEqual(mac.doFinal(body), Arrays.copyOfRange(data, body.length, data.length))) {
                return;
            }

            DataInputStream in = new DataInputStream(new ByteArrayInputStream(body));
            UUID id = new UUID(in.readLong(), in.readLong());
            long time = in.readLong();
            if (!id.equals(p.getUniqueId()) || Math.abs(System.currentTimeMillis() - time) > 10000 || time < this.last.getOrDefault(id, 0L)) {
                return;
            }

            DisguiseAlias a = in.readBoolean() ? new DisguiseAlias(in.readUTF(), in.readUTF(), in.readUTF()) : null;
            if (in.available() != 0 || (a != null && !a.name.matches("[A-Za-z0-9_]{3,16}"))) {
                return;
            }

            this.last.put(id, time);
            if (a == null) {
                aliases.remove(id);
            } else {
                aliases.put(id, a);
            }
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (!viewer.equals(p) && viewer.canSee(p)) {
                    viewer.hidePlayer(p);
                    viewer.showPlayer(p);
                }
            }
        } catch (Exception exception) {
            this.plugin.getLogger().warning("Disguise message rejected: " + exception.getClass().getSimpleName());
        }
    }

    public void handleQuit(PlayerQuitEvent event) {
        aliases.remove(event.getPlayer().getUniqueId());
        this.last.remove(event.getPlayer().getUniqueId());
    }

    public void handlePlayerInfo(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.PLAYER_INFO) {
            return;
        }

        WrapperPlayServerPlayerInfo packet = new WrapperPlayServerPlayerInfo(event);
        for (WrapperPlayServerPlayerInfo.PlayerData entry : packet.getPlayerDataList()) {
            UserProfile profile = entry.getUserProfile();

            if (profile == null) {
                continue;
            }

            DisguiseAlias a = aliases.get(profile.getUUID());
            if (a == null) {
                continue;
            }

            entry.setUserProfile(new UserProfile(profile.getUUID(), a.name, Collections.singletonList(new TextureProperty("textures", a.texture, a.signature))));
            entry.setDisplayName(Component.text(a.name));
            event.markForReEncode(true);
        }
    }
}

package net.survivalgames.opensg;
import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.*;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo;

/** Staging renderer: never mutates the authenticated server profile. */
public final class DisguiseRenderer implements Listener, PacketListener {
    private static final String CHANNEL = "CelestiaNick";
    private static final Map<UUID, Alias> aliases = new ConcurrentHashMap<>();
    private final Map<UUID,Long> last = new HashMap<>();
    private final JavaPlugin plugin;
    private final String secret = System.getenv("ZENA_PROTOCOL_SECRET");
    private static final class Alias {
        final String name, texture, signature;
        Alias(String n,String t,String s){name=n;texture=t;signature=s;}
    }
    public DisguiseRenderer(JavaPlugin plugin){this.plugin=plugin;}
    public static String name(Player p){Alias a=aliases.get(p.getUniqueId());return a==null?p.getName():a.name;}
    public static boolean disguised(Player p){return aliases.containsKey(p.getUniqueId());}
    public void register(){
        if(secret==null || secret.length()<32) return;
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin,network.settings.PublicAliases.CHANNEL,
                (channel,p,data)->network.settings.PublicAliases.receive(data,secret));
        Bukkit.getPluginManager().registerEvents(this,plugin);
        PacketEvents.getAPI().getEventManager().registerListener(this,PacketListenerPriority.HIGH);
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin,CHANNEL,(channel,p,data)->receive(p,data));
    }
    private void receive(Player p,byte[] data){
        try {
            if(data.length<57 || data.length>16000)return;
            byte[] body=Arrays.copyOf(data,data.length-32);
            Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            if(!java.security.MessageDigest.isEqual(mac.doFinal(body),Arrays.copyOfRange(data,body.length,data.length)))return;
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(body));
            UUID id=new UUID(in.readLong(),in.readLong());long time=in.readLong();
            if(!id.equals(p.getUniqueId()) || Math.abs(System.currentTimeMillis()-time)>10000 || time<last.getOrDefault(id,0L))return;
            Alias a=in.readBoolean()?new Alias(in.readUTF(),in.readUTF(),in.readUTF()):null;
            if(in.available()!=0 || (a!=null&&!a.name.matches("[A-Za-z0-9_]{3,16}")))return;
            last.put(id,time);
            if(a==null)aliases.remove(id);else aliases.put(id,a);
            // Refresh only viewers who could already see this player; preserve spectator visibility.
            for(Player viewer:Bukkit.getOnlinePlayers())if(!viewer.equals(p)&&viewer.canSee(p)){viewer.hidePlayer(p);viewer.showPlayer(p);}
        }catch(Exception ex){plugin.getLogger().warning("Disguise message rejected: "+ex.getClass().getSimpleName());}
    }
    @EventHandler public void quit(PlayerQuitEvent e){aliases.remove(e.getPlayer().getUniqueId());last.remove(e.getPlayer().getUniqueId());}
    @Override public void onPacketSend(PacketSendEvent event){
        if(event.getPacketType()!=PacketType.Play.Server.PLAYER_INFO)return;
        WrapperPlayServerPlayerInfo packet=new WrapperPlayServerPlayerInfo(event);
        for(WrapperPlayServerPlayerInfo.PlayerData entry:packet.getPlayerDataList()){
            UserProfile profile=entry.getUserProfile();
            if(profile==null)continue;
            Alias a=aliases.get(profile.getUUID());if(a==null)continue;
            entry.setUserProfile(new UserProfile(profile.getUUID(),a.name,Collections.singletonList(new TextureProperty("textures",a.texture,a.signature))));
            entry.setDisplayName(net.kyori.adventure.text.Component.text(a.name));
            event.markForReEncode(true);
        }
    }
}

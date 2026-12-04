package net.survivalgames.opensg;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import java.util.regex.Pattern;
public final class MentionSounds implements Listener, PluginMessageListener {
    private final JavaPlugin plugin;
    public MentionSounds(JavaPlugin plugin){this.plugin=plugin;}
    public void register(){plugin.getServer().getPluginManager().registerEvents(this,plugin);plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin,"CelestiaSound",this); }
    public void onPluginMessageReceived(String channel,Player player,byte[] data){if(channel.equals("CelestiaSound")&&data.length==1&&data[0]==1)play(player);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void chat(AsyncPlayerChatEvent event){
        String text=event.getMessage();
        for(Player p:event.getRecipients()){
            if(p.equals(event.getPlayer()))continue;
            if(Pattern.compile("(?i)(?<![a-z0-9_])"+Pattern.quote(p.getName())+"(?![a-z0-9_])").matcher(text).find())plugin.getServer().getScheduler().runTask(plugin,()->play(p));
        }
    }
    private void play(Player p){if(p.isOnline())p.playSound(p.getLocation(),Sound.ORB_PICKUP,0.8f,1.2f);}
}

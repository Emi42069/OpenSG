package net.survivalgames.opensg.module.chat.listener;

import net.survivalgames.opensg.module.chat.ChatService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class MentionListener implements Listener, PluginMessageListener {

    public static final String CHANNEL = "CelestiaSound";

    private final ChatService chatService;

    public MentionListener(ChatService chatService) {
        this.chatService = chatService;
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] data) {
        this.chatService.handlePluginMessage(channel, player, data);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        this.chatService.handleMention(event);
    }
}

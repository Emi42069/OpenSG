package net.survivalgames.opensg.module.chat.listener;

import net.survivalgames.opensg.module.chat.ChatService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class ChatFormatListener implements Listener {

    private final ChatService chatService;

    public ChatFormatListener(ChatService chatService) {
        this.chatService = chatService;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        this.chatService.handleFormat(event);
    }
}

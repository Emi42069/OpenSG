package net.survivalgames.opensg.chat;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.query.QueryOptions;
import net.luckperms.api.cacheddata.CachedMetaData;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/** Formats only local Bukkit chat. No database calls or repeating tasks. */
public final class LocalChatFormatter implements Listener {
    private final LuckPerms luckPerms;

    public LocalChatFormatter() {
        this.luckPerms = LuckPermsProvider.get();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (net.survivalgames.opensg.DisguiseRenderer.disguised(event.getPlayer())) { event.setFormat("§7" + net.survivalgames.opensg.DisguiseRenderer.name(event.getPlayer()) + "§7: §f%2$s"); return; }
        User user = luckPerms.getUserManager().getUser(event.getPlayer().getUniqueId());
        if (user == null) return; // Keep vanilla format if user is not cached

        QueryOptions context = luckPerms.getContextManager().getQueryOptions(user).orElse(QueryOptions.defaultContextualOptions());
        CachedMetaData meta = user.getCachedData().getMetaData(context);
        String prefix = meta.getPrefix();
        if (prefix == null) prefix = "";
        prefix = ChatColor.translateAlternateColorCodes('&', prefix);
        String color = "§" + network.ranks.RankStyle.color(network.ranks.RankStyle.visibleGroup(user, context), context);
        // Escape % because Bukkit chat uses String.format for the format string.
        prefix = prefix.replace("%", "%%");
        event.setFormat(prefix + color + "%1$s§7: §f%2$s");
    }
}

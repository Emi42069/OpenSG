package net.survivalgames.opensg.module.chat;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.model.user.User;
import net.luckperms.api.query.QueryOptions;
import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.RankStyle;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.module.disguise.DisguiseService;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.regex.Pattern;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class ChatService {

    private static final String SOUND_CHANNEL = "CelestiaSound";

    private final OpenSG plugin;
    private final LuckPerms luckPerms;

    public ChatService(OpenSG plugin) {
        this.plugin = plugin;
        this.luckPerms = LuckPermsProvider.get();
    }

    public void handleFormat(AsyncPlayerChatEvent event) {
        if (DisguiseService.disguised(event.getPlayer())) {
            event.setFormat(TextUtils.translate("&7" + DisguiseService.name(event.getPlayer()) + "&7: &f%2$s"));
            return;
        }

        User user = this.luckPerms.getUserManager().getUser(event.getPlayer().getUniqueId());
        if (user == null) {
            return;
        }

        QueryOptions context = this.luckPerms.getContextManager().getQueryOptions(user).orElse(QueryOptions.defaultContextualOptions());
        CachedMetaData meta = user.getCachedData().getMetaData(context);
        String prefix = meta.getPrefix();
        if (prefix == null) {
            prefix = "";
        }
        prefix = TextUtils.translate(prefix);
        String color = TextUtils.translate("&" + RankStyle.color(RankStyle.visibleGroup(user, context), context));
        prefix = prefix.replace("%", "%%");
        event.setFormat(TextUtils.translate(prefix + color + "%1$s&7: &f%2$s"));
    }

    public void handleMention(AsyncPlayerChatEvent event) {
        String text = event.getMessage();
        for (Player player : event.getRecipients()) {
            if (player.equals(event.getPlayer())) {
                continue;
            }

            if (Pattern.compile("(?i)(?<![a-z0-9_])" + Pattern.quote(player.getName()) + "(?![a-z0-9_])").matcher(text).find()) {
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> this.playMentionSound(player));
            }
        }
    }

    public void handlePluginMessage(String channel, Player player, byte[] data) {
        if (channel.equals(SOUND_CHANNEL) && data.length == 1 && data[0] == 1) {
            this.playMentionSound(player);
        }
    }

    private void playMentionSound(Player player) {
        if (player.isOnline()) {
            player.playSound(player.getLocation(), Sound.ORB_PICKUP, 0.8f, 1.2f);
        }
    }
}

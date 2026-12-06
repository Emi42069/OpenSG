package net.survivalgames.opensg.common;

import lombok.experimental.UtilityClass;
import org.bukkit.ChatColor;

/**
 * @author EthsMC
 * @since 11/12/2024
 */
@UtilityClass
public class TextUtils {

    public String translate(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    public Pair<String, String> splitLine(String line) {
        String translated = translate(line);
        String prefix = translated, suffix = "";

        if (translated.length() > 16) {
            int splitAt = translated.charAt(15) == ChatColor.COLOR_CHAR ? 15 : 16;

            prefix = translated.substring(0, splitAt);
            suffix = ChatColor.getLastColors(prefix) + translated.substring(splitAt);
            suffix = suffix.substring(0, Math.min(suffix.length(), 16));
        }

        return new Pair<>(translate(prefix), translate(suffix));
    }
}

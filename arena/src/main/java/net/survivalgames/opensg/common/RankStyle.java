package net.survivalgames.opensg.common;

import lombok.experimental.UtilityClass;
import net.luckperms.api.cacheddata.CachedMetaData;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.query.QueryOptions;

import java.util.Comparator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
@UtilityClass
public class RankStyle {

    private final Pattern COLOR = Pattern.compile("[&\u00A7]([0-9a-f])", Pattern.CASE_INSENSITIVE);
    public final Comparator<Group> ORDER = Comparator.comparingInt((Group g) -> g.getWeight().orElse(0)).reversed().thenComparing(Group::getName);

    public Group visibleGroup(User user, QueryOptions context) {
        return user.getInheritedGroups(context).stream().min(ORDER).orElse(null);
    }

    public String label(Group group) {
        String display = group.getDisplayName();
        return display == null ? group.getName().toUpperCase(Locale.ROOT) : display;
    }

    public char color(Group group, QueryOptions context) {
        if (group == null) {
            return '7';
        }

        CachedMetaData data = group.getCachedData().getMetaData(context);
        String code = data.getMetaValue("rank-color");
        if (code != null && code.matches("(?i)[&\u00A7]?[0-9a-f]")) {
            return Character.toLowerCase(code.charAt(code.length() - 1));
        }

        String prefix = data.getPrefix();
        Matcher match = COLOR.matcher(prefix == null ? "" : prefix);

        return match.find() ? Character.toLowerCase(match.group(1).charAt(0)) : '7';
    }
}

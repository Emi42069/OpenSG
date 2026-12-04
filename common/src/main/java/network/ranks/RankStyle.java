package network.ranks;

import java.util.Comparator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.query.QueryOptions;

public final class RankStyle {
    private static final Pattern COLOR = Pattern.compile("[&§]([0-9a-f])",Pattern.CASE_INSENSITIVE);
    public static final Comparator<Group> ORDER = Comparator.comparingInt((Group g) -> g.getWeight().orElse(0)).reversed().thenComparing(Group::getName);
    private RankStyle() {}
    public static Group visibleGroup(User user, QueryOptions context) {
        return user.getInheritedGroups(context).stream().min(ORDER).orElse(null);
    }
    public static String label(Group group) {
        String display = group.getDisplayName();
        return display == null ? group.getName().toUpperCase(Locale.ROOT) : display;
    }
    public static char color(Group group, QueryOptions context) {
        if (group == null) return '7';
        net.luckperms.api.cacheddata.CachedMetaData data = group.getCachedData().getMetaData(context);
        String code = data.getMetaValue("rank-color");
        if (code != null && code.matches("(?i)[&§]?[0-9a-f]")) return Character.toLowerCase(code.charAt(code.length()-1));
        String prefix = data.getPrefix();
        Matcher match = COLOR.matcher(prefix == null ? "" : prefix);
        return match.find() ? Character.toLowerCase(match.group(1).charAt(0)) : '7';
    }
}

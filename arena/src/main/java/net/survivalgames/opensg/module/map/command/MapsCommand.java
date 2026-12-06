package net.survivalgames.opensg.module.map.command;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.constants.PermissionNodes;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.map.SGMap;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class MapsCommand implements CommandExecutor {

    private final OpenSG plugin;

    public MapsCommand(OpenSG plugin) {
        this.plugin = plugin;
    }

    public boolean onCommand(CommandSender s, Command c, String label, String[] args) {
        if (!(s.hasPermission(PermissionNodes.ADMIN) || s.hasPermission(PermissionNodes.ADMIN_MAPS))) {
            return true;
        }

        if (args.length == 0 || args.length > 2) {
            s.sendMessage("/sgmaps scan | list | reload | prune | remove <id>");
            return true;
        }

        if (args[0].equalsIgnoreCase("list")) {
            for (SGMap m : this.plugin.getMapService().getAllMaps()) {
                s.sendMessage(TextUtils.translate("&f" + m.getId() + " &7| " + this.plugin.getMapService().status(m) + " | Spawns: " + m.getSpawnPoints().size() + " | " + m.getWorldName()));
            }

            return true;
        }

        if (this.plugin.getGameService().getGameState() != GameState.LOBBY || this.plugin.getMapEditorService().active()) {
            s.sendMessage(TextUtils.translate("&cOnly available in lobby, outside the editor."));
            return true;
        }

        try {
            if (args[0].equalsIgnoreCase("prune") && args.length == 1) {
                s.sendMessage(TextUtils.translate("&aRemoved " + this.plugin.getMapService().remove(null, true) + " missing registrations."));
                return true;
            }

            if (args[0].equalsIgnoreCase("remove") && args.length == 2) {
                s.sendMessage(TextUtils.translate("&aRemoved " + this.plugin.getMapService().remove(args[1], false) + " registrations."));
                return true;
            }

            if (args.length != 1 || (!args[0].equalsIgnoreCase("scan") && !args[0].equalsIgnoreCase("reload"))) {
                return false;
            }

            int n = this.plugin.getMapService().scan();
            this.plugin.getMapService().refreshPool();
            s.sendMessage(TextUtils.translate("&aImported " + n + " new maps; voting pool refreshed."));
        } catch (Exception exception) {
            s.sendMessage(TextUtils.translate("&cScan failed: " + exception.getMessage()));
            this.plugin.getLogger().warning(exception.toString());
        }

        return true;
    }
}

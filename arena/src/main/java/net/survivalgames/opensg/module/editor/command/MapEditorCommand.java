package net.survivalgames.opensg.module.editor.command;

import net.survivalgames.opensg.module.editor.MapEditorService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class MapEditorCommand implements CommandExecutor {

    private final MapEditorService mapEditorService;

    public MapEditorCommand(MapEditorService mapEditorService) {
        this.mapEditorService = mapEditorService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return this.mapEditorService.handleCommand(sender, command, label, args);
    }
}

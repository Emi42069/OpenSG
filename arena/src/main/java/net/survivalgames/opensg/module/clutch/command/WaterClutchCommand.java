package net.survivalgames.opensg.module.clutch.command;

import net.survivalgames.opensg.module.clutch.WaterClutchService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class WaterClutchCommand implements CommandExecutor {

    private final WaterClutchService waterClutchService;

    public WaterClutchCommand(WaterClutchService waterClutchService) {
        this.waterClutchService = waterClutchService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return this.waterClutchService.handleCommand(sender, command, label, args);
    }
}

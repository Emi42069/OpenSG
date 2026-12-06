package net.survivalgames.opensg.module.killeffect.command;

import net.survivalgames.opensg.module.killeffect.KillEffectService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class KillEffectCommand implements CommandExecutor {

    private final KillEffectService killEffectService;

    public KillEffectCommand(KillEffectService killEffectService) {
        this.killEffectService = killEffectService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return this.killEffectService.handleCommand(sender, command, label, args);
    }
}

package net.survivalgames.opensg.module.admin.command;

import net.survivalgames.opensg.module.admin.AdminService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class AdminCommand implements CommandExecutor {

    private final AdminService adminService;

    public AdminCommand(AdminService adminService) {
        this.adminService = adminService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return this.adminService.handleCommand(sender, command, label, args);
    }
}

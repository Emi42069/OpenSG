package net.survivalgames.opensg.module.lobby.command;

import net.survivalgames.opensg.module.lobby.LobbyService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class LobbyCommand implements CommandExecutor {

    private final LobbyService lobbyService;

    public LobbyCommand(LobbyService lobbyService) {
        this.lobbyService = lobbyService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return this.lobbyService.handleCommand(sender, command, label, args);
    }
}

package net.survivalgames.opensg.listener;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.listener.game.VoteListener;
import net.survivalgames.opensg.listener.game.FlintAndSteelListener;
import net.survivalgames.opensg.listener.player.*;
import org.bukkit.Bukkit;

import java.util.Arrays;

public class ListenerHandler {

    public ListenerHandler(SGPlugin plugin) {
        Arrays.asList(
                new PlayerJoinListener(plugin),
                new PlayerQuitListener(plugin),
                new KillDeathListener(plugin),
                new GhostProtection(plugin),
                new FlintAndSteelListener(),
                new VoteListener(plugin)
        ).forEach(listener -> Bukkit.getPluginManager().registerEvents(listener, plugin));
    }
}

package net.survivalgames.opensg.game.runnable;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.game.state.GameState;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;
import java.io.*;
import java.util.ArrayList;

public final class PostGameRunnable extends BukkitRunnable {
    private final SGPlugin plugin;
    private final GameHandler game;
    private int elapsed;
    private boolean transferring;
    public PostGameRunnable(SGPlugin plugin) {
        this.plugin = plugin;
        this.game = plugin.getGameHandler();
        game.getGameTimer().setTime(Math.max(3, plugin.getConfig().getInt("postgame-seconds", 10)));
    }
    @Override public void run() {
        if (transferring) {
            for (Player p : new ArrayList<>(Bukkit.getOnlinePlayers())) {
                p.kickPlayer("Game over. Please reconnect to the Hub.");
            }
            game.reinit();
            return;
        }
        Player winner = game.getWinnerId() == null ? null : Bukkit.getPlayer(game.getWinnerId());
        if (elapsed == 0) {
            plugin.getWaterClutch().offer();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.isDead()) p.spigot().respawn();
                boolean won = p.equals(winner);
                // Chat works on both 1.7 and 1.8, even with protocol translation at the proxy.
                if (won) p.sendMessage("§d§lVICTORY! §fYou won the Survival Games!");
                p.playSound(p.getLocation(), won ? Sound.LEVEL_UP : Sound.NOTE_PLING, 1F, 1F);
            }
        }
        if (plugin.getWaterClutch().busy()) {
            elapsed++;
            return;
        }
        if (winner != null && elapsed % 2 == 0) {
            Firework firework = (Firework) winner.getWorld().spawnEntity(winner.getLocation().add(0, 1, 0), EntityType.FIREWORK);
            FireworkMeta meta = firework.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).withColor(Color.YELLOW, Color.ORANGE).withFade(Color.WHITE).trail(true).flicker(true).build());
            meta.setPower(1); firework.setFireworkMeta(meta);
        }
        elapsed++;
        int remaining = game.getGameTimer().decrement();
        if (remaining > 0) {
            if (remaining == 5 || remaining <= 3)
                for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage("§7Returning to Hub in " + remaining + "s...");
            return;
        }
        plugin.getWaterClutch().closeEntries();
        transferring = true;
        for (Player p : new ArrayList<>(Bukkit.getOnlinePlayers())) {
            if(game.getSpectatorList().contains(p.getUniqueId())) net.survivalgames.opensg.listener.player.GhostProtection.enter(p);
            else net.survivalgames.opensg.listener.player.GhostProtection.reset(p);
            try {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                DataOutputStream out = new DataOutputStream(bytes);
                out.writeUTF("Connect");
                out.writeUTF(plugin.getConfig().getString("hub-server", "hub"));
                p.sendPluginMessage(plugin, "BungeeCord", bytes.toByteArray());
            } catch (IOException | RuntimeException e) { plugin.getLogger().warning("Hub transfer failed: " + e); }
        }
        // Allow the proxy five seconds to complete routing before removing stragglers.
        cancel();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (game.getGameState() != GameState.POSTGAME) return;
            run();
        }, 100L);
    }
}

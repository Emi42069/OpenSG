package net.survivalgames.opensg.module.game.task;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.module.game.GameService;
import net.survivalgames.opensg.module.game.enums.GameState;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Sound;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class PostGameTask extends BukkitRunnable {

    private final OpenSG plugin;
    private final GameService game;

    private int elapsed;
    private boolean transferring;

    public PostGameTask(OpenSG plugin) {
        this.plugin = plugin;
        this.game = plugin.getGameService();
        this.game.getGameTimer().setTime(Math.max(3, plugin.getConfig().getInt("postgame-seconds", 10)));
    }

    @Override
    public void run() {
        if (this.transferring) {
            for (Player p : new ArrayList<>(Bukkit.getOnlinePlayers())) {
                p.kickPlayer("Game over. Please reconnect to the Hub.");
            }

            this.game.reinit();
            return;
        }

        Player winner = this.game.getWinnerId() == null ? null : Bukkit.getPlayer(this.game.getWinnerId());
        if (this.elapsed == 0) {
            this.plugin.getWaterClutchService().offer();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.isDead()) {
                    p.spigot().respawn();
                }
                boolean won = p.equals(winner);
                if (won) {
                    p.sendMessage(TextUtils.translate("&d&lVICTORY! &fYou won the Survival Games!"));
                }
                p.playSound(p.getLocation(), won ? Sound.LEVEL_UP : Sound.NOTE_PLING, 1F, 1F);
            }
        }
        if (this.plugin.getWaterClutchService().busy()) {
            this.elapsed++;
            return;
        }

        if (winner != null && this.elapsed % 2 == 0) {
            Firework firework = (Firework)winner.getWorld().spawnEntity(winner.getLocation().add(0, 1, 0), EntityType.FIREWORK);
            FireworkMeta meta = firework.getFireworkMeta();

            meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).withColor(Color.YELLOW, Color.ORANGE).withFade(Color.WHITE).trail(true).flicker(true).build());
            meta.setPower(1);
            firework.setFireworkMeta(meta);
        }
        this.elapsed++;
        int remaining = this.game.getGameTimer().decrement();
        if (remaining > 0) {
            if (remaining == 5 || remaining <= 3) {
                for (Player p : Bukkit.getOnlinePlayers())
                    p.sendMessage(TextUtils.translate("&7Returning to Hub in " + remaining + "s..."));
            }
            return;
        }

        this.plugin.getWaterClutchService().closeEntries();
        this.transferring = true;
        for (Player p : new ArrayList<>(Bukkit.getOnlinePlayers())) {
            if (this.game.getSpectatorList().contains(p.getUniqueId())) {
                this.plugin.getSpectatorService().enter(p);
            } else {
                this.plugin.getSpectatorService().reset(p);
            }
            try {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                DataOutputStream out = new DataOutputStream(bytes);

                out.writeUTF("Connect");
                out.writeUTF(this.plugin.getConfig().getString("hub-server", "hub"));
                p.sendPluginMessage(this.plugin, "BungeeCord", bytes.toByteArray());
            } catch (IOException | RuntimeException exception) {
                this.plugin.getLogger().warning("Hub transfer failed: " + exception);
            }
        }

        cancel();
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (this.game.getGameState() != GameState.POSTGAME) {
                return;
            }

            run();
        }, 100L);
    }
}

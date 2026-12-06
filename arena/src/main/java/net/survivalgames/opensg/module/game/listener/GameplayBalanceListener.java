package net.survivalgames.opensg.module.game.listener;

import net.survivalgames.opensg.OpenSG;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerAchievementAwardedEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.event.weather.WeatherChangeEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class GameplayBalanceListener implements Listener {

    private final OpenSG plugin;

    public GameplayBalanceListener(OpenSG plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArmorWear(PlayerItemDamageEvent event) {
        this.plugin.getGameService().handleArmorWear(event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        this.plugin.getGameService().handleHunger(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAchievement(PlayerAchievementAwardedEvent event) {
        this.plugin.getGameService().handleAchievement(event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRain(WeatherChangeEvent event) {
        this.plugin.getGameService().handleRain(event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onThunder(ThunderChangeEvent event) {
        this.plugin.getGameService().handleThunder(event);
    }
}

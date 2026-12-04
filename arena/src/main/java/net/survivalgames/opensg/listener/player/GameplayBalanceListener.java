package net.survivalgames.opensg.listener.player;
import net.survivalgames.opensg.SGPlugin;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.event.player.PlayerAchievementAwardedEvent;
import java.util.Random;
public final class GameplayBalanceListener implements Listener {
    private final SGPlugin plugin;
    private final Random random=new Random();
    public GameplayBalanceListener(SGPlugin plugin){this.plugin=plugin;}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void armorWear(org.bukkit.event.player.PlayerItemDamageEvent e) {
        Player p=e.getPlayer();
        if (!plugin.getGameHandler().isCombat() || plugin.getGameHandler().isDmCountdown()
            || !plugin.getGameHandler().getPlayerList().contains(p.getUniqueId())
            || !p.getWorld().equals(plugin.getArenaWorldManager().getActive())) return;
        String type=e.getItem().getType().name();
        if (!(type.endsWith("_HELMET") || type.endsWith("_CHESTPLATE") || type.endsWith("_LEGGINGS") || type.endsWith("_BOOTS"))) return;
        double multiplier=plugin.getConfig().getDouble("armor-durability.damage-multiplier",0.5);
        if (!Double.isFinite(multiplier)) multiplier=0.5;
        double scaled=e.getDamage()*Math.max(0.0,Math.min(1.0,multiplier));
        int damage=(int)Math.floor(scaled);
        if (random.nextDouble()<scaled-damage) damage++;
        if (damage==0) e.setCancelled(true); else e.setDamage(damage);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void hunger(FoodLevelChangeEvent e){
        if(!(e.getEntity() instanceof Player) || !plugin.getGameHandler().isCombat())return;
        Player p=(Player)e.getEntity();
        if(plugin.getGameHandler().getSpectatorList().contains(p.getUniqueId()))return;
        if(e.getFoodLevel()<p.getFoodLevel() && random.nextBoolean())e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void achievement(PlayerAchievementAwardedEvent e){e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void rain(WeatherChangeEvent e){if(e.toWeatherState() && e.getWorld().equals(plugin.getArenaWorldManager().getActive()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void thunder(ThunderChangeEvent e){if(e.toThunderState() && e.getWorld().equals(plugin.getArenaWorldManager().getActive()))e.setCancelled(true);}
}

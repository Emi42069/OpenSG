package net.survivalgames.opensg.module.killeffect;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.ItemBuilder;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.constants.PermissionNodes;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class KillEffectService {

    private final OpenSG plugin;

    private final Map<UUID, String> preferences = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();

    private void load(Player p) {
        UUID id = p.getUniqueId();

        if (!this.pending.add(id)) {
            return;
        }

        String legacy = this.plugin.getConfig().getString("kill-effects." + id, "none");
        this.plugin.getStatsService().queueRating(() -> {
            try {
                String stored = this.plugin.getStatsService().getKillEffect(id);
                String effect = stored == null ? legacy : stored;

                if (!Arrays.asList(EFFECTS).contains(effect)) {
                    effect = "none";
                }
                if (stored == null && !effect.equals("none")) {
                    this.plugin.getStatsService().setKillEffect(id, effect);
                }
                String value = effect;
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    this.pending.remove(id);
                    Player current = Bukkit.getPlayer(id);
                    if (current != null) {
                        this.preferences.put(id, value);
                    }
                });
            } catch (SQLException exception) {
                this.plugin.getLogger().warning("Kill effect load failed: " + exception);
                Bukkit.getScheduler().runTask(this.plugin, () -> this.pending.remove(id));
            }
        });
    }

    public void handleJoin(PlayerJoinEvent e) {
        load(e.getPlayer());
    }

    public void handleQuit(PlayerQuitEvent e) {
        this.preferences.remove(e.getPlayer().getUniqueId());
    }

    private static final String TITLE = "Kill Effects";
    private static final String[] EFFECTS = {"none", "lightning", "flame", "smoke", "blood", "hearts", "explosion"};
    private static final Material[] ICONS = {Material.BARRIER, Material.GOLD_AXE, Material.BLAZE_POWDER, Material.COAL, Material.REDSTONE, Material.RED_ROSE, Material.TNT};

    public KillEffectService(OpenSG plugin) {
        this.plugin = plugin;
        for (Player p : Bukkit.getOnlinePlayers()) {
            load(p);
        }
    }

    private void select(Player p, String effect) {
        UUID id = p.getUniqueId();
        if (!this.pending.add(id)) {
            p.sendMessage(TextUtils.translate("&7Please wait."));
            return;
        }

        this.plugin.getStatsService().queueRating(() -> {
            try {
                this.plugin.getStatsService().setKillEffect(id, effect);
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    this.pending.remove(id);
                    Player current = Bukkit.getPlayer(id);
                    if (current != null) {
                        this.preferences.put(id, effect);
                        current.sendMessage(TextUtils.translate("&dKill effect: &f" + effect));
                    }
                });
            } catch (SQLException exception) {
                this.plugin.getLogger().warning("Kill effect save failed: " + exception);
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    this.pending.remove(id);
                    if (p.isOnline()) {
                        p.sendMessage(TextUtils.translate("&cCould not save kill effect."));
                    }
                });
            }
        });
    }

    public boolean handleCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }

        Player p = (Player)sender;
        if (!p.hasPermission(PermissionNodes.DONOR_KILL_EFFECTS)) {
            p.sendMessage(TextUtils.translate("&cThis is a Donor perk."));
            return true;
        }

        if (!this.preferences.containsKey(p.getUniqueId())) {
            load(p);
            p.sendMessage(TextUtils.translate("&7Loading preferences. Try again shortly."));
            return true;
        }

        if (args.length == 1 && Arrays.asList(EFFECTS).contains(args[0].toLowerCase(Locale.ROOT))) {
            select(p, args[0].toLowerCase(Locale.ROOT));
            return true;
        }

        Inventory inv = Bukkit.createInventory(null, 27, TITLE);
        for (int i = 0; i < EFFECTS.length; i++) {
            inv.setItem(10 + i, new ItemBuilder(ICONS[i])
                    .name("&d" + EFFECTS[i])
                    .lore("&7Left click to select", "&7Right click to preview", EFFECTS[i].equals(this.preferences.getOrDefault(p.getUniqueId(), "none")) ? "&aSelected" : "&8Not selected")
                    .build());
        }

        p.openInventory(inv);

        return true;
    }

    public void handleClick(InventoryClickEvent e) {
        if (!TITLE.equals(e.getView().getTitle())) {
            return;
        }

        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player)) {
            return;
        }

        Player p = (Player)e.getWhoClicked();
        int i = e.getRawSlot() - 10;
        if (i < 0 || i >= EFFECTS.length || !p.hasPermission(PermissionNodes.DONOR_KILL_EFFECTS)) {
            return;
        }

        p.closeInventory();
        if (e.isRightClick()) {
            render(EFFECTS[i], p.getLocation().add(0, 1, 0), p);
        } else {
            select(p, EFFECTS[i]);
        }
    }

    public void handleDrag(InventoryDragEvent e) {
        if (TITLE.equals(e.getView().getTitle())) {
            e.setCancelled(true);
        }
    }

    public void play(Player killer, Location loc) {
        if (killer.hasPermission(PermissionNodes.DONOR_KILL_EFFECTS)) {
            render(this.preferences.getOrDefault(killer.getUniqueId(), "none"), loc, null);
        }
    }

    private static void render(String effect, Location loc, Player preview) {
        if (effect.equals("none")) {
            return;
        }

        Effect particle;
        int data = 0;
        switch (effect) {
        case "lightning":
            if (preview == null) {
                loc.getWorld().strikeLightningEffect(loc);
            } else {
                preview.playSound(loc, Sound.AMBIENCE_THUNDER, 1, 1);
            }
            return;
        case "flame":
            particle = Effect.MOBSPAWNER_FLAMES;
            break;
        case "blood":
            particle = Effect.STEP_SOUND;
            data = Material.REDSTONE_BLOCK.getId();
            break;
        case "hearts":
            particle = Effect.HEART;
            break;
        case "explosion":
            particle = Effect.EXPLOSION_LARGE;
            break;
        default:
            particle = Effect.SMOKE;
            data = 4;
        }
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            Location at = loc.clone().add(Math.cos(a) * 0.65, 0.7, Math.sin(a) * 0.65);
            if (preview == null) {
                at.getWorld().playEffect(at, particle, data);
            } else {
                preview.playEffect(at, particle, data);
            }
        }
    }
}

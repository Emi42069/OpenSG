package net.survivalgames.opensg.module.stats.command;

import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.common.TextUtils;
import net.survivalgames.opensg.common.network.NetworkBrand;
import net.survivalgames.opensg.common.network.PublicAliases;
import net.survivalgames.opensg.constants.PermissionNodes;
import net.survivalgames.opensg.module.disguise.DisguiseService;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.stats.StatsService;
import net.survivalgames.opensg.module.stats.menu.StatsResetMenu;
import net.survivalgames.opensg.module.stats.model.PlayerStats;
import net.survivalgames.opensg.module.stats.repository.RatingStore;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class StatsCommand implements CommandExecutor, TabCompleter {

    private final OpenSG plugin;

    public StatsCommand(OpenSG plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        StatsService sh = this.plugin.getStatsService();

        if (args.length == 1 && (args[0].equalsIgnoreCase("reset") || args[0].equalsIgnoreCase("redeem"))) {
            if (!(sender instanceof Player)) {
                return true;
            }

            Player player = (Player)sender;
            if (!inLobby()) {
                sender.sendMessage("Only available in the lobby.");
                return true;
            }

            Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
                try {
                    int tokens = sh.getResetCredits(player.getUniqueId());
                    Bukkit.getScheduler().runTask(this.plugin, () -> {
                        if (player.isOnline() && inLobby()) {
                            StatsResetMenu.open(player, tokens);
                        }
                    });
                } catch (SQLException exception) {
                    Bukkit.getScheduler().runTask(this.plugin, () -> player.sendMessage("Stats database unavailable."));
                }
            });
            return true;
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("addtokens")) {
            if (!sender.hasPermission(PermissionNodes.STAFF_STATS_CREDITS)) {
                sender.sendMessage("No permission.");
                return true;
            }

            int amount;
            try {
                amount = Integer.parseInt(args[2]);
                if (amount < 1 || amount > 10000) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException exception) {
                sender.sendMessage("Amount must be 1-10000.");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage("Target must be online on this server.");
                return true;
            }

            sh.addResetCredits(target.getUniqueId(), amount, sender::sendMessage);
            return true;
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase("reset")) {
            if (!sender.hasPermission(PermissionNodes.STATS_RESET)) {
                sender.sendMessage(TextUtils.translate("&cNo permission."));
                return true;
            }

            String targetName = args[1];
            @SuppressWarnings("deprecation")
            OfflinePlayer op = Bukkit.getOfflinePlayer(targetName);
            UUID uuid = op.getUniqueId();
            if (sh.get(uuid) == null) {
                sh.load(uuid, targetName);
            }
            sh.reset(uuid);
            sender.sendMessage(TextUtils.translate("&eStats reset queued for &f" + targetName + "&e."));
            return true;
        }

        if (!sender.hasPermission(PermissionNodes.STATS_VIEW)) {
            sender.sendMessage(TextUtils.translate("&cNo permission."));
            return true;
        }

        String requested = args.length == 0 ? null : args[0];
        UUID local = null;
        if (requested == null) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Specify a player.");
                return true;
            }

            local = ((Player)sender).getUniqueId();
        } else {
            for (Player p : Bukkit.getOnlinePlayers())
                if (DisguiseService.name(p).equalsIgnoreCase(requested)) {
                    local = p.getUniqueId();
                    break;
                }
        }
        UUID known = local != null ? local : requested == null ? null
                                                               : PublicAliases.resolve(requested);
        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            try {
                UUID id = known != null ? known : sh.findId(requested);
                PlayerStats stats = id == null ? null : sh.read(id);
                Integer rating = stats == null ? null : new RatingStore(sh).get(id);

                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    if (stats == null) {
                        sender.sendMessage(TextUtils.translate("&7Player not found."));
                        return;
                    }

                    Player here = Bukkit.getPlayer(id);
                    String display = here == null ? PublicAliases.name(id, stats.getName()) : DisguiseService.name(here);
                    if (requested != null && !display.equalsIgnoreCase(requested)) {
                        sender.sendMessage(TextUtils.translate("&7Player not found."));
                        return;
                    }

                    sendStats(sender, stats, rating, display);
                });
            } catch (SQLException exception) {
                Bukkit.getScheduler().runTask(this.plugin, () -> sender.sendMessage(TextUtils.translate("&cStatistics temporarily unavailable.")));
            }
        });

        return true;
    }

    private boolean inLobby() {
        return this.plugin.getGameService().getGameState() == GameState.LOBBY;
    }

    private void sendStats(CommandSender sender, PlayerStats s, Integer rating, String display) {
        if (s == null) {
            sender.sendMessage(TextUtils.translate("&cStatistics temporarily unavailable."));
            return;
        }

        sender.sendMessage(TextUtils.translate("&d&l" + NetworkBrand.NAME + " &7— &f" + display + "'s Statistics"));
        sender.sendMessage(TextUtils.translate("&7Rating: &d" + (rating == null ? "Unavailable" : rating)));
        if (rating != null) {
            sender.sendMessage(TextUtils.translate("&7Division: &f" + division(rating)));
        }
        sender.sendMessage(TextUtils.translate("&8--- Global SG statistics ---"));
        sender.sendMessage(TextUtils.translate("&7Kills: &f" + s.getKills()));
        sender.sendMessage(TextUtils.translate("&7Deaths: &f" + s.getDeaths()));
        sender.sendMessage(TextUtils.translate("&7K/D: &f" + String.format(Locale.ROOT, "%.2f", s.getKDR())));
        sender.sendMessage(TextUtils.translate("&7Wins: &f" + s.getWins()));
        sender.sendMessage(TextUtils.translate("&7Games: &f" + s.getGamesPlayed()));
    }

    private String division(int r) {
        return r < 1400 ? "Bronze" : r < 1600 ? "Silver"
                : r < 1800                    ? "Gold"
                : r < 2000                    ? "Platinum"
                : r < 2200                    ? "Diamond"
                : r < 2400                    ? "Master"
                                              : "Sakura";
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(Arrays.asList("reset"));

            if (sender.hasPermission(PermissionNodes.STAFF_STATS_CREDITS)) {
                subs.add("addtokens");
            }
            Bukkit.getOnlinePlayers().stream().map(DisguiseService::name).forEach(subs::add);
            subs.addAll(PublicAliases.aliases());
            return subs.stream().distinct().filter(s -> s.regionMatches(true, 0, args[0], 0, args[0].length())).collect(Collectors.toList());
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(s -> s.startsWith(args[1])).collect(Collectors.toList());
        }

        return new ArrayList<>();
    }
}

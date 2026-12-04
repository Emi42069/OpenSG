package net.survivalgames.opensg.commands;

import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.stats.PlayerStats;
import net.survivalgames.opensg.stats.StatsHandler;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class SGStatsCommand implements CommandExecutor, TabCompleter, org.bukkit.event.Listener {

    private static final String PERM_RESET = "opensg.stats.reset";
    private static final String PERM_VIEW  = "opensg.stats.view";

    private final SGPlugin plugin;

    public SGStatsCommand(SGPlugin plugin) {
        this.plugin = plugin;
        plugin.getCommand("stats").setExecutor(this);
        plugin.getCommand("stats").setTabCompleter(this);
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        StatsHandler sh = plugin.getStatsHandler();

        if (args.length == 1 && (args[0].equalsIgnoreCase("reset") || args[0].equalsIgnoreCase("redeem"))) {
            if (!(sender instanceof Player)) return true;
            Player player = (Player) sender;
            if (!inLobby()) { sender.sendMessage("Only available in the lobby."); return true; }
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try { int tokens = sh.getResetCredits(player.getUniqueId());
                    Bukkit.getScheduler().runTask(plugin, () -> { if (player.isOnline() && inLobby()) openReset(player, tokens); });
                } catch (java.sql.SQLException e) { Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage("Stats database unavailable.")); }
            });
            return true;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("addtokens")) {
            if (!sender.hasPermission("celestia.staff.statscredits")) { sender.sendMessage("No permission."); return true; }
            int amount;
            try { amount = Integer.parseInt(args[2]); if (amount < 1 || amount > 10000) throw new NumberFormatException(); }
            catch (NumberFormatException e) { sender.sendMessage("Amount must be 1-10000."); return true; }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { sender.sendMessage("Target must be online on this server."); return true; }
            sh.addResetCredits(target.getUniqueId(), amount, sender::sendMessage);
            return true;
        }
        // /sgstats reset <player>
        if (args.length >= 2 && args[0].equalsIgnoreCase("reset")) {
            if (!sender.hasPermission(PERM_RESET)) {
                sender.sendMessage("§cNo permission.");
                return true;
            }
            String targetName = args[1];
            @SuppressWarnings("deprecation")
            OfflinePlayer op = Bukkit.getOfflinePlayer(targetName);
            UUID uuid = op.getUniqueId();

            // ensure loaded if offline
            if (sh.get(uuid) == null) {
                sh.load(uuid, targetName);
            }
            sh.reset(uuid);
            sender.sendMessage("§eStats reset queued for §f" + targetName + "§e.");
            return true;
        }

        // /sgstats [player]
        if (!sender.hasPermission(PERM_VIEW)) {
            sender.sendMessage("§cNo permission.");
            return true;
        }

        String requested=args.length==0 ? null : args[0];
        UUID local=null;
        if(requested==null){
            if(!(sender instanceof Player)){sender.sendMessage("Specify a player.");return true;}
            local=((Player)sender).getUniqueId();
        }else for(Player p:Bukkit.getOnlinePlayers())
            if(net.survivalgames.opensg.DisguiseRenderer.name(p).equalsIgnoreCase(requested)){local=p.getUniqueId();break;}
        final UUID known=local!=null?local:requested==null?null:network.settings.PublicAliases.resolve(requested);
        Bukkit.getScheduler().runTaskAsynchronously(plugin,()->{
            try{
                UUID id=known!=null?known:sh.findId(requested);
                PlayerStats stats=id==null?null:sh.read(id);
                Integer rating=stats==null?null:new net.survivalgames.opensg.stats.RatingStore(sh).get(id);
                Bukkit.getScheduler().runTask(plugin,()->{
                    if(stats==null){sender.sendMessage("§7Player not found.");return;}
                    Player here=Bukkit.getPlayer(id);
                    String display=here==null?network.settings.PublicAliases.name(id,stats.getName()):net.survivalgames.opensg.DisguiseRenderer.name(here);
                    if(requested!=null && !display.equalsIgnoreCase(requested)){sender.sendMessage("§7Player not found.");return;}
                    sendStats(sender,stats,rating,display);
                });
            }catch(java.sql.SQLException ex){Bukkit.getScheduler().runTask(plugin,()->sender.sendMessage("§cStatistics temporarily unavailable."));}
        });
        return true;
    }

    private boolean inLobby() { return plugin.getGameHandler().getGameState() == net.survivalgames.opensg.game.state.GameState.LOBBY; }
    private static class ResetMenu implements org.bukkit.inventory.InventoryHolder {
        private org.bukkit.inventory.Inventory inventory;
        private boolean used;
        public org.bukkit.inventory.Inventory getInventory() { return inventory; }
    }
    private void openReset(Player player, int tokens) {
        ResetMenu menu = new ResetMenu();
        menu.inventory = Bukkit.createInventory(menu, 27, "Confirm Stats Reset");
        menu.inventory.setItem(11, item(org.bukkit.Material.WOOL, (short)5, "§aConfirm Reset", "§7Consumes one token", "§cCannot be undone"));
        menu.inventory.setItem(13, item(org.bukkit.Material.PAPER, (short)0, "§fTokens: " + tokens, "§7After reset: " + Math.max(0, tokens-1), "§7ELO returns to 1400"));
        menu.inventory.setItem(15, item(org.bukkit.Material.WOOL, (short)14, "§cCancel"));
        player.openInventory(menu.inventory);
    }
    private org.bukkit.inventory.ItemStack item(org.bukkit.Material material, short data, String name, String... lore) {
        org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(material, 1, data);
        org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta(); meta.setDisplayName(name); meta.setLore(Arrays.asList(lore)); item.setItemMeta(meta); return item;
    }
    @org.bukkit.event.EventHandler
    public void onResetClick(org.bukkit.event.inventory.InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ResetMenu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked(); ResetMenu menu = (ResetMenu) event.getInventory().getHolder();
        if (event.getRawSlot() != 11 && event.getRawSlot() != 15) return;
        if (menu.used) return; menu.used = true;
        boolean confirm = event.getRawSlot() == 11;
        Bukkit.getScheduler().runTask(plugin, () -> { player.closeInventory(); if (confirm && player.isOnline() && inLobby()) plugin.getStatsHandler().redeemReset(player.getUniqueId(), player::sendMessage); });
    }
    @org.bukkit.event.EventHandler
    public void onResetDrag(org.bukkit.event.inventory.InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof ResetMenu) event.setCancelled(true);
    }

    private void sendStats(CommandSender sender, PlayerStats s, Integer rating,String display) {
        if (s == null) { sender.sendMessage("§cStatistics temporarily unavailable."); return; }
        sender.sendMessage("§d§l" + network.settings.NetworkBrand.NAME + " §7— §f" + display + "'s Statistics");
        sender.sendMessage("§7Rating: §d" + (rating == null ? "Unavailable" : rating));
        if (rating != null) sender.sendMessage("§7Division: §f" + division(rating));
        sender.sendMessage("§8--- Global SG statistics ---");
        sender.sendMessage("§7Kills: §f" + s.getKills());
        sender.sendMessage("§7Deaths: §f" + s.getDeaths());
        sender.sendMessage("§7K/D: §f" + String.format(java.util.Locale.ROOT, "%.2f", s.getKDR()));
        sender.sendMessage("§7Wins: §f" + s.getWins());
        sender.sendMessage("§7Games: §f" + s.getGamesPlayed());
    }
    private String division(int r) { return r<1400?"Bronze":r<1600?"Silver":r<1800?"Gold":r<2000?"Platinum":r<2200?"Diamond":r<2400?"Master":"Sakura"; }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(Arrays.asList("reset"));
            if (sender.hasPermission("celestia.staff.statscredits")) subs.add("addtokens");
            Bukkit.getOnlinePlayers().stream().map(net.survivalgames.opensg.DisguiseRenderer::name).forEach(subs::add);
            subs.addAll(network.settings.PublicAliases.aliases());
            return subs.stream().distinct().filter(s -> s.regionMatches(true,0,args[0],0,args[0].length())).collect(Collectors.toList());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(s -> s.startsWith(args[1]))
                    .collect(Collectors.toList());
        }
        return new ArrayList<>();
    }
}

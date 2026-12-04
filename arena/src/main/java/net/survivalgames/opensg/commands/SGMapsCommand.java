package net.survivalgames.opensg.commands;
import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.map.SGMap;
import net.survivalgames.opensg.game.state.GameState;
import org.bukkit.command.*;
public final class SGMapsCommand implements CommandExecutor {
 private final SGPlugin plugin;
 public SGMapsCommand(SGPlugin plugin){this.plugin=plugin;plugin.getCommand("sgmaps").setExecutor(this);}
 public boolean onCommand(CommandSender s, Command c,String label,String[] args){
  if(!(s.hasPermission("opensg.admin") || s.hasPermission("opensg.admin.maps"))) return true;
  if(args.length==0 || args.length>2){s.sendMessage("/sgmaps scan | list | reload | prune | remove <id>");return true;}
  if(args[0].equalsIgnoreCase("list")){for(SGMap m:plugin.getMapHandler().getAllMaps())s.sendMessage("§f"+m.getId()+" §7| "+plugin.getMapHandler().status(m)+" | Spawns: "+m.getSpawnPoints().size()+" | "+m.getWorldName());return true;}
  
  if(plugin.getGameHandler().getGameState()!=GameState.LOBBY||plugin.getMapEditor().active()){s.sendMessage("§cOnly available in lobby, outside the editor.");return true;}
  try {
   if(args[0].equalsIgnoreCase("prune") && args.length==1){s.sendMessage("§aRemoved "+plugin.getMapHandler().remove(null,true)+" missing registrations.");return true;}
   if(args[0].equalsIgnoreCase("remove") && args.length==2){s.sendMessage("§aRemoved "+plugin.getMapHandler().remove(args[1],false)+" registrations.");return true;}
   if(args.length!=1 || (!args[0].equalsIgnoreCase("scan")&&!args[0].equalsIgnoreCase("reload"))) return false;
   int n=plugin.getMapHandler().scan();plugin.getMapHandler().refreshPool();s.sendMessage("§aImported "+n+" new maps; voting pool refreshed.");}catch(Exception e){s.sendMessage("§cScan failed: "+e.getMessage());plugin.getLogger().warning(e.toString());}return true;
 }
}

package net.survivalgames.opensg.game.updater;
import net.survivalgames.opensg.SGPlugin;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.game.state.GameState;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import java.util.*;
public class SidebarUpdater implements IUpdater {
 public static void defaults(SGPlugin p) {
  p.getConfig().addDefault("scoreboard.enabled", true);
  p.getConfig().addDefault("scoreboard.title", "&d&lSURVIVAL GAMES");
  for(String state: Arrays.asList("lobby","pregame","livegame","predeathmatch","deathmatch","postgame","spectator")) {
   List<String> lines=new ArrayList<>();
   if(state.equals("postgame")) {lines.add("&7Winner: &f%winner%");lines.add("&7Hub: &f%timer%");}
   else {lines.add("&7Map: &f%map%");lines.add("&7%timer_label%: &f%timer%");lines.add(state.equals("lobby")?"&7Players: &f%alive%/%max_players%":"&7Alive: &f%alive%");lines.add("");lines.add("&7Kills: &f%kills%");lines.add("&7Rating: &d%rating%");}
   lines.add("");lines.add("&7Online: &f%online%");lines.add("&7Ping: %ping_color%%ping%ms");lines.add("&7Survival Games");
   p.getConfig().addDefault("scoreboard."+state,lines);
  }
 }
 public void update(SGPlugin p) {
  GameHandler g=p.getGameHandler(); GameState state=g.getGameState();
  if(p.getProfileHandler().getProfileMap().isEmpty())return;
  Map<String,List<String>> templates=new HashMap<>();
  String title=ChatColor.translateAlternateColorCodes('&',p.getConfig().getString("scoreboard.title","&d&lSURVIVAL GAMES"));
  p.getProfileHandler().getProfileMap().values().forEach(profile->{
   if(!p.getConfig().getBoolean("scoreboard.enabled",true)){profile.getSidebar().setTitle("");profile.getSidebar().setLines(new ArrayList<>());return;}
   String key=state.name().toLowerCase(Locale.ROOT);
   if((state==GameState.LIVEGAME||state==GameState.PREDEATHMATCH||state==GameState.DEATHMATCH)&&!g.getPlayerList().contains(profile.getUuid()))key="spectator";
   String timer=g.getGameTimer().toString(),label="Starting";
   if(state==GameState.LIVEGAME){int grace=p.getAdminPanel().getGraceRemainingSeconds();label=grace>0?"Grace":"Deathmatch";if(grace>0)timer=String.format("%d:%02d",grace/60,grace%60);}
   if(state==GameState.PREDEATHMATCH)label="DM starts";
   if(state==GameState.DEATHMATCH){label=g.isDmCountdown()?"DM starts":"DM zone";if(!g.isDmCountdown()&&g.getGameTimer().getCurrentTime()<=0)timer="Overtime";}
   if(state==GameState.POSTGAME){label="Hub";if(p.getWaterClutch().busy())timer="MLG";}
   int ping=network.settings.PlayerPing.read(Bukkit.getPlayer(profile.getUuid()));
   Map<String,String> v=new LinkedHashMap<>();v.put("%timer%",timer);v.put("%timer_label%",label);v.put("%alive%",""+g.getPlayerList().size());v.put("%max_players%",""+g.getGameSettings().getMaximumPlayers());v.put("%kills%",""+g.matchKillCount(profile.getUuid()));v.put("%rating%",""+g.matchRating(profile.getUuid()));v.put("%online%",""+Bukkit.getOnlinePlayers().size());v.put("%ping%",ping<0?"?":""+ping);v.put("%ping_color%",ping<0?"&7":ping<60?"&a":ping<=120?"&e":"&c");v.put("%player%",profile.getName());v.put("%winner%",g.getWinnerName()==null?"None":g.getWinnerName());v.put("%map%",p.getMapHandler().getSelectedMap()==null?"Unknown":p.getMapHandler().getSelectedMap().getDisplayName());
   List<String> lines=new ArrayList<>();for(String line:templates.computeIfAbsent(key,k->p.getConfig().getStringList("scoreboard."+k))){if(lines.size()>=15)break;for(Map.Entry<String,String> e:v.entrySet())line=line.replace(e.getKey(),e.getValue());lines.add(ChatColor.translateAlternateColorCodes('&',line));}
   profile.getSidebar().setTitle(title);profile.getSidebar().setLines(lines);
  });
 }
}

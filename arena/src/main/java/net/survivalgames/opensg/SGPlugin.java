package net.survivalgames.opensg;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import lombok.Getter;
import net.survivalgames.opensg.commands.SGStatsCommand;
import net.survivalgames.opensg.game.GameHandler;
import net.survivalgames.opensg.lang.LanguageHandler;
import net.survivalgames.opensg.listener.ListenerHandler;
import net.survivalgames.opensg.map.MapHandler;
import net.survivalgames.opensg.packet.PacketHandler;
import net.survivalgames.opensg.profile.ProfileHandler;
import net.survivalgames.opensg.stats.StatsHandler;
import net.survivalgames.opensg.time.TimeHandler;
import net.survivalgames.opensg.vote.VoteManager;
import org.bukkit.plugin.java.JavaPlugin;

@Getter
public class SGPlugin extends JavaPlugin {

    private net.survivalgames.opensg.game.WaterClutch waterClutch;
    private GameHandler gameHandler;
    private net.survivalgames.opensg.editor.MapEditor mapEditor;
    public net.survivalgames.opensg.editor.MapEditor getMapEditor() { return mapEditor; }
    private net.survivalgames.opensg.loot.LootHandler lootHandler;
    private net.survivalgames.opensg.listener.game.LobbyProtection lobbyProtection;
    private net.survivalgames.opensg.admin.AdminPanel adminPanel;
    private LanguageHandler languageHandler;
    private ListenerHandler listenerHandler;
    private ProfileHandler profileHandler;
    private TimeHandler timeHandler;
    private StatsHandler statsHandler;
    private MapHandler mapHandler;
    private net.survivalgames.opensg.map.ArenaWorldManager arenaWorldManager;
    private VoteManager voteManager;

    @Override
    public void onLoad() {
        PacketEvents.setAPI(SpigotPacketEventsBuilder.build(this));
        PacketEvents.getAPI().load();
    }

    @Override
    public void onEnable() {
        getServer().getMessenger().registerIncomingPluginChannel(this,network.settings.RecentPing.CHANNEL,
            (channel,player,data)->network.settings.PlayerPing.receive(player,player.getUniqueId(),data));
        new MentionSounds(this).register();
        PacketEvents.getAPI().getEventManager().registerListener(
                new PacketHandler(), PacketListenerPriority.NORMAL);
        PacketEvents.getAPI().init();
        new DisguiseRenderer(this).register();

        getConfig().addDefault("ranked.enabled", true);
        getConfig().addDefault("ranked.min-players", 4);
        getConfig().addDefault("ranked.path", "../zena-ratings");
        getConfig().addDefault("hub-server", "hub");
        getConfig().addDefault("postgame-seconds", 10);
        getConfig().addDefault("armor-durability.damage-multiplier", 0.5);
        net.survivalgames.opensg.game.updater.SidebarUpdater.defaults(this);
        getConfig().options().copyDefaults(true);
        saveConfig();
        getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");
        languageHandler = new LanguageHandler(this);
        profileHandler  = new ProfileHandler(this);
        timeHandler     = new TimeHandler(this);
        try { statsHandler = new StatsHandler(this); }
        catch (RuntimeException ex) { getLogger().severe("Cannot initialize shared stats: " + ex); getServer().getPluginManager().disablePlugin(this); return; }
        adminPanel      = new net.survivalgames.opensg.admin.AdminPanel(this);
        net.survivalgames.opensg.listener.game.MobProtection mobProtection = new net.survivalgames.opensg.listener.game.MobProtection();
        getServer().getPluginManager().registerEvents(mobProtection, this);
        for (org.bukkit.World world : getServer().getWorlds()) mobProtection.configure(world);
        arenaWorldManager = new net.survivalgames.opensg.map.ArenaWorldManager(this);
        mapHandler      = new MapHandler(this);
        voteManager     = new VoteManager(this);
        listenerHandler = new ListenerHandler(this);
        getServer().getPluginManager().registerEvents(new net.survivalgames.opensg.chat.LocalChatFormatter(), this);
        gameHandler     = new GameHandler(this);

        new SGStatsCommand(this);
        getCommand("killeffects").setExecutor(new net.survivalgames.opensg.commands.KillEffects(this));
        new net.survivalgames.opensg.commands.SGMapsCommand(this);

        mapEditor = new net.survivalgames.opensg.editor.MapEditor(this);
        lootHandler = new net.survivalgames.opensg.loot.LootHandler(this);
        getServer().getPluginManager().registerEvents(mapEditor,this);
        getServer().getPluginManager().registerEvents(lootHandler,this);
        getServer().getPluginManager().registerEvents(new net.survivalgames.opensg.listener.player.GameplayBalanceListener(this),this);
        waterClutch = new net.survivalgames.opensg.game.WaterClutch(this);
        gameHandler.init();
        lobbyProtection = new net.survivalgames.opensg.listener.game.LobbyProtection(this);
        getServer().getPluginManager().registerEvents(lobbyProtection, this);
    }

    // Local chat formatting; LuckPerms data is already cached.
    @Override
    public void onDisable() {
        if (lobbyProtection != null) lobbyProtection.clearLobbyModes();
        if (mapEditor != null) mapEditor.close();
        if (arenaWorldManager != null && arenaWorldManager.getActive()!=null) {
            for(org.bukkit.entity.Player p : new java.util.ArrayList<>(arenaWorldManager.getActive().getPlayers())) lobbyProtection.returnToLobby(p);
            arenaWorldManager.release();
        }
        if (statsHandler != null) statsHandler.shutdown();
        PacketEvents.getAPI().terminate();
    }
}

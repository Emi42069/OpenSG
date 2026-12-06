package net.survivalgames.opensg;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import lombok.Getter;
import net.survivalgames.opensg.common.network.PlayerPing;
import net.survivalgames.opensg.common.network.RecentPing;
import net.survivalgames.opensg.module.admin.AdminService;
import net.survivalgames.opensg.module.admin.command.AdminCommand;
import net.survivalgames.opensg.module.admin.listener.AdminListener;
import net.survivalgames.opensg.module.chat.ChatService;
import net.survivalgames.opensg.module.chat.listener.ChatFormatListener;
import net.survivalgames.opensg.module.chat.listener.MentionListener;
import net.survivalgames.opensg.module.chat.packet.PingPacketAdapter;
import net.survivalgames.opensg.module.clutch.WaterClutchService;
import net.survivalgames.opensg.module.clutch.command.WaterClutchCommand;
import net.survivalgames.opensg.module.clutch.listener.WaterClutchListener;
import net.survivalgames.opensg.module.disguise.DisguiseService;
import net.survivalgames.opensg.module.editor.MapEditorService;
import net.survivalgames.opensg.module.editor.command.MapEditorCommand;
import net.survivalgames.opensg.module.editor.listener.MapEditorListener;
import net.survivalgames.opensg.module.game.GameService;
import net.survivalgames.opensg.module.game.listener.GameplayBalanceListener;
import net.survivalgames.opensg.module.game.listener.KillDeathListener;
import net.survivalgames.opensg.module.game.updater.SidebarUpdater;
import net.survivalgames.opensg.module.killeffect.KillEffectService;
import net.survivalgames.opensg.module.killeffect.command.KillEffectCommand;
import net.survivalgames.opensg.module.killeffect.listener.KillEffectListener;
import net.survivalgames.opensg.module.language.LanguageService;
import net.survivalgames.opensg.module.lobby.LobbyService;
import net.survivalgames.opensg.module.lobby.command.LobbyCommand;
import net.survivalgames.opensg.module.lobby.listener.LobbyListener;
import net.survivalgames.opensg.module.loot.LootService;
import net.survivalgames.opensg.module.loot.listener.FlintAndSteelListener;
import net.survivalgames.opensg.module.loot.listener.LootListener;
import net.survivalgames.opensg.module.map.MapService;
import net.survivalgames.opensg.module.map.command.MapsCommand;
import net.survivalgames.opensg.module.profile.ProfileService;
import net.survivalgames.opensg.module.profile.listener.PlayerJoinListener;
import net.survivalgames.opensg.module.profile.listener.PlayerQuitListener;
import net.survivalgames.opensg.module.spectator.SpectatorService;
import net.survivalgames.opensg.module.spectator.listener.GhostProtectionListener;
import net.survivalgames.opensg.module.stats.StatsService;
import net.survivalgames.opensg.module.stats.command.StatsCommand;
import net.survivalgames.opensg.module.stats.listener.StatsResetListener;
import net.survivalgames.opensg.module.time.TimeService;
import net.survivalgames.opensg.module.vote.VoteService;
import net.survivalgames.opensg.module.vote.listener.VoteListener;
import net.survivalgames.opensg.module.world.ArenaWorldService;
import net.survivalgames.opensg.module.world.MobProtectionService;
import net.survivalgames.opensg.module.world.listener.MobProtectionListener;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;

/**
 * @author EthsMC
 * @since 11/12/2024
 */
@Getter
public class OpenSG extends JavaPlugin {

    private WaterClutchService waterClutchService;
    private GameService gameService;
    private MapEditorService mapEditorService;
    private LootService lootService;
    private LobbyService lobbyService;
    private AdminService adminService;
    private ChatService chatService;
    private DisguiseService disguiseService;
    private LanguageService languageService;
    private ProfileService profileService;
    private TimeService timeService;
    private StatsService statsService;
    private MapService mapService;
    private ArenaWorldService arenaWorldService;
    private VoteService voteService;
    private KillEffectService killEffectService;
    private SpectatorService spectatorService;
    private MobProtectionService mobProtectionService;

    @Override
    public void onLoad() {
        PacketEvents.setAPI(SpigotPacketEventsBuilder.build(this));
        PacketEvents.getAPI().load();
    }

    @Override
    public void onEnable() {
        getServer().getMessenger().registerIncomingPluginChannel(this, RecentPing.CHANNEL, (channel, player, data) -> PlayerPing.receive(player, player.getUniqueId(), data));
        this.chatService = new ChatService(this);
        MentionListener mentionListener = new MentionListener(this.chatService);
        getServer().getPluginManager().registerEvents(mentionListener, this);
        getServer().getMessenger().registerIncomingPluginChannel(this, MentionListener.CHANNEL, mentionListener);
        PacketEvents.getAPI().getEventManager().registerListener(new PingPacketAdapter(), PacketListenerPriority.NORMAL);
        PacketEvents.getAPI().init();

        this.disguiseService = new DisguiseService(this);
        this.disguiseService.register();

        getConfig().addDefault("ranked.enabled", true);
        getConfig().addDefault("ranked.min-players", 4);
        getConfig().addDefault("ranked.path", "../zena-ratings");
        getConfig().addDefault("hub-server", "hub");
        getConfig().addDefault("postgame-seconds", 10);
        getConfig().addDefault("armor-durability.damage-multiplier", 0.5);
        SidebarUpdater.defaults(this);
        getConfig().options().copyDefaults(true);
        saveConfig();

        getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");

        this.languageService = new LanguageService(this);
        this.profileService = new ProfileService(this);
        this.timeService = new TimeService(this);
        try {
            this.statsService = new StatsService(this);
        } catch (RuntimeException exception) {
            getLogger().severe("Cannot initialize shared stats: " + exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.adminService = new AdminService(this);
        getServer().getPluginManager().registerEvents(new AdminListener(this.adminService), this);
        getCommand("sgadmin").setExecutor(new AdminCommand(this.adminService));

        this.mobProtectionService = new MobProtectionService();
        getServer().getPluginManager().registerEvents(new MobProtectionListener(this.mobProtectionService), this);
        for (World world : getServer().getWorlds()) {
            this.mobProtectionService.configure(world);
        }

        this.arenaWorldService = new ArenaWorldService(this);
        this.mapService = new MapService(this);
        this.voteService = new VoteService(this);
        getServer().getPluginManager().registerEvents(new PlayerJoinListener(this.profileService), this);
        getServer().getPluginManager().registerEvents(new PlayerQuitListener(this.profileService), this);
        getServer().getPluginManager().registerEvents(new KillDeathListener(this), this);
        getServer().getPluginManager().registerEvents(new FlintAndSteelListener(), this);
        getServer().getPluginManager().registerEvents(new VoteListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatFormatListener(this.chatService), this);

        this.spectatorService = new SpectatorService(this);
        getServer().getPluginManager().registerEvents(new GhostProtectionListener(this.spectatorService), this);

        this.gameService = new GameService(this);
        StatsCommand statsCommand = new StatsCommand(this);
        getCommand("stats").setExecutor(statsCommand);
        getCommand("stats").setTabCompleter(statsCommand);
        getServer().getPluginManager().registerEvents(new StatsResetListener(this.statsService), this);

        this.killEffectService = new KillEffectService(this);
        getServer().getPluginManager().registerEvents(new KillEffectListener(this.killEffectService), this);
        getCommand("killeffects").setExecutor(new KillEffectCommand(this.killEffectService));

        MapsCommand mapsCommand = new MapsCommand(this);
        getCommand("sgmaps").setExecutor(mapsCommand);

        this.mapEditorService = new MapEditorService(this);
        this.lootService = new LootService(this);
        getServer().getPluginManager().registerEvents(new MapEditorListener(this.mapEditorService), this);
        getCommand("sgedit").setExecutor(new MapEditorCommand(this.mapEditorService));
        getServer().getPluginManager().registerEvents(new LootListener(this.lootService), this);
        getServer().getPluginManager().registerEvents(new GameplayBalanceListener(this), this);

        this.waterClutchService = new WaterClutchService(this);
        getServer().getPluginManager().registerEvents(new WaterClutchListener(this.waterClutchService), this);
        getCommand("mlg").setExecutor(new WaterClutchCommand(this.waterClutchService));

        this.gameService.init();
        this.lobbyService = new LobbyService(this);
        getServer().getPluginManager().registerEvents(new LobbyListener(this.lobbyService), this);
        LobbyCommand lobbyCommand = new LobbyCommand(this.lobbyService);
        getCommand("sgsetspawn").setExecutor(lobbyCommand);
        getCommand("build").setExecutor(lobbyCommand);
        getCommand("fly").setExecutor(lobbyCommand);
    }

    @Override
    public void onDisable() {
        if (this.lobbyService != null) {
            this.lobbyService.clearLobbyModes();
        }
        if (this.mapEditorService != null) {
            this.mapEditorService.close();
        }
        if (this.arenaWorldService != null && this.arenaWorldService.getActive() != null) {
            for (Player player : new ArrayList<>(this.arenaWorldService.getActive().getPlayers())) {
                this.lobbyService.returnToLobby(player);
            }

            this.arenaWorldService.release();
        }
        if (this.statsService != null) {
            this.statsService.shutdown();
        }
        PacketEvents.getAPI().terminate();
    }
}

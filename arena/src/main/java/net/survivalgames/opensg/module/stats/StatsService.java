package net.survivalgames.opensg.module.stats;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import net.survivalgames.opensg.OpenSG;
import net.survivalgames.opensg.module.game.enums.GameState;
import net.survivalgames.opensg.module.stats.menu.StatsResetMenu;
import net.survivalgames.opensg.module.stats.model.PlayerStats;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class StatsService {

    private final OpenSG plugin;
    private final HikariDataSource pool;

    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> new Thread(r, "OpenSG-stats-writer"));
    private final ConcurrentHashMap<UUID, PlayerStats> cache = new ConcurrentHashMap<>();

    public StatsService(OpenSG plugin) {
        this.plugin = plugin;
        String host = plugin.getConfig().getString("stats-db.host", "localhost");
        int port = plugin.getConfig().getInt("stats-db.port", 3306);
        String database = plugin.getConfig().getString("stats-db.database", "opensg");
        if (!host.matches("[a-zA-Z0-9.\\-]+") || !database.matches("[a-zA-Z0-9_]+")) {
            throw new IllegalStateException("Invalid stats-db host or database");
        }

        String url = "jdbc:mariadb://" + host + ":" + port + "/" + database;
        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(url);
        hc.setDriverClassName("Driver");
        hc.setUsername(plugin.getConfig().getString("stats-db.username", "opensg"));
        hc.setPassword(plugin.getConfig().getString("stats-db.password", ""));
        hc.setMaximumPoolSize(2);
        hc.setMinimumIdle(1);
        hc.setConnectionTimeout(2000);
        hc.setValidationTimeout(1000);
        hc.setPoolName("OpenSG-Stats");
        this.pool = new HikariDataSource(hc);
        try (Connection c = connection();
                Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS sg_player_stats (uuid CHAR(36) PRIMARY KEY, name VARCHAR(32) NOT NULL, kills INT NOT NULL DEFAULT 0, deaths INT NOT NULL DEFAULT 0, wins INT NOT NULL DEFAULT 0, games_played INT NOT NULL DEFAULT 0, elo INT NOT NULL DEFAULT 1400, ranked TINYINT NOT NULL DEFAULT 0)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS sg_reset_credits (uuid CHAR(36) PRIMARY KEY, credits INT NOT NULL DEFAULT 0)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS sg_kill_effects (uuid CHAR(36) PRIMARY KEY, effect VARCHAR(32) NOT NULL)");
            try (ResultSet check = st.executeQuery("SELECT elo,ranked FROM sg_player_stats LIMIT 0")) {
            }
        } catch (SQLException exception) {
            this.pool.close();
            throw new IllegalStateException("Global stats DB unavailable; refusing to start to avoid split stats", exception);
        }
        new BukkitRunnable() {
            public void run() {
                refreshTop();
            }
        }.runTaskTimerAsynchronously(plugin, 20L, 20L * 30);
    }

    public Connection connection() throws SQLException {
        return this.pool.getConnection();
    }

    public String getKillEffect(UUID id) throws SQLException {
        try (Connection c = connection();
                PreparedStatement p = c.prepareStatement("SELECT effect FROM sg_kill_effects WHERE uuid=?")) {
            p.setString(1, id.toString());
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? r.getString(1) : null;
            }
        }
    }

    public void setKillEffect(UUID id, String effect) throws SQLException {
        try (Connection c = connection();
                PreparedStatement p = c.prepareStatement("INSERT INTO sg_kill_effects(uuid,effect) VALUES(?,?) ON DUPLICATE KEY UPDATE effect=VALUES(effect)")) {
            p.setString(1, id.toString());
            p.setString(2, effect);
            p.executeUpdate();
        }
    }

    private PlayerStats fromRow(ResultSet rs) throws SQLException {
        PlayerStats s = new PlayerStats(rs.getString("name"));

        s.setKills(rs.getInt("kills"));
        s.setDeaths(rs.getInt("deaths"));
        s.setWins(rs.getInt("wins"));
        s.setGamesPlayed(rs.getInt("games_played"));

        return s;
    }

    public PlayerStats load(UUID uuid, String name) {
        PlayerStats cached = this.cache.get(uuid);

        if (cached != null) {
            return cached;
        }

        try (Connection c = connection()) {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO sg_player_stats(uuid,name) VALUES(?,?) ON DUPLICATE KEY UPDATE name=VALUES(name)")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, name);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT * FROM sg_player_stats WHERE uuid=?")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        PlayerStats result = fromRow(rs);
                        PlayerStats old = this.cache.putIfAbsent(uuid, result);
                        return old == null ? result : old;
                    }
                }
            }
        } catch (SQLException exception) {
            this.plugin.getLogger().severe("Stats load failed for " + uuid + ": " + exception);
        }

        return null;
    }

    public UUID findId(String name) throws SQLException {
        try (Connection c = connection();
                PreparedStatement ps = c.prepareStatement("SELECT uuid FROM sg_player_stats WHERE name=? LIMIT 2")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }

                UUID id = UUID.fromString(rs.getString(1));
                return rs.next() ? null : id;
            }
        }
    }

    public PlayerStats read(UUID id) throws SQLException {
        try (Connection c = connection();
                PreparedStatement ps = c.prepareStatement("SELECT * FROM sg_player_stats WHERE uuid=?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? fromRow(rs) : null;
            }
        }
    }

    public PlayerStats get(UUID uuid) {
        return this.cache.get(uuid);
    }

    private void increment(UUID uuid, String column) {
        try {
            this.writer.execute(() -> {
                try (Connection c = connection();
                        PreparedStatement ps = c.prepareStatement("UPDATE sg_player_stats SET " + column + "=" + column + "+1 WHERE uuid=?")) {
                    ps.setString(1, uuid.toString());
                    if (ps.executeUpdate() != 1) {
                        this.plugin.getLogger().severe("Missing stats row for " + uuid);
                        return;
                    }

                    PlayerStats s = this.cache.get(uuid);
                    if (s != null) {
                        synchronized (s) {
                            switch (column) {
                            case "kills":
                                s.setKills(s.getKills() + 1);
                                break;
                            case "deaths":
                                s.setDeaths(s.getDeaths() + 1);
                                break;
                            case "wins":
                                s.setWins(s.getWins() + 1);
                                break;
                            case "games_played":
                                s.setGamesPlayed(s.getGamesPlayed() + 1);
                                break;
                            }
                        }
                    }
                } catch (SQLException exception) {
                    this.plugin.getLogger().severe("Stats increment failed for " + uuid + ": " + exception);
                }
            });
        } catch (RejectedExecutionException exception) {
            this.plugin.getLogger().severe("Stats increment rejected: " + uuid + " " + column);
        }
    }

    public void addKill(UUID uuid) {
        increment(uuid, "kills");
    }

    public void addDeath(UUID uuid) {
        increment(uuid, "deaths");
    }

    public void addWin(UUID uuid) {
        increment(uuid, "wins");
    }

    public void addGamePlayed(UUID uuid) {
        increment(uuid, "games_played");
    }

    public void reset(UUID uuid) {
        try {
            this.writer.execute(() -> {
                try (Connection c = connection();
                        PreparedStatement ps = c.prepareStatement("UPDATE sg_player_stats SET kills=0,deaths=0,wins=0,games_played=0,elo=1400,ranked=0 WHERE uuid=?")) {
                    ps.setString(1, uuid.toString());
                    ps.executeUpdate();
                    PlayerStats s = this.cache.get(uuid);
                    if (s != null) {
                        synchronized (s) {
                            s.setKills(0);
                            s.setDeaths(0);
                            s.setWins(0);
                            s.setGamesPlayed(0);
                        }
                    }
                    refreshTop();
                } catch (SQLException exception) {
                    this.plugin.getLogger().severe("Stats reset failed: " + exception);
                }
            });
        } catch (RejectedExecutionException exception) {
            this.plugin.getLogger().severe("Stats reset rejected: " + uuid);
        }
    }

    public int getResetCredits(UUID id) throws SQLException {
        try (Connection c = connection();
                PreparedStatement p = c.prepareStatement("SELECT credits FROM sg_reset_credits WHERE uuid=?")) {
            p.setString(1, id.toString());
            try (ResultSet rs = p.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void addResetCredits(UUID id, int amount, Consumer<String> result) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount");
        }

        this.writer.execute(() -> {
            String message;

            try (Connection c = connection();
                    PreparedStatement p = c.prepareStatement("INSERT INTO sg_reset_credits(uuid,credits) VALUES(?,?) ON DUPLICATE KEY UPDATE credits=credits+VALUES(credits)")) {
                p.setString(1, id.toString());
                p.setInt(2, amount);
                p.executeUpdate();
                message = "Added " + amount + " reset tokens to " + id;
                this.plugin.getLogger().info(message);
            } catch (SQLException exception) {
                message = "Token grant failed.";
                this.plugin.getLogger().warning(exception.toString());
            }
            String reply = message;
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> result.accept(reply));
        });
    }

    public void redeemReset(UUID id, Consumer<String> result) {
        this.writer.execute(() -> {
            String message;

            try (Connection c = connection()) {
                c.setAutoCommit(false);
                try (PreparedStatement debit = c.prepareStatement("UPDATE sg_reset_credits SET credits=credits-1 WHERE uuid=? AND credits>0");
                        PreparedStatement reset = c.prepareStatement("UPDATE sg_player_stats SET kills=0,deaths=0,wins=0,games_played=0,elo=1400,ranked=0 WHERE uuid=?")) {
                    debit.setString(1, id.toString());
                    reset.setString(1, id.toString());
                    if (debit.executeUpdate() != 1 || reset.executeUpdate() != 1) {
                        c.rollback();
                        message = "No reset credit or stats row available.";
                    } else {
                        c.commit();
                        this.cache.remove(id);
                        refreshTop();
                        message = "Statistics reset. One credit consumed.";
                    }
                } catch (SQLException exception) {
                    c.rollback();
                    throw exception;
                }
            } catch (SQLException exception) {
                this.plugin.getLogger().warning("Reset failed: " + exception);
                message = "Reset failed; check with staff.";
            }
            String reply = message;
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> result.accept(reply));
        });
    }

    public void handleResetClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof StatsResetMenu)) {
            return;
        }

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player)event.getWhoClicked();
        StatsResetMenu menu = (StatsResetMenu)event.getInventory().getHolder();
        if (event.getRawSlot() != 11 && event.getRawSlot() != 15) {
            return;
        }

        if (menu.isUsed()) {
            return;
        }

        menu.markUsed();
        boolean confirm = event.getRawSlot() == 11;
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            player.closeInventory();
            if (confirm && player.isOnline() && inLobby()) {
                redeemReset(player.getUniqueId(), player::sendMessage);
            }
        });
    }

    public void handleResetDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof StatsResetMenu) {
            event.setCancelled(true);
        }
    }

    private boolean inLobby() {
        return this.plugin.getGameService().getGameState() == GameState.LOBBY;
    }

    private volatile List<Map.Entry<UUID, PlayerStats>> top = Collections.emptyList();

    private void refreshTop() {
        List<Map.Entry<UUID, PlayerStats>> rows = new ArrayList<>();
        try (Connection c = connection();
                PreparedStatement ps = c.prepareStatement("SELECT * FROM sg_player_stats ORDER BY kills DESC, wins DESC LIMIT 20");
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rows.add(new AbstractMap.SimpleImmutableEntry<>(UUID.fromString(rs.getString("uuid")), fromRow(rs)));
            }

            this.top = Collections.unmodifiableList(rows);
        } catch (SQLException exception) {
            this.plugin.getLogger().warning("Global leaderboard refresh failed: " + exception);
        }
    }

    public List<Map.Entry<UUID, PlayerStats>> topKills(int n) {
        return new ArrayList<>(this.top.subList(0, Math.min(n, this.top.size())));
    }

    public void unload(UUID uuid) {
        this.cache.remove(uuid);
    }

    public void adjustClutchRating(UUID id, String name, int delta) throws SQLException {
        try (Connection c = connection();
                PreparedStatement ps = c.prepareStatement("INSERT INTO sg_player_stats(uuid,name,elo,ranked) VALUES(?,?,1400+?,1) ON DUPLICATE KEY UPDATE elo=elo+?,ranked=1")) {
            ps.setString(1, id.toString());
            ps.setString(2, name);
            ps.setInt(3, delta);
            ps.setInt(4, delta);
            ps.executeUpdate();
        }
    }

    public void queueRating(Runnable task) {
        this.writer.execute(task);
    }

    public void saveAsync() {
    }

    public void shutdown() {
        this.writer.shutdown();
        try {
            if (!this.writer.awaitTermination(15, TimeUnit.SECONDS)) {
                this.plugin.getLogger().severe("Stats writer did not drain before shutdown");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } finally {
            this.pool.close();
        }
    }
}

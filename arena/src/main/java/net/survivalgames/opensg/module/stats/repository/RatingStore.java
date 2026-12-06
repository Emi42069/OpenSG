package net.survivalgames.opensg.module.stats.repository;

import net.survivalgames.opensg.module.stats.StatsService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class RatingStore {

    private final StatsService stats;

    public RatingStore(StatsService stats) {
        this.stats = stats;
    }

    public int get(UUID id) throws SQLException {
        try (Connection c = this.stats.connection();
                PreparedStatement p = c.prepareStatement("SELECT elo FROM sg_player_stats WHERE uuid=?")) {
            p.setString(1, id.toString());
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? r.getInt(1) : 1400;
            }
        }
    }

    public int[] apply(UUID id, String name, int start, int kills, boolean win) throws SQLException {
        try (Connection c = this.stats.connection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement p = c.prepareStatement("INSERT INTO sg_player_stats(uuid,name) VALUES(?,?) ON DUPLICATE KEY UPDATE name=VALUES(name)")) {
                    p.setString(1, id.toString());
                    p.setString(2, name);
                    p.executeUpdate();
                }
                int old;
                try (PreparedStatement p = c.prepareStatement("SELECT elo FROM sg_player_stats WHERE uuid=? FOR UPDATE")) {
                    p.setString(1, id.toString());
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) {
                            throw new SQLException("Missing rating row");
                        }

                        old = r.getInt(1);
                    }
                }
                int next = Math.max(1200, old + delta(start, kills, win));
                try (PreparedStatement p = c.prepareStatement("UPDATE sg_player_stats SET elo=?, ranked=1 WHERE uuid=?")) {
                    p.setInt(1, next);
                    p.setString(2, id.toString());
                    p.executeUpdate();
                }
                c.commit();
                return new int[] {old, next};
            } catch (SQLException | RuntimeException exception) {
                c.rollback();
                throw exception;
            }
        }
    }

    public static int delta(int elo, int kills, boolean win) {
        int[] t = elo < 1400 ? new int[] {6, 11, 4, 30} : elo < 1600 ? new int[] {5, 10, 5, 30}
                : elo < 1800                                         ? new int[] {4, 9, 10, 25}
                : elo < 2000                                         ? new int[] {3, 8, 15, 20}
                : elo < 2200                                         ? new int[] {2, 7, 20, 15}
                : elo < 2400                                         ? new int[] {2, 5, 25, 15}
                                                                     : new int[] {1, 5, 30, 10};
        return Math.min(t[3], Math.max(0, kills) * t[0] + (win ? t[1] : 0)) - (win ? 0 : t[2]);
    }
}

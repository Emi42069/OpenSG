package net.survivalgames.opensg.module.stats.model;

import lombok.Getter;
import lombok.Setter;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
@Getter
@Setter
public class PlayerStats {

    private String name;
    private int kills;
    private int deaths;
    private int wins;
    private int gamesPlayed;

    public PlayerStats(String name) {
        this.name = name;
    }

    public double getKDR() {
        return this.deaths == 0 ? this.kills : (double)this.kills / this.deaths;
    }
}

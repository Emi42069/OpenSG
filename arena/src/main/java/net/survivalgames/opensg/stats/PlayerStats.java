package net.survivalgames.opensg.stats;

import lombok.Data;

@Data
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
        return deaths == 0 ? kills : (double) kills / deaths;
    }
}

package net.survivalgames.opensg.module.map;

import lombok.Getter;
import lombok.Setter;
import org.bukkit.Location;

import java.util.List;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
@Getter
public class SGMap {

    private final String id;
    private final String displayName;
    private final String author;
    private final String worldName;
    private final List<Location> spawnPoints;

    @Setter
    private int votes = 0;

    public SGMap(String id, String displayName, String author, String worldName, List<Location> spawnPoints) {
        this.id = id;
        this.displayName = displayName;
        this.author = author;
        this.worldName = worldName;
        this.spawnPoints = spawnPoints;
    }

    public void addVote() {
        this.votes++;
    }

    public void resetVotes() {
        this.votes = 0;
    }
}

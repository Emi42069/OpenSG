package net.survivalgames.opensg.map;

import lombok.Data;
import org.bukkit.Location;

import java.util.List;

@Data
public class SGMap {

    private final String id;          // config key, e.g. "facility"
    private final String displayName; // e.g. "&bFacility"
    private final String author;
    private final String worldName;
    private final List<Location> spawnPoints; // populated after world loads

    // runtime vote count — reset each game
    private int votes = 0;

    public void addVote() { votes++; }
    public void resetVotes() { votes = 0; }
}

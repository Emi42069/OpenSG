package net.survivalgames.opensg.module.game.model;

import lombok.Getter;
import lombok.Setter;

/**
 * @author EthsMC
 * @since 12/12/2024
 */
@Getter
@Setter
public class GameSettings {

    private int minimumPlayers = 6;
    private int maximumPlayers = 24;
    private int lobbyLength = 60;
    private int preGameLength = 30;
    private int liveGameLength = 20 * 60;
    private int preDeathmatchTime = 60;
    private int deathmatchTime = 3 * 60;
    private int cleanupTime = 10;
}

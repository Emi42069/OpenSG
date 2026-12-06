package net.survivalgames.opensg.module.clutch;

import org.bukkit.Location;
import org.bukkit.block.Block;

/**
 * @author Toqulent
 * @since 06/12/2026
 */
class WaterClutchJump {

    final Location pad;

    Block water;

    int ticks;

    WaterClutchJump(Location pad) {
        this.pad = pad;
    }
}

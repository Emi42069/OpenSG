package net.survivalgames.opensg.module.editor;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * @author Toqulent
 * @since 06/12/2026
 */
class MapEditorSnapshot {

    final ItemStack[] contents, armor;
    final Location previous;
    final GameMode mode;
    final boolean flight, flying;

    MapEditorSnapshot(Player player) {
        this.contents = player.getInventory().getContents();
        this.armor = player.getInventory().getArmorContents();
        this.previous = player.getLocation().clone();
        this.mode = player.getGameMode();
        this.flight = player.getAllowFlight();
        this.flying = player.isFlying();
    }
}

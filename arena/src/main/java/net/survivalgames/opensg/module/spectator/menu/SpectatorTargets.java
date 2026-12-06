package net.survivalgames.opensg.module.spectator.menu;

import lombok.Getter;
import lombok.Setter;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * @author Toqulent
 * @since 06/12/2026
 */
public class SpectatorTargets implements InventoryHolder {

    private final Map<Integer, UUID> players = new HashMap<>();

    @Getter
    @Setter
    private Inventory inventory;

    public void put(int slot, UUID uniqueId) {
        this.players.put(slot, uniqueId);
    }

    public UUID get(int slot) {
        return this.players.get(slot);
    }
}

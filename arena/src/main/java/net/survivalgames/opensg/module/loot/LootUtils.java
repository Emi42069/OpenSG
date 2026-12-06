package net.survivalgames.opensg.module.loot;

import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
@UtilityClass
public class LootUtils {

    public ItemStack limitFlintAndSteel(ItemStack item) {
        item.setDurability((short)(Material.FLINT_AND_STEEL.getMaxDurability() - 2));
        return item;
    }
}

package net.survivalgames.opensg.common;

import lombok.experimental.UtilityClass;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
@UtilityClass
public class BlockUtils {

    public String key(Block block) {
        return block.getX() + "_" + block.getY() + "_" + block.getZ();
    }

    public boolean chest(Block block) {
        return block != null && (block.getType() == Material.CHEST || block.getType() == Material.TRAPPED_CHEST || block.getType() == Material.ENDER_CHEST);
    }

    public String chestKey(Block block) {
        String key = key(block);

        if (block.getType() == Material.ENDER_CHEST) {
            return key;
        }

        for (BlockFace face : new BlockFace[] {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block neighbour = block.getRelative(face);
            if (neighbour.getType() == block.getType() && key(neighbour).compareTo(key) < 0) {
                key = key(neighbour);
            }
        }

        return key;
    }

    public void convertChunk(Chunk chunk) {
        for (BlockState state : chunk.getTileEntities()) {
            if (state.getType() != Material.ENDER_CHEST) {
                continue;
            }

            Block block = state.getBlock();
            byte facing = block.getData();
            block.setTypeIdAndData(Material.CHEST.getId(), facing, false);
        }
    }
}

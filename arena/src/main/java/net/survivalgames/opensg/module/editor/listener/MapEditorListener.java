package net.survivalgames.opensg.module.editor.listener;

import net.survivalgames.opensg.module.editor.MapEditorService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class MapEditorListener implements Listener {

    private final MapEditorService mapEditorService;

    public MapEditorListener(MapEditorService mapEditorService) {
        this.mapEditorService = mapEditorService;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        this.mapEditorService.handleBuildPlace(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        this.mapEditorService.handleBuildBreak(event);
    }

    @EventHandler
    public void onEntityDamage(EntityDamageEvent event) {
        this.mapEditorService.handleProtectMarker(event);
    }

    @EventHandler
    public void onPlayerArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
        this.mapEditorService.handleProtectMarker(event);
    }

    @EventHandler
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        this.mapEditorService.handleInteractMarker(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerInteract(PlayerInteractEvent event) {
        this.mapEditorService.handleClick(event);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        this.mapEditorService.handleConvertEnderChests(event);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.mapEditorService.handleQuit(event);
    }

    @EventHandler
    public void onPlayerLogin(PlayerLoginEvent event) {
        this.mapEditorService.handleJoin(event);
    }
}

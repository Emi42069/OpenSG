package net.survivalgames.opensg.module.admin.listener;

import net.survivalgames.opensg.module.admin.AdminService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/**
 * @author Toqulent
 * @since 04/12/2026
 */
public class AdminListener implements Listener {

    private final AdminService adminService;

    public AdminListener(AdminService adminService) {
        this.adminService = adminService;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        this.adminService.handleDrag(event);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        this.adminService.handleClick(event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        this.adminService.handleDamage(event);
    }
}

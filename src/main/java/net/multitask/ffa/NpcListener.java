package net.multitask.ffa;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;

public final class NpcListener implements Listener {

    private final MultiTaskFFA plugin;
    private final NpcManager npcManager;
    private final ShopManager shopManager;

    public NpcListener(MultiTaskFFA plugin, NpcManager npcManager, ShopManager shopManager) {
        this.plugin = plugin;
        this.npcManager = npcManager;
        this.shopManager = shopManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (npcManager.isShopNpc(event.getRightClicked())) {
            event.setCancelled(true);
            Player player = event.getPlayer();
            Bukkit.getScheduler().runTask(plugin, () -> shopManager.openShop(player));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        if (npcManager.isShopNpc(event.getRightClicked())) {
            event.setCancelled(true);
            Player player = event.getPlayer();
            Bukkit.getScheduler().runTask(plugin, () -> shopManager.openShop(player));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (npcManager.isShopNpc(entity)) {
            event.setCancelled(true);
            if (entity instanceof LivingEntity living) {
                npcManager.lockNpcPosition(living);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        Entity entity = event.getEntity();
        if (npcManager.isShopNpc(entity)) {
            event.setCancelled(true);
            if (entity instanceof LivingEntity living) {
                npcManager.lockNpcPosition(living);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicleCollision(VehicleEntityCollisionEvent event) {
        if (npcManager.isShopNpc(event.getEntity())) {
            event.setCancelled(true);
        }
    }
}

package net.multitask.ffa;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class GameListener implements Listener {

    private final MultiTaskFFA plugin;
    private final ItemFactory itemFactory;
    private final CoinManager coinManager;
    private final KitManager kitManager;
    private final RotationManager rotationManager;

    public GameListener(
            MultiTaskFFA plugin,
            ItemFactory itemFactory,
            CoinManager coinManager,
            KitManager kitManager,
            RotationManager rotationManager
    ) {
        this.plugin = plugin;
        this.itemFactory = itemFactory;
        this.coinManager = coinManager;
        this.kitManager = kitManager;
        this.rotationManager = rotationManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (top.getType() != InventoryType.ENDER_CHEST) {
            return;
        }

        boolean clickedEnder = event.getClickedInventory() != null && event.getClickedInventory().getType() == InventoryType.ENDER_CHEST;
        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();

        if (clickedEnder) {
            if (itemFactory.isKitItem(current) || itemFactory.isKitItem(cursor)) {
                event.setCancelled(true);
                player.sendMessage(Text.color(plugin.getConfig().getString(
                        "messages.cannot-store-kit-item",
                        "&cВещи из кита нельзя класть в эндер-сундук!"
                )));
                return;
            }
            if (event.getClick() == ClickType.NUMBER_KEY) {
                int hotbarSlot = event.getHotbarButton();
                if (hotbarSlot >= 0) {
                    ItemStack hotbarItem = player.getInventory().getItem(hotbarSlot);
                    if (itemFactory.isKitItem(hotbarItem)) {
                        event.setCancelled(true);
                        player.sendMessage(Text.color(plugin.getConfig().getString(
                                "messages.cannot-store-kit-item",
                                "&cВещи из кита нельзя класть в эндер-сундук!"
                        )));
                    }
                }
            }
        } else if (event.isShiftClick() && itemFactory.isKitItem(current)) {
            event.setCancelled(true);
            player.sendMessage(Text.color(plugin.getConfig().getString(
                    "messages.cannot-store-kit-item",
                    "&cВещи из кита нельзя класть в эндер-сундук!"
            )));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getView().getTopInventory().getType() != InventoryType.ENDER_CHEST) {
            return;
        }
        ItemStack oldCursor = event.getOldCursor();
        if (!itemFactory.isKitItem(oldCursor)) {
            return;
        }
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < event.getView().getTopInventory().getSize()) {
                event.setCancelled(true);
                player.sendMessage(Text.color(plugin.getConfig().getString(
                        "messages.cannot-store-kit-item",
                        "&cВещи из кита нельзя класть в эндер-сундук!"
                )));
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && rotationManager.hasSpawnImmunity(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim && rotationManager.hasSpawnImmunity(victim.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (event.getDamager() instanceof Player attacker && rotationManager.hasSpawnImmunity(attacker.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }

        event.getDrops().removeIf(itemFactory::isKitItem);

        int reward = Math.max(0, plugin.getConfig().getInt("economy.kill-coins", 10));
        long cooldownSeconds = Math.max(0L, plugin.getConfig().getLong("economy.kill-cooldown-seconds", 180L));
        long cooldownMillis = cooldownSeconds * 1000L;

        if (reward > 0 && coinManager.canEarnKillReward(killer.getUniqueId(), victim.getUniqueId(), cooldownMillis)) {
            coinManager.addCoins(killer.getUniqueId(), reward);
            killer.sendMessage(Text.color(plugin.getConfig()
                    .getString("messages.kill-reward", "&a+%coins% монет за убийство &f%victim%&a!")
                    .replace("%coins%", String.valueOf(reward))
                    .replace("%victim%", victim.getName())));
        }
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Kit current = rotationManager.getCurrentKit();
        if (current != null) {
            plugin.getServer().getScheduler().runTask(plugin, () -> kitManager.applyKit(player, current));
        }
    }
}

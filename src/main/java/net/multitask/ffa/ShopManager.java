package net.multitask.ffa;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ShopManager implements Listener {

    private final MultiTaskFFA plugin;
    private final ItemFactory itemFactory;
    private final CoinManager coinManager;
    private final Map<Integer, ShopEntry> entriesBySlot = new LinkedHashMap<>();

    public ShopManager(MultiTaskFFA plugin, ItemFactory itemFactory, CoinManager coinManager) {
        this.plugin = plugin;
        this.itemFactory = itemFactory;
        this.coinManager = coinManager;
        reloadShop();
    }

    public void reloadShop() {
        entriesBySlot.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("shop.items");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection itemSec = section.getConfigurationSection(key);
            if (itemSec == null) {
                continue;
            }
            int slot = itemSec.getInt("slot", -1);
            int price = Math.max(0, itemSec.getInt("price", 0));
            String giveSpec = itemSec.getString("give", "STONE:1");
            String name = itemSec.getString("name", "&f" + key);
            List<String> lore = itemSec.getStringList("lore");
            Integer durability = itemSec.contains("durability") ? itemSec.getInt("durability") : null;
            List<String> commands = itemSec.getStringList("commands");

            ItemStack reward = itemFactory.parseItem(giveSpec, false, true);
            if (reward != null) {
                itemFactory.applyStyle(reward, name, lore, durability, false, true);
            }

            if (slot >= 0 && slot < 54) {
                entriesBySlot.put(slot, new ShopEntry(key, price, name, lore, durability, reward, commands));
            }
        }
    }

    public void openShop(Player player) {
        int size = Math.max(9, Math.min(54, plugin.getConfig().getInt("shop.size", 27)));
        String title = plugin.getConfig().getString("shop.title", "&8FFA Магазин");
        ShopHolder holder = new ShopHolder();
        Inventory inv = Bukkit.createInventory(holder, size, Text.color(title));
        holder.setInventory(inv);

        for (Map.Entry<Integer, ShopEntry> e : entriesBySlot.entrySet()) {
            if (e.getKey() < size) {
                ItemStack icon = createGuiIcon(e.getValue());
                if (icon != null) {
                    inv.setItem(e.getKey(), icon);
                }
            }
        }

        player.openInventory(inv);
    }

    private ItemStack createGuiIcon(ShopEntry entry) {
        ItemStack base = entry.reward() != null ? entry.reward().clone() : new ItemStack(Material.CHEST);
        ItemMeta meta = base.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.color(entry.name()));
            List<net.kyori.adventure.text.Component> loreLines = new ArrayList<>();
            for (String line : entry.lore()) {
                loreLines.add(Text.color(line));
            }
            loreLines.add(Text.color("&7Цена: &6" + entry.price() + " монет"));
            meta.lore(loreLines);
            base.setItemMeta(meta);
        }
        return base;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ShopHolder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || !(event.getClickedInventory().getHolder() instanceof ShopHolder)) {
            return;
        }

        ShopEntry entry = entriesBySlot.get(event.getSlot());
        if (entry == null) {
            return;
        }

        if (!coinManager.takeCoins(player.getUniqueId(), entry.price())) {
            player.sendMessage(Text.color(plugin.getConfig().getString(
                    "messages.not-enough-coins",
                    "&cНедостаточно монет! Нужно: &6" + entry.price()
            )));
            return;
        }

        if (entry.reward() != null) {
            ItemStack itemToGive = entry.reward().clone();
            itemFactory.applyStyle(itemToGive, entry.name(), entry.lore(), entry.durability(), false, true);
            Map<Integer, ItemStack> left = player.getInventory().addItem(itemToGive);
            if (!left.isEmpty()) {
                for (ItemStack rem : left.values()) {
                    player.getEnderChest().addItem(rem);
                }
                Text.sendTellraw(player, plugin.getConfig().getString(
                        "messages.custom-items-to-enderchest",
                        "&eВаши кастомные вещи были сложены в эндер сундук"
                ));
            }
        }

        for (String cmd : entry.commands()) {
            String parsed = cmd.replace("%player%", player.getName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
        }

        player.sendMessage(Text.color(plugin.getConfig().getString(
                "messages.shop-purchased",
                "&aКуплено: " + entry.name() + " &7(-" + entry.price() + " монет)"
        )));
    }

    private record ShopEntry(
            String id,
            int price,
            String name,
            List<String> lore,
            Integer durability,
            ItemStack reward,
            List<String> commands
    ) {
    }

    private static final class ShopHolder implements InventoryHolder {
        private Inventory inventory;

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}

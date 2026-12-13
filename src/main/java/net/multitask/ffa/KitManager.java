package net.multitask.ffa;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class KitManager {

    private final MultiTaskFFA plugin;
    private final ItemFactory itemFactory;
    private final Map<String, Kit> kits = new LinkedHashMap<>();

    public KitManager(MultiTaskFFA plugin, ItemFactory itemFactory) {
        this.plugin = plugin;
        this.itemFactory = itemFactory;
        reloadKits();
    }

    public void reloadKits() {
        kits.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("kits");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection k = section.getConfigurationSection(id);
            if (k == null || !k.getBoolean("enabled", true)) {
                continue;
            }
            String displayName = k.getString("display-name", id);
            String titlePrefix = k.getString("title-prefix", "");
            String titleSuffix = k.getString("title-suffix", "");
            boolean infiniteBuffs = k.getBoolean("infinite-buffs", true);
            boolean replaceHelmetIfPumpkin = k.getBoolean("replace-helmet-if-pumpkin", true);

            ItemStack helmet = itemFactory.parseItem(k.getString("helmet"), true, false);
            ItemStack chestplate = itemFactory.parseItem(k.getString("chestplate"), true, false);
            ItemStack leggings = itemFactory.parseItem(k.getString("leggings"), true, false);
            ItemStack boots = itemFactory.parseItem(k.getString("boots"), true, false);
            ItemStack offhand = itemFactory.parseItem(k.getString("offhand"), true, false);

            List<ItemStack> parsedItems = new ArrayList<>();
            for (String line : k.getStringList("items")) {
                ItemStack stack = itemFactory.parseItem(line, true, false);
                if (stack != null) {
                    parsedItems.add(stack);
                }
            }

            kits.put(id, new Kit(
                    id,
                    displayName,
                    titlePrefix,
                    titleSuffix,
                    infiniteBuffs,
                    replaceHelmetIfPumpkin,
                    helmet,
                    chestplate,
                    leggings,
                    boots,
                    offhand,
                    parsedItems
            ));
        }
    }

    public List<Kit> getEnabledKits() {
        return new ArrayList<>(kits.values());
    }

    public Kit getKit(String id) {
        return kits.get(id);
    }

    public void removeKitItems(Player player) {
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (itemFactory.isKitItem(item)) {
                inv.setItem(i, null);
            }
        }
        if (itemFactory.isKitItem(inv.getHelmet())) {
            inv.setHelmet(null);
        }
        if (itemFactory.isKitItem(inv.getChestplate())) {
            inv.setChestplate(null);
        }
        if (itemFactory.isKitItem(inv.getLeggings())) {
            inv.setLeggings(null);
        }
        if (itemFactory.isKitItem(inv.getBoots())) {
            inv.setBoots(null);
        }
        if (itemFactory.isKitItem(inv.getItemInOffHand())) {
            inv.setItemInOffHand(null);
        }
    }

    public void applyBuffs(Player player, Kit kit) {
        player.removePotionEffect(PotionEffectType.STRENGTH);
        player.removePotionEffect(PotionEffectType.SPEED);
        player.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);

        if (kit != null && kit.infiniteBuffs()) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 0, false, false, true));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false, true));
            player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, false, false, true));
        }
    }

    public void applyKit(Player player, Kit kit) {
        if (kit == null) {
            return;
        }
        removeKitItems(player);
        applyBuffs(player, kit);

        PlayerInventory inv = player.getInventory();
        boolean movedCustomToEnder = false;

        ItemStack currentHelmet = inv.getHelmet();
        boolean hasPumpkinHelmet = currentHelmet != null && currentHelmet.getType() == Material.CARVED_PUMPKIN;

        if (kit.helmet() != null) {
            if (kit.replaceHelmetIfPumpkin() && hasPumpkinHelmet) {
                // Keep carved_pumpkin crown equipped
            } else if (currentHelmet == null || currentHelmet.getType() == Material.AIR || itemFactory.isKitItem(currentHelmet)) {
                inv.setHelmet(kit.helmet().clone());
            } else {
                movedCustomToEnder |= moveOverflowToEnderOrDrop(player, currentHelmet.clone());
                inv.setHelmet(kit.helmet().clone());
            }
        }

        movedCustomToEnder |= equipArmorSlot(player, inv, kit.chestplate(), ArmorSlot.CHESTPLATE);
        movedCustomToEnder |= equipArmorSlot(player, inv, kit.leggings(), ArmorSlot.LEGGINGS);
        movedCustomToEnder |= equipArmorSlot(player, inv, kit.boots(), ArmorSlot.BOOTS);

        if (kit.offhand() != null) {
            ItemStack currentOff = inv.getItemInOffHand();
            if (currentOff == null || currentOff.getType() == Material.AIR || itemFactory.isKitItem(currentOff)) {
                inv.setItemInOffHand(kit.offhand().clone());
            } else {
                movedCustomToEnder |= moveOverflowToEnderOrDrop(player, currentOff.clone());
                inv.setItemInOffHand(kit.offhand().clone());
            }
        }

        for (ItemStack kitStack : kit.items()) {
            ItemStack clone = kitStack.clone();
            Map<Integer, ItemStack> leftover = inv.addItem(clone);
            if (!leftover.isEmpty()) {
                for (ItemStack rem : leftover.values()) {
                    if (itemFactory.isPersistentItem(rem)) {
                        movedCustomToEnder |= moveOverflowToEnderOrDrop(player, rem);
                    } else {
                        dropAtPlayer(player, rem);
                    }
                }
            }
        }

        if (movedCustomToEnder) {
            String msg = plugin.getConfig().getString(
                    "messages.custom-items-to-enderchest",
                    "&eВаши кастомные вещи были сложены в эндер сундук"
            );
            Text.sendTellraw(player, msg);
        }

        player.updateInventory();
    }

    private boolean equipArmorSlot(Player player, PlayerInventory inv, ItemStack newArmor, ArmorSlot slot) {
        if (newArmor == null) {
            return false;
        }
        ItemStack existing = switch (slot) {
            case CHESTPLATE -> inv.getChestplate();
            case LEGGINGS -> inv.getLeggings();
            case BOOTS -> inv.getBoots();
        };
        boolean moved = false;
        if (existing != null && existing.getType() != Material.AIR && !itemFactory.isKitItem(existing)) {
            moved = moveOverflowToEnderOrDrop(player, existing.clone());
        }
        switch (slot) {
            case CHESTPLATE -> inv.setChestplate(newArmor.clone());
            case LEGGINGS -> inv.setLeggings(newArmor.clone());
            case BOOTS -> inv.setBoots(newArmor.clone());
        }
        return moved;
    }

    private boolean moveOverflowToEnderOrDrop(Player player, ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) {
            return false;
        }
        Inventory ender = player.getEnderChest();
        Map<Integer, ItemStack> leftover = ender.addItem(stack);
        if (!leftover.isEmpty()) {
            for (ItemStack rem : leftover.values()) {
                dropAtPlayer(player, rem);
            }
        }
        return true;
    }

    private void dropAtPlayer(Player player, ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) {
            return;
        }
        Location loc = player.getLocation();
        World world = loc.getWorld();
        if (world != null) {
            world.dropItemNaturally(loc, stack);
        }
    }

    private enum ArmorSlot {
        CHESTPLATE,
        LEGGINGS,
        BOOTS
    }
}

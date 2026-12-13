package net.multitask.ffa;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Loads kits, applies/strips them and handles ender-chest overflow. */
public final class KitManager {

    private static final List<PotionEffectType> BUFFS = List.of(
            PotionEffectType.STRENGTH, PotionEffectType.SPEED, PotionEffectType.FIRE_RESISTANCE);

    private final MultiTaskFFA plugin;
    private final ItemFactory items;
    private final Map<String, Kit> kits = new LinkedHashMap<>();
    private Kit current;

    public KitManager(MultiTaskFFA plugin, ItemFactory items) {
        this.plugin = plugin;
        this.items = items;
    }

    // ------------------------------------------------------------------ loading

    public void load() {
        String currentId = current == null ? null : current.getId();
        kits.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("kits");
        if (section == null) {
            plugin.getLogger().warning("config.yml has no 'kits' section.");
            current = null;
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection ks = section.getConfigurationSection(id);
            if (ks == null) {
                continue;
            }
            List<Kit.Entry> entries = new ArrayList<>();
            for (Map<?, ?> map : ks.getMapList("items")) {
                Object slotValue = map.get("slot");
                String slot = slotValue == null ? null : String.valueOf(slotValue);
                for (ItemStack stack : items.build(map)) {
                    entries.add(new Kit.Entry(slot, stack));
                }
            }
            kits.put(id, new Kit(
                    id,
                    ks.getString("name", id),
                    ks.getString("title-prefix", ""),
                    ks.getString("title-suffix", ""),
                    ks.getBoolean("enabled", true),
                    ks.getBoolean("infinite-buffs", true),
                    ks.getBoolean("replace-helmet-if-pumpkin", true),
                    entries));
        }
        current = currentId == null ? null : kits.get(currentId);
        plugin.getLogger().info("Loaded " + kits.size() + " kit(s).");
    }

    public List<Kit> enabled() {
        List<Kit> out = new ArrayList<>();
        for (Kit kit : kits.values()) {
            if (kit.isEnabled()) {
                out.add(kit);
            }
        }
        return out;
    }

    public Kit getCurrent() {
        return current;
    }

    public void setCurrent(Kit kit) {
        this.current = kit;
    }

    // ------------------------------------------------------------------ applying

    /** Strips old kit items, applies the kit (armor, offhand, inventory) and the matching buffs. */
    public void applyKit(Player player, Kit kit) {
        strip(player);
        clearInfiniteBuffs(player);

        PlayerInventory inv = player.getInventory();
        List<ItemStack> general = new ArrayList<>();
        List<ItemStack> displaced = new ArrayList<>();

        for (Kit.Entry entry : kit.getEntries()) {
            ItemStack item = entry.item().clone();
            ItemFactory.tag(item, Keys.KIT_ITEM);
            String slot = entry.slot() == null ? "" : entry.slot().toLowerCase(Locale.ROOT).trim();

            switch (slot) {
                case "head", "helmet" -> {
                    ItemStack existing = inv.getHelmet();
                    if (present(existing)) {
                        // Crown rule: a carved pumpkin on the head is never replaced.
                        if (kit.isReplaceHelmetIfPumpkin() && existing.getType() == Material.CARVED_PUMPKIN) {
                            continue;
                        }
                        displaced.add(existing);
                    }
                    inv.setHelmet(item);
                }
                case "chest", "chestplate" -> {
                    ItemStack existing = inv.getChestplate();
                    if (present(existing)) {
                        displaced.add(existing);
                    }
                    inv.setChestplate(item);
                }
                case "legs", "leggings" -> {
                    ItemStack existing = inv.getLeggings();
                    if (present(existing)) {
                        displaced.add(existing);
                    }
                    inv.setLeggings(item);
                }
                case "feet", "boots" -> {
                    ItemStack existing = inv.getBoots();
                    if (present(existing)) {
                        displaced.add(existing);
                    }
                    inv.setBoots(item);
                }
                case "offhand" -> {
                    if (present(inv.getItemInOffHand())) {
                        general.add(item);
                    } else {
                        inv.setItemInOffHand(item);
                    }
                }
                case "" -> general.add(item);
                default -> {
                    int index = ItemFactory.toInt(slot, -1);
                    if (index >= 0 && index < 36 && !present(inv.getItem(index))) {
                        inv.setItem(index, item);
                    } else {
                        general.add(item);
                    }
                }
            }
        }

        ensureRoom(player, general.size() + displaced.size());

        for (ItemStack item : general) {
            for (ItemStack rest : inv.addItem(item).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
            }
        }
        for (ItemStack item : displaced) {
            giveOrStow(player, item);
        }

        if (kit.isInfiniteBuffs()) {
            for (PotionEffectType type : BUFFS) {
                player.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, 0, false, false, true));
            }
        }
    }

    /** Applies whatever kit is currently active (join / respawn). */
    public void applyCurrent(Player player) {
        if (current != null) {
            applyKit(player, current);
        }
    }

    public void heal(Player player) {
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        player.setHealth(max == null ? 20.0 : max.getValue());
        player.setFoodLevel(20);
        player.setSaturation(20f);
        player.setFireTicks(0);
    }

    // ------------------------------------------------------------------ stripping

    /** Removes every kit_item from inventory, armor, offhand, cursor and ender chest. */
    public void strip(Player player) {
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (ItemFactory.isKit(inv.getItem(i))) {
                inv.setItem(i, null);
            }
        }
        if (ItemFactory.isKit(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
        Inventory ender = player.getEnderChest();
        for (int i = 0; i < ender.getSize(); i++) {
            if (ItemFactory.isKit(ender.getItem(i))) {
                ender.setItem(i, null);
            }
        }
    }

    public void clearInfiniteBuffs(Player player) {
        for (PotionEffectType type : BUFFS) {
            PotionEffect effect = player.getPotionEffect(type);
            if (effect != null && effect.getDuration() == PotionEffect.INFINITE_DURATION) {
                player.removePotionEffect(type);
            }
        }
    }

    // ------------------------------------------------------------------ overflow / ender chest

    /** Gives an item; whatever does not fit goes to the ender chest (then to the floor if that is full too). */
    public void giveOrStow(Player player, ItemStack item) {
        boolean stored = false;
        for (ItemStack rest : player.getInventory().addItem(item).values()) {
            stored |= stow(player, rest);
        }
        if (stored) {
            plugin.tellraw(player, "stowed");
        }
    }

    /** Frees inventory slots by moving non-kit items (shop/custom/persistent) into the ender chest. */
    private void ensureRoom(Player player, int needed) {
        PlayerInventory inv = player.getInventory();
        int free = freeSlots(inv);
        if (free >= needed) {
            return;
        }
        int toMove = needed - free;
        boolean stored = false;
        ItemStack[] storage = inv.getStorageContents();
        for (int i = storage.length - 1; i >= 0 && toMove > 0; i--) {
            ItemStack stack = storage[i];
            if (!present(stack) || ItemFactory.isKit(stack)) {
                continue;
            }
            inv.setItem(i, null);
            stored |= stow(player, stack);
            toMove--;
        }
        if (stored) {
            plugin.tellraw(player, "stowed");
        }
    }

    /** @return true when at least part of the stack ended up in the ender chest. */
    private boolean stow(Player player, ItemStack stack) {
        int before = stack.getAmount();
        int remaining = 0;
        List<ItemStack> leftovers = new ArrayList<>(player.getEnderChest().addItem(stack.clone()).values());
        for (ItemStack rest : leftovers) {
            remaining += rest.getAmount();
            player.getWorld().dropItemNaturally(player.getLocation(), rest);
        }
        return remaining < before;
    }

    private int freeSlots(PlayerInventory inv) {
        int free = 0;
        for (ItemStack stack : inv.getStorageContents()) {
            if (!present(stack)) {
                free++;
            }
        }
        return free;
    }

    private static boolean present(ItemStack stack) {
        return stack != null && !stack.getType().isAir();
    }
}

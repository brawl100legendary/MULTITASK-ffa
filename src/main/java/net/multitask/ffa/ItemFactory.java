package net.multitask.ffa;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ItemFactory {

    private final MultiTaskFFA plugin;

    public ItemFactory(MultiTaskFFA plugin) {
        this.plugin = plugin;
    }

    public ItemStack parseItem(String spec, boolean kitItem, boolean persistentItem) {
        if (spec == null || spec.isBlank()) {
            return null;
        }
        String[] parts = spec.trim().split(":");
        Material material = Material.matchMaterial(parts[0].trim().toUpperCase(Locale.ROOT));
        if (material == null || material == Material.AIR) {
            plugin.getLogger().warning("Unknown material in config: " + parts[0]);
            return null;
        }

        int amount = 1;
        int idx = 1;
        if (parts.length > 1 && isInt(parts[1])) {
            amount = Math.max(1, Math.min(64, Integer.parseInt(parts[1])));
            idx = 2;
        }

        ItemStack stack = new ItemStack(material, amount);
        while (idx + 1 < parts.length) {
            String key = parts[idx].trim().toLowerCase(Locale.ROOT);
            String val = parts[idx + 1].trim();
            if ("durability".equals(key) && isInt(val)) {
                applyMaxUses(stack, Integer.parseInt(val));
            } else {
                Enchantment ench = findEnchantment(parts[idx].trim());
                if (ench != null && isInt(val)) {
                    stack.addUnsafeEnchantment(ench, Integer.parseInt(val));
                }
            }
            idx += 2;
        }

        return tagItem(stack, kitItem, persistentItem);
    }

    public ItemStack tagItem(ItemStack stack, boolean kitItem, boolean persistentItem) {
        if (stack == null || stack.getType() == Material.AIR) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            Keys keys = plugin.getKeys();
            if (kitItem) {
                meta.getPersistentDataContainer().set(keys.kitItem, PersistentDataType.BYTE, (byte) 1);
            }
            if (persistentItem) {
                meta.getPersistentDataContainer().set(keys.persistentItem, PersistentDataType.BYTE, (byte) 1);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack applyStyle(ItemStack stack, String name, List<String> lore, Integer customDurability, boolean kitItem, boolean persistentItem) {
        if (stack == null || stack.getType() == Material.AIR) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            if (name != null && !name.isBlank()) {
                meta.displayName(Text.color(name));
            }
            if (lore != null && !lore.isEmpty()) {
                List<Component> lines = new ArrayList<>();
                for (String line : lore) {
                    lines.add(Text.color(line));
                }
                meta.lore(lines);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            Keys keys = plugin.getKeys();
            if (kitItem) {
                meta.getPersistentDataContainer().set(keys.kitItem, PersistentDataType.BYTE, (byte) 1);
            }
            if (persistentItem) {
                meta.getPersistentDataContainer().set(keys.persistentItem, PersistentDataType.BYTE, (byte) 1);
            }
            stack.setItemMeta(meta);
        }
        if (customDurability != null && customDurability > 0) {
            applyMaxUses(stack, customDurability);
        }
        return stack;
    }

    public void applyMaxUses(ItemStack stack, int remainingUses) {
        if (stack == null || stack.getType() == Material.AIR) {
            return;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta instanceof Damageable damageable) {
            int maxDurability = stack.getType().getMaxDurability();
            if (maxDurability > 0) {
                int damage = Math.max(0, maxDurability - remainingUses);
                damageable.setDamage(Math.min(maxDurability - 1, damage));
                stack.setItemMeta(meta);
            }
        }
    }

    public boolean isKitItem(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        Byte val = meta.getPersistentDataContainer().get(plugin.getKeys().kitItem, PersistentDataType.BYTE);
        return val != null && val == (byte) 1;
    }

    public boolean isPersistentItem(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        Byte val = meta.getPersistentDataContainer().get(plugin.getKeys().persistentItem, PersistentDataType.BYTE);
        return val != null && val == (byte) 1;
    }

    public Enchantment findEnchantment(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if ("prot".equals(normalized) || "protection".equals(normalized)) {
            normalized = "protection";
        } else if ("sharp".equals(normalized) || "sharpness".equals(normalized)) {
            normalized = "sharpness";
        } else if ("unbreaking".equals(normalized) || "unb".equals(normalized)) {
            normalized = "unbreaking";
        } else if ("efficiency".equals(normalized) || "eff".equals(normalized)) {
            normalized = "efficiency";
        } else if ("lunge".equals(normalized)) {
            normalized = "lunge";
        }
        NamespacedKey key = NamespacedKey.minecraft(normalized);
        return Registry.ENCHANTMENT.get(key);
    }

    private boolean isInt(String s) {
        try {
            Integer.parseInt(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}

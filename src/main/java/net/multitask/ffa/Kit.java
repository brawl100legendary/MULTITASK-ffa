package net.multitask.ffa;

import org.bukkit.inventory.ItemStack;
import java.util.List;

public record Kit(
        String id,
        String displayName,
        String titlePrefix,
        String titleSuffix,
        boolean infiniteBuffs,
        boolean replaceHelmetIfPumpkin,
        ItemStack helmet,
        ItemStack chestplate,
        ItemStack leggings,
        ItemStack boots,
        ItemStack offhand,
        List<ItemStack> items
) {
}

package net.multitask.ffa;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public final class Keys {

    public final NamespacedKey kitItem;
    public final NamespacedKey persistentItem;
    public final NamespacedKey shopNpc;
    public final NamespacedKey npcId;

    public Keys(JavaPlugin plugin) {
        this.kitItem = new NamespacedKey(plugin, "kit_item");
        this.persistentItem = new NamespacedKey(plugin, "persistent_item");
        this.shopNpc = new NamespacedKey(plugin, "ffa_shop_npc");
        this.npcId = new NamespacedKey(plugin, "ffa_npc_id");
    }
}

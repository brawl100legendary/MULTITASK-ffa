package net.multitask.ffa;

import java.util.Objects;
import org.bukkit.NamespacedKey;

/** Central place for every PersistentDataContainer key used by the plugin. */
public final class Keys {

    /** Byte 1 on every item granted by a rotating kit. */
    public static final NamespacedKey KIT_ITEM = key("kit_item");
    /** Byte 1 on shop items, the Crown, legendary items, etc. Survives rotations. */
    public static final NamespacedKey PERSISTENT_ITEM = key("persistent_item");
    /** String id of a legendary item. */
    public static final NamespacedKey LEGENDARY = key("legendary");
    /** Byte 1 on bows/crossbows whose projectiles ignite. */
    public static final NamespacedKey FLAMING = key("flaming");
    /** Integer: seconds after which a placed item is handed back. */
    public static final NamespacedKey REGEN_SECONDS = key("regen_seconds");
    /** String npc id stored on NPC entities. */
    public static final NamespacedKey NPC_ID = key("npc_id");

    private Keys() {
    }

    private static NamespacedKey key(String path) {
        return Objects.requireNonNull(NamespacedKey.fromString("multitaskffa:" + path));
    }
}

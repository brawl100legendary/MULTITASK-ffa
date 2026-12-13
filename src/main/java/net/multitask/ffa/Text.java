package net.multitask.ffa;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class Text {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final GsonComponentSerializer GSON = GsonComponentSerializer.gson();

    private Text() {
    }

    public static Component color(String raw) {
        return LEGACY.deserialize(raw == null ? "" : raw);
    }

    public static void sendTellraw(Player player, String rawText) {
        Component component = color(rawText);
        String json = GSON.serialize(component);
        String safeName = player.getName().replace("\"", "");
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "tellraw \"" + safeName + "\" " + json);
    }
}

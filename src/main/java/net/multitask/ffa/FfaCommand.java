package net.multitask.ffa;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/** Handles /shop and /ffa. */
public final class FfaCommand implements CommandExecutor, TabCompleter {

    private static final String ADMIN = "multitaskffa.admin";
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_-]{1,32}");
    private static final String USAGE =
            "/ffa setspawn | start | reload | npc <spawn|setskin|move|remove|list> <id> [skinUrl] | coins <give|set|take|get> <player> [amount]";

    private final MultiTaskFFA plugin;

    public FfaCommand(MultiTaskFFA plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("shop")) {
            if (!(sender instanceof Player player)) {
                plugin.send(sender, "player-only");
                return true;
            }
            plugin.getShopManager().open(player);
            return true;
        }

        if (!sender.hasPermission(ADMIN)) {
            plugin.send(sender, "no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.send(sender, "usage", "usage", USAGE);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "setspawn" -> setSpawn(sender);
            case "start" -> {
                plugin.getRotationManager().rotateNow();
                plugin.send(sender, "rotation-started");
            }
            case "reload" -> {
                plugin.reloadAll();
                plugin.send(sender, "reloaded");
            }
            case "npc" -> npc(sender, args);
            case "coins" -> coins(sender, args);
            default -> plugin.send(sender, "usage", "usage", USAGE);
        }
        return true;
    }

    // ------------------------------------------------------------------ /ffa setspawn

    private void setSpawn(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.send(sender, "player-only");
            return;
        }
        plugin.setSpawn(player.getLocation());
        plugin.send(sender, "spawn-set");
    }

    // ------------------------------------------------------------------ /ffa npc

    private void npc(CommandSender sender, String[] args) {
        String usage = "/ffa npc <spawn|setskin|move|remove|list> <id> [skinUrl]";
        if (args.length < 2) {
            plugin.send(sender, "usage", "usage", usage);
            return;
        }
        NpcManager npcs = plugin.getNpcManager();
        String sub = args[1].toLowerCase(Locale.ROOT);

        if (sub.equals("list")) {
            sender.sendMessage(plugin.msg("usage", "usage", "NPC: " + String.join(", ", npcs.ids())));
            return;
        }
        if (args.length < 3) {
            plugin.send(sender, "usage", "usage", usage);
            return;
        }
        String id = args[2].toLowerCase(Locale.ROOT);
        if (!ID_PATTERN.matcher(id).matches()) {
            plugin.send(sender, "npc-invalid-id");
            return;
        }

        switch (sub) {
            case "spawn" -> {
                if (!(sender instanceof Player player)) {
                    plugin.send(sender, "player-only");
                    return;
                }
                String skin = args.length >= 4 ? args[3] : null;
                if (!npcs.spawn(id, player.getLocation(), skin)) {
                    plugin.send(sender, "npc-exists", "id", id);
                    return;
                }
                plugin.send(sender, "npc-spawned", "id", id);
                if (skin != null) {
                    plugin.send(sender, "npc-skin-pending", "id", id);
                }
            }
            case "setskin" -> {
                if (args.length < 4) {
                    plugin.send(sender, "usage", "usage", "/ffa npc setskin <id> <skinUrl>");
                    return;
                }
                boolean found = npcs.setSkin(id, args[3], ok -> {
                    if (ok) {
                        plugin.send(sender, "npc-skin-ok", "id", id);
                    } else {
                        plugin.send(sender, "npc-skin-fail", "id", id);
                    }
                });
                if (!found) {
                    plugin.send(sender, "npc-missing", "id", id);
                } else {
                    plugin.send(sender, "npc-skin-pending", "id", id);
                }
            }
            case "move" -> {
                if (!(sender instanceof Player player)) {
                    plugin.send(sender, "player-only");
                    return;
                }
                if (npcs.move(id, player.getLocation())) {
                    plugin.send(sender, "npc-moved", "id", id);
                } else {
                    plugin.send(sender, "npc-missing", "id", id);
                }
            }
            case "remove" -> {
                if (npcs.remove(id)) {
                    plugin.send(sender, "npc-removed", "id", id);
                } else {
                    plugin.send(sender, "npc-missing", "id", id);
                }
            }
            default -> plugin.send(sender, "usage", "usage", usage);
        }
    }

    // ------------------------------------------------------------------ /ffa coins

    private void coins(CommandSender sender, String[] args) {
        String usage = "/ffa coins <give|set|take|get> <player> [amount]";
        if (args.length < 3) {
            plugin.send(sender, "usage", "usage", usage);
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        OfflinePlayer target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            target = Bukkit.getOfflinePlayerIfCached(args[2]);
        }
        if (target == null) {
            plugin.send(sender, "player-not-found");
            return;
        }
        UUID uuid = target.getUniqueId();
        String name = target.getName() == null ? args[2] : target.getName();
        CoinManager coins = plugin.getCoinManager();

        if (action.equals("get")) {
            plugin.send(sender, "coins-balance", "player", name, "balance", String.valueOf(coins.get(uuid)));
            return;
        }
        if (args.length < 4) {
            plugin.send(sender, "usage", "usage", usage);
            return;
        }
        int amount;
        try {
            amount = Integer.parseInt(args[3]);
        } catch (NumberFormatException ex) {
            plugin.send(sender, "invalid-amount");
            return;
        }
        if (amount < 0) {
            plugin.send(sender, "invalid-amount");
            return;
        }

        switch (action) {
            case "give" -> coins.add(uuid, amount);
            case "set" -> coins.set(uuid, amount);
            case "take" -> coins.set(uuid, Math.max(0, coins.get(uuid) - amount));
            default -> {
                plugin.send(sender, "usage", "usage", usage);
                return;
            }
        }
        plugin.send(sender, "coins-updated", "player", name, "balance", String.valueOf(coins.get(uuid)));
    }

    // ------------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("shop") || !sender.hasPermission(ADMIN)) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(List.of("setspawn", "start", "reload", "npc", "coins"), args[0]);
        }
        String first = args[0].toLowerCase(Locale.ROOT);
        if (first.equals("npc")) {
            if (args.length == 2) {
                return filter(List.of("spawn", "setskin", "move", "remove", "list"), args[1]);
            }
            if (args.length == 3) {
                String sub = args[1].toLowerCase(Locale.ROOT);
                if (sub.equals("setskin") || sub.equals("move") || sub.equals("remove")) {
                    return filter(new ArrayList<>(plugin.getNpcManager().ids()), args[2]);
                }
            }
        } else if (first.equals("coins")) {
            if (args.length == 2) {
                return filter(List.of("give", "set", "take", "get"), args[1]);
            }
            if (args.length == 3) {
                List<String> names = new ArrayList<>();
                for (Player player : Bukkit.getOnlinePlayers()) {
                    names.add(player.getName());
                }
                return filter(names, args[2]);
            }
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(option);
            }
        }
        return out;
    }
}

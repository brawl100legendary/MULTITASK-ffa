package net.multitask.ffa;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class FfaCommand implements CommandExecutor, TabCompleter {

    private final MultiTaskFFA plugin;
    private final CoinManager coinManager;
    private final KitManager kitManager;
    private final RotationManager rotationManager;
    private final ShopManager shopManager;
    private final NpcManager npcManager;

    public FfaCommand(
            MultiTaskFFA plugin,
            CoinManager coinManager,
            KitManager kitManager,
            RotationManager rotationManager,
            ShopManager shopManager,
            NpcManager npcManager
    ) {
        this.plugin = plugin;
        this.coinManager = coinManager;
        this.kitManager = kitManager;
        this.rotationManager = rotationManager;
        this.shopManager = shopManager;
        this.npcManager = npcManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmdName = command.getName().toLowerCase(Locale.ROOT);
        if ("shop".equals(cmdName)) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Команда доступна только игрокам.");
                return true;
            }
            shopManager.openShop(player);
            return true;
        }

        if (!sender.hasPermission("multitaskffa.admin")) {
            sender.sendMessage(Text.color("&cНедостаточно прав."));
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(Text.color("&e/ffa setspawn | start | reload | npc <spawn|setskin|move|remove> | coins <give|set|take>"));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "setspawn" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("Только игрок может задать точку спавна по своей позиции.");
                    return true;
                }
                Location loc = player.getLocation();
                plugin.getConfig().set("spawn.world", loc.getWorld() != null ? loc.getWorld().getName() : "world");
                plugin.getConfig().set("spawn.x", loc.getX());
                plugin.getConfig().set("spawn.y", loc.getY());
                plugin.getConfig().set("spawn.z", loc.getZ());
                plugin.getConfig().set("spawn.yaw", loc.getYaw());
                plugin.getConfig().set("spawn.pitch", loc.getPitch());
                plugin.saveConfig();
                player.sendMessage(Text.color("&aТочка спавна FFA сохранена!"));
                return true;
            }
            case "start" -> {
                rotationManager.triggerRotation();
                sender.sendMessage(Text.color("&aЗапущена принудительная смена кита!"));
                return true;
            }
            case "reload" -> {
                plugin.reloadConfig();
                coinManager.load();
                kitManager.reloadKits();
                shopManager.reloadShop();
                rotationManager.restartCycleTask();
                npcManager.load();
                sender.sendMessage(Text.color("&aКонфиг, киты, магазин и NPC перезагружены!"));
                return true;
            }
            case "npc" -> handleNpcCommand(sender, args);
            case "coins" -> handleCoinsCommand(sender, args);
            default -> sender.sendMessage(Text.color("&eНеизвестная подкоманда. Используй /ffa"));
        }
        return true;
    }

    private void handleNpcCommand(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команды NPC доступны только игрокам.");
            return;
        }
        if (args.length < 3) {
            player.sendMessage(Text.color("&eИспользование: /ffa npc <spawn|setskin|move|remove> <id> [skinUrl]"));
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        String id = args[2];

        switch (action) {
            case "spawn" -> {
                String url = args.length >= 4 ? args[3] : "";
                npcManager.spawnNpc(id, player.getLocation(), url);
                player.sendMessage(Text.color("&aNPC &f" + id + " &aзаспавнен!"));
            }
            case "setskin" -> {
                if (args.length < 4) {
                    player.sendMessage(Text.color("&cУкажи URL скина: /ffa npc setskin <id> <url>"));
                    return;
                }
                if (npcManager.setSkin(id, args[3])) {
                    player.sendMessage(Text.color("&aСкин по URL применён для NPC &f" + id));
                } else {
                    player.sendMessage(Text.color("&cNPC &f" + id + " &cне найден."));
                }
            }
            case "move" -> {
                if (npcManager.moveNpc(id, player.getLocation())) {
                    player.sendMessage(Text.color("&aNPC &f" + id + " &aперемещён на вашу позицию."));
                } else {
                    player.sendMessage(Text.color("&cNPC &f" + id + " &cне найден."));
                }
            }
            case "remove" -> {
                if (npcManager.removeNpc(id)) {
                    player.sendMessage(Text.color("&aNPC &f" + id + " &aудалён."));
                } else {
                    player.sendMessage(Text.color("&cNPC &f" + id + " &cне найден."));
                }
            }
            default -> player.sendMessage(Text.color("&eДействия: spawn, setskin, move, remove"));
        }
    }

    private void handleCoinsCommand(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(Text.color("&eИспользование: /ffa coins <give|set|take> <игрок> <кол-во>"));
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            sender.sendMessage(Text.color("&cИгрок не найден или не в сети."));
            return;
        }
        int amount;
        try {
            amount = Integer.parseInt(args[3]);
        } catch (NumberFormatException e) {
            sender.sendMessage(Text.color("&cКоличество должно быть числом."));
            return;
        }

        switch (action) {
            case "give" -> {
                coinManager.addCoins(target.getUniqueId(), amount);
                sender.sendMessage(Text.color("&aВыдано &6" + amount + " &aмонет игроку &f" + target.getName()));
            }
            case "set" -> {
                coinManager.setCoins(target.getUniqueId(), amount);
                sender.sendMessage(Text.color("&aБаланс игрока &f" + target.getName() + " &aустановлен на &6" + amount));
            }
            case "take" -> {
                coinManager.takeCoins(target.getUniqueId(), amount);
                sender.sendMessage(Text.color("&aСписано &6" + amount + " &aмонет у игрока &f" + target.getName()));
            }
            default -> sender.sendMessage(Text.color("&eДействия: give, set, take"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!"ffa".equalsIgnoreCase(command.getName())) {
            return out;
        }
        if (args.length == 1) {
            out.addAll(List.of("setspawn", "start", "reload", "npc", "coins"));
        } else if (args.length == 2 && "npc".equalsIgnoreCase(args[0])) {
            out.addAll(List.of("spawn", "setskin", "move", "remove"));
        } else if (args.length == 2 && "coins".equalsIgnoreCase(args[0])) {
            out.addAll(List.of("give", "set", "take"));
        }
        return out;
    }
}

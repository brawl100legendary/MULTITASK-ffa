package net.multitask.ffa;

import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class RotationManager {

    private final MultiTaskFFA plugin;
    private final KitManager kitManager;
    private final Random random = new Random();
    private final Map<UUID, Long> immunityUntil = new HashMap<>();

    private BukkitTask cycleTask;
    private Kit currentKit;
    private int lastIndex = -1;

    public RotationManager(MultiTaskFFA plugin, KitManager kitManager) {
        this.plugin = plugin;
        this.kitManager = kitManager;
        startCycleTask();
    }

    public void restartCycleTask() {
        stopCycleTask();
        startCycleTask();
    }

    public void stopCycleTask() {
        if (cycleTask != null) {
            cycleTask.cancel();
            cycleTask = null;
        }
    }

    private void startCycleTask() {
        long intervalSeconds = Math.max(30L, plugin.getConfig().getLong("rotation.interval-seconds", 900L));
        long ticks = intervalSeconds * 20L;
        this.cycleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::triggerRotation, ticks, ticks);
    }

    public boolean hasSpawnImmunity(UUID uuid) {
        Long until = immunityUntil.get(uuid);
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() > until) {
            immunityUntil.remove(uuid);
            return false;
        }
        return true;
    }

    public Location getSpawnLocation() {
        String worldName = plugin.getConfig().getString("spawn.world", "world");
        World world = Bukkit.getWorld(worldName);
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().get(0);
        }
        double x = plugin.getConfig().getDouble("spawn.x", 0.5);
        double y = plugin.getConfig().getDouble("spawn.y", 65.0);
        double z = plugin.getConfig().getDouble("spawn.z", 0.5);
        float yaw = (float) plugin.getConfig().getDouble("spawn.yaw", 0.0);
        float pitch = (float) plugin.getConfig().getDouble("spawn.pitch", 0.0);
        return new Location(world, x, y, z, yaw, pitch);
    }

    public void triggerRotation() {
        List<Kit> pool = kitManager.getEnabledKits();
        if (pool.isEmpty()) {
            return;
        }

        Location spawn = getSpawnLocation();
        int protectionSeconds = Math.max(1, plugin.getConfig().getInt("rotation.protection-seconds", 4));
        long immunityEnd = System.currentTimeMillis() + (protectionSeconds * 1000L);

        for (Player player : Bukkit.getOnlinePlayers()) {
            immunityUntil.put(player.getUniqueId(), immunityEnd);
            if (spawn.getWorld() != null) {
                player.teleport(spawn);
            }
        }

        int spins = Math.max(4, plugin.getConfig().getInt("rotation.roulette-spins", 12));
        long periodTicks = Math.max(2L, plugin.getConfig().getLong("rotation.roulette-period-ticks", 4L));

        new BukkitRunnable() {
            int step = 0;
            Kit picked = pool.get(0);

            @Override
            public void run() {
                if (step < spins) {
                    int idx;
                    if (pool.size() == 1) {
                        idx = 0;
                    } else {
                        do {
                            idx = random.nextInt(pool.size());
                        } while (idx == lastIndex);
                    }
                    lastIndex = idx;
                    picked = pool.get(idx);

                    String rollingTitle = picked.titlePrefix() + picked.displayName() + picked.titleSuffix();
                    String rollingSub = plugin.getConfig().getString("rotation.roulette-subtitle", "&7Выбираем кит...");
                    showTitleAll(rollingTitle, rollingSub, 0, (int) periodTicks + 4, 2);
                    step++;
                    return;
                }

                cancel();
                currentKit = picked;
                String finalTitle = picked.titlePrefix() + picked.displayName() + picked.titleSuffix();
                String finalSub = plugin.getConfig().getString("rotation.announced-subtitle", "&aНовый кит выдан!");
                showTitleAll(finalTitle, finalSub, 4, 30, 8);

                for (Player player : Bukkit.getOnlinePlayers()) {
                    kitManager.applyKit(player, picked);
                }
            }
        }.runTaskTimer(plugin, 0L, periodTicks);
    }

    private void showTitleAll(String titleRaw, String subtitleRaw, int fadeIn, int stay, int fadeOut) {
        Title title = Title.title(
                Text.color(titleRaw),
                Text.color(subtitleRaw),
                Title.Times.times(
                        Duration.ofMillis(fadeIn * 50L),
                        Duration.ofMillis(stay * 50L),
                        Duration.ofMillis(fadeOut * 50L)
                )
        );
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(title);
        }
    }

    public Kit getCurrentKit() {
        return currentKit;
    }
}

package net.multitask.ffa;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

/** 15-minute rotation: teleport, protection, title roulette, kit swap. */
public final class RotationManager {

    private final MultiTaskFFA plugin;
    private final KitManager kits;
    private final Random random = new Random();

    private BukkitTask timer;
    private BukkitTask roulette;
    private int secondsLeft;
    private long protectedUntil;
    private boolean running;

    public RotationManager(MultiTaskFFA plugin, KitManager kits) {
        this.plugin = plugin;
        this.kits = kits;
    }

    // ------------------------------------------------------------------ lifecycle

    public void start() {
        stop();
        secondsLeft = interval();

        List<Kit> pool = kits.enabled();
        if (kits.getCurrent() == null && !pool.isEmpty()) {
            Kit initial = pool.get(random.nextInt(pool.size()));
            kits.setCurrent(initial);
            for (Player player : Bukkit.getOnlinePlayers()) {
                kits.applyKit(player, initial);
            }
        }
        timer = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
        if (roulette != null) {
            roulette.cancel();
            roulette = null;
        }
        running = false;
    }

    /** Called after /ffa reload so a shortened interval takes effect. */
    public void reloadSettings() {
        secondsLeft = Math.min(secondsLeft, interval());
    }

    public boolean isProtected() {
        return System.currentTimeMillis() < protectedUntil;
    }

    public int getSecondsLeft() {
        return secondsLeft;
    }

    private int interval() {
        return Math.max(10, plugin.getConfig().getInt("rotation-seconds", 900));
    }

    // ------------------------------------------------------------------ timer

    private void tick() {
        if (running) {
            return;
        }
        secondsLeft--;
        if (secondsLeft <= 0) {
            rotateNow();
            return;
        }
        if (plugin.getConfig().getBoolean("actionbar-timer", true)) {
            Component bar = Text.parse(Text.replace(
                    plugin.getConfig().getString("messages.rotation-actionbar", ""),
                    "time", Text.mmss(secondsLeft)));
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.sendActionBar(bar);
            }
        }
    }

    // ------------------------------------------------------------------ rotation

    public void rotateNow() {
        if (running) {
            return;
        }
        final List<Kit> pool = kits.enabled();
        if (pool.isEmpty()) {
            plugin.getLogger().warning("Rotation skipped: no enabled kits in config.yml.");
            return;
        }
        running = true;

        final Kit previous = kits.getCurrent();
        List<Kit> candidates = new ArrayList<>(pool);
        if (candidates.size() > 1 && previous != null) {
            candidates.removeIf(kit -> kit.getId().equals(previous.getId()));
        }
        final Kit target = candidates.get(random.nextInt(candidates.size()));

        FileConfiguration cfg = plugin.getConfig();
        final int steps = Math.max(3, cfg.getInt("roulette.steps", 12));
        final int stepTicks = Math.max(1, cfg.getInt("roulette.step-ticks", 3));
        long rouletteMillis = (long) steps * stepTicks * 50L;
        long protectMillis = cfg.getInt("protection-seconds", 4) * 1000L;
        protectedUntil = System.currentTimeMillis() + Math.max(protectMillis, rouletteMillis + 1000L);

        teleportAll();

        roulette = new BukkitRunnable() {
            private int step = 0;

            @Override
            public void run() {
                if (step >= steps) {
                    cancel();
                    finish(target);
                    return;
                }
                Kit shown = pool.get(random.nextInt(pool.size()));
                showTitle(shown, false, stepTicks);
                step++;
            }
        }.runTaskTimer(plugin, 0L, stepTicks);
    }

    private void teleportAll() {
        Location spawn = plugin.getSpawn();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.leaveVehicle();
            player.teleport(spawn);
            player.setFallDistance(0f);
            player.setVelocity(new Vector(0, 0, 0));
        }
    }

    private void finish(Kit target) {
        kits.setCurrent(target);
        boolean heal = plugin.getConfig().getBoolean("heal-on-rotate", true);
        for (Player player : Bukkit.getOnlinePlayers()) {
            kits.applyKit(player, target);
            if (heal) {
                kits.heal(player);
            }
        }
        showTitle(target, true, 0);
        Bukkit.broadcast(plugin.msg("kit-chosen", "kit", target.getName()));

        secondsLeft = interval();
        roulette = null;
        running = false;
    }

    private void showTitle(Kit kit, boolean chosen, int stepTicks) {
        String subRaw = plugin.getConfig().getString(
                chosen ? "messages.chosen-subtitle" : "messages.roulette-subtitle", "");
        Component subtitle = Text.parse(Text.replace(subRaw, "kit", kit.getName()));
        Title.Times times = chosen
                ? Title.Times.times(Duration.ofMillis(100), Duration.ofSeconds(3), Duration.ofMillis(500))
                : Title.Times.times(Duration.ZERO, Duration.ofMillis(stepTicks * 50L + 100L), Duration.ZERO);
        Title title = Title.title(kit.title(), subtitle, times);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(title);
            if (chosen) {
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            } else {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
            }
        }
    }
}

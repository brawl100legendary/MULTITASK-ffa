package net.multitask.ffa;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/** Coin balances (persisted in coins.yml) and the killer -> victim reward cooldown. */
public final class CoinManager {

    private final MultiTaskFFA plugin;
    private final Map<UUID, Integer> balances = new HashMap<>();
    /** killer -> (victim -> last reward time in millis). */
    private final Map<UUID, Map<UUID, Long>> killCooldowns = new HashMap<>();
    private File file;
    private boolean dirty;

    public CoinManager(MultiTaskFFA plugin) {
        this.plugin = plugin;
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "coins.yml");
        balances.clear();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("balances");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            try {
                balances.put(UUID.fromString(key), Math.max(0, section.getInt(key)));
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Ignoring invalid UUID in coins.yml: " + key);
            }
        }
    }

    public void save() {
        if (!dirty || file == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Integer> entry : balances.entrySet()) {
            yaml.set("balances." + entry.getKey(), entry.getValue());
        }
        try {
            plugin.getDataFolder().mkdirs();
            yaml.save(file);
            dirty = false;
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save coins.yml: " + ex.getMessage());
        }
        cleanupCooldowns();
    }

    public int get(UUID uuid) {
        return balances.getOrDefault(uuid, 0);
    }

    public void set(UUID uuid, int amount) {
        balances.put(uuid, Math.max(0, amount));
        dirty = true;
    }

    public void add(UUID uuid, int amount) {
        set(uuid, get(uuid) + amount);
    }

    /** Takes coins if the balance is high enough; returns false (and changes nothing) otherwise. */
    public boolean take(UUID uuid, int amount) {
        int balance = get(uuid);
        if (balance < amount) {
            return false;
        }
        set(uuid, balance - amount);
        return true;
    }

    /**
     * Awards the kill reward unless the killer already got paid for this victim inside the cooldown window.
     *
     * @return coins awarded (0 while on cooldown)
     */
    public int rewardKill(UUID killer, UUID victim) {
        int reward = plugin.getConfig().getInt("coins.kill-reward", 10);
        long cooldownMillis = plugin.getConfig().getLong("coins.kill-cooldown-seconds", 180L) * 1000L;
        long now = System.currentTimeMillis();

        Map<UUID, Long> perVictim = killCooldowns.computeIfAbsent(killer, k -> new HashMap<>());
        Long last = perVictim.get(victim);
        if (last != null && now - last < cooldownMillis) {
            return 0;
        }
        perVictim.put(victim, now);
        if (reward > 0) {
            add(killer, reward);
        }
        return Math.max(0, reward);
    }

    private void cleanupCooldowns() {
        long cooldownMillis = plugin.getConfig().getLong("coins.kill-cooldown-seconds", 180L) * 1000L;
        long now = System.currentTimeMillis();
        killCooldowns.values().forEach(map -> map.values().removeIf(time -> now - time >= cooldownMillis));
        killCooldowns.values().removeIf(Map::isEmpty);
    }
}

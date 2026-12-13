package net.multitask.ffa;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CoinManager {

    private final MultiTaskFFA plugin;
    private final Map<UUID, Integer> balances = new HashMap<>();
    private final Map<UUID, Map<UUID, Long>> killCooldowns = new HashMap<>();
    private File dataFile;
    private FileConfiguration dataConfig;

    public CoinManager(MultiTaskFFA plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        balances.clear();
        dataFile = new File(plugin.getDataFolder(), "balances.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("Cannot create balances.yml: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        if (dataConfig.isConfigurationSection("players")) {
            for (String key : dataConfig.getConfigurationSection("players").getKeys(false)) {
                try {
                    balances.put(UUID.fromString(key), dataConfig.getInt("players." + key, 0));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    public void save() {
        if (dataConfig == null || dataFile == null) return;
        dataConfig.set("players", null);
        for (Map.Entry<UUID, Integer> entry : balances.entrySet()) {
            dataConfig.set("players." + entry.getKey(), entry.getValue());
        }
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Cannot save balances.yml: " + e.getMessage());
        }
    }

    public int getCoins(UUID uuid) {
        return balances.getOrDefault(uuid, 0);
    }

    public void setCoins(UUID uuid, int amount) {
        balances.put(uuid, Math.max(0, amount));
        save();
    }

    public void addCoins(UUID uuid, int amount) {
        setCoins(uuid, getCoins(uuid) + amount);
    }

    public boolean takeCoins(UUID uuid, int amount) {
        int current = getCoins(uuid);
        if (current < amount) return false;
        setCoins(uuid, current - amount);
        return true;
    }

    public boolean canEarnKillReward(UUID killer, UUID victim, long cooldownMillis) {
        long now = System.currentTimeMillis();
        Map<UUID, Long> perVictim = killCooldowns.computeIfAbsent(killer, k -> new HashMap<>());
        Long last = perVictim.get(victim);
        if (last != null && (now - last) < cooldownMillis) {
            return false;
        }
        perVictim.put(victim, now);
        return true;
    }
}

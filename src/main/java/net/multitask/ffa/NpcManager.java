package net.multitask.ffa;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class NpcManager {

    private final MultiTaskFFA plugin;
    private final SkinApplier skinApplier;
    private final Map<String, NpcData> npcs = new HashMap<>();
    private final Map<UUID, String> entityToNpcId = new HashMap<>();
    private File file;
    private FileConfiguration config;

    public NpcManager(MultiTaskFFA plugin, SkinApplier skinApplier) {
        this.plugin = plugin;
        this.skinApplier = skinApplier;
        load();
    }

    public void load() {
        removeSpawnedEntities();
        npcs.clear();
        entityToNpcId.clear();

        file = new File(plugin.getDataFolder(), "npcs.yml");
        if (!file.exists()) {
            try {
                file.getParentFile().mkdirs();
                file.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("Cannot create npcs.yml: " + e.getMessage());
            }
        }
        config = YamlConfiguration.loadConfiguration(file);

        ConfigurationSection sec = config.getConfigurationSection("npcs");
        if (sec == null) {
            return;
        }

        for (String id : sec.getKeys(false)) {
            ConfigurationSection n = sec.getConfigurationSection(id);
            if (n == null) continue;

            String worldName = n.getString("world", "world");
            World world = Bukkit.getWorld(worldName);
            if (world == null) continue;

            Location loc = new Location(
                    world,
                    n.getDouble("x"),
                    n.getDouble("y"),
                    n.getDouble("z"),
                    (float) n.getDouble("yaw"),
                    (float) n.getDouble("pitch")
            );
            String skinUrl = n.getString("skin-url", "");
            String model = n.getString("model", "CLASSIC");
            String name = n.getString("name", "&6&lFFA Шоп");

            NpcData data = new NpcData(id, name, skinUrl, model, loc, null);
            npcs.put(id.toLowerCase(), data);
            spawnEntity(data);
        }
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("npcs", null);
        for (NpcData data : npcs.values()) {
            String base = "npcs." + data.id();
            Location loc = data.location();
            config.set(base + ".world", loc.getWorld() != null ? loc.getWorld().getName() : "world");
            config.set(base + ".x", loc.getX());
            config.set(base + ".y", loc.getY());
            config.set(base + ".z", loc.getZ());
            config.set(base + ".yaw", loc.getYaw());
            config.set(base + ".pitch", loc.getPitch());
            config.set(base + ".skin-url", data.skinUrl());
            config.set(base + ".model", data.model());
            config.set(base + ".name", data.name());
        }
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Cannot save npcs.yml: " + e.getMessage());
        }
    }

    public void spawnNpc(String id, Location location, String skinUrl) {
        String key = id.toLowerCase();
        removeNpc(key);

        String defaultSkin = (skinUrl != null && !skinUrl.isBlank())
                ? skinUrl
                : plugin.getConfig().getString("npc.default-skin-url", "");
        String model = plugin.getConfig().getString("npc.default-model", "CLASSIC");
        String name = plugin.getConfig().getString("npc.default-name", "&6&lFFA Магазин");

        NpcData data = new NpcData(id, name, defaultSkin, model, location.clone(), null);
        npcs.put(key, data);
        spawnEntity(data);
        save();
    }

    public boolean setSkin(String id, String skinUrl) {
        NpcData data = npcs.get(id.toLowerCase());
        if (data == null) return false;
        data.setSkinUrl(skinUrl);
        if (data.entity() != null && data.entity().isValid()) {
            skinApplier.applySkinUrl(data.entity(), data.id(), skinUrl, data.model());
        } else {
            spawnEntity(data);
        }
        save();
        return true;
    }

    public boolean moveNpc(String id, Location newLoc) {
        NpcData data = npcs.get(id.toLowerCase());
        if (data == null) return false;
        data.setLocation(newLoc.clone());
        if (data.entity() != null && data.entity().isValid()) {
            data.entity().teleport(newLoc);
        } else {
            spawnEntity(data);
        }
        save();
        return true;
    }

    public boolean removeNpc(String id) {
        NpcData data = npcs.remove(id.toLowerCase());
        if (data == null) return false;
        if (data.entity() != null) {
            entityToNpcId.remove(data.entity().getUniqueId());
            if (data.entity().isValid()) {
                data.entity().remove();
            }
        }
        save();
        return true;
    }

    public void removeSpawnedEntities() {
        for (NpcData data : npcs.values()) {
            if (data.entity() != null && data.entity().isValid()) {
                data.entity().remove();
            }
        }
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (isShopNpc(entity)) {
                    entity.remove();
                }
            }
        }
    }

    public boolean isShopNpc(Entity entity) {
        if (entity == null) return false;
        Byte flag = entity.getPersistentDataContainer().get(plugin.getKeys().shopNpc, PersistentDataType.BYTE);
        return flag != null && flag == (byte) 1;
    }

    public void lockNpcPosition(LivingEntity entity) {
        if (entity == null || !entity.isValid()) return;
        String id = entityToNpcId.get(entity.getUniqueId());
        if (id == null) return;
        NpcData data = npcs.get(id.toLowerCase());
        if (data != null && data.location().getWorld() != null) {
            entity.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
            if (entity.getLocation().distanceSquared(data.location()) > 0.0004) {
                entity.teleport(data.location());
            }
        }
    }

    private void spawnEntity(NpcData data) {
        Location loc = data.location();
        if (loc.getWorld() == null) return;

        LivingEntity living;
        try {
            living = (LivingEntity) loc.getWorld().spawnEntity(loc, EntityType.MANNEQUIN);
        } catch (Throwable ignored) {
            ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
            stand.setArms(true);
            stand.setBasePlate(false);
            living = stand;
        }

        living.customName(Text.color(data.name()));
        living.setCustomNameVisible(true);
        living.setInvulnerable(true);
        living.setGravity(false);
        living.setSilent(true);
        living.setCollidable(false);
        living.setAI(false);
        living.setRemoveWhenFarAway(false);
        living.getPersistentDataContainer().set(plugin.getKeys().shopNpc, PersistentDataType.BYTE, (byte) 1);
        living.getPersistentDataContainer().set(plugin.getKeys().npcId, PersistentDataType.STRING, data.id());

        data.setEntity(living);
        entityToNpcId.put(living.getUniqueId(), data.id());

        if (data.skinUrl() != null && !data.skinUrl().isBlank()) {
            skinApplier.applySkinUrl(living, data.id(), data.skinUrl(), data.model());
        }
    }

    private static final class NpcData {
        private final String id;
        private final String name;
        private String skinUrl;
        private final String model;
        private Location location;
        private LivingEntity entity;

        private NpcData(String id, String name, String skinUrl, String model, Location location, LivingEntity entity) {
            this.id = id;
            this.name = name;
            this.skinUrl = skinUrl;
            this.model = model;
            this.location = location;
            this.entity = entity;
        }

        public String id() { return id; }
        public String name() { return name; }
        public String skinUrl() { return skinUrl; }
        public void setSkinUrl(String skinUrl) { this.skinUrl = skinUrl; }
        public String model() { return model; }
        public Location location() { return location; }
        public void setLocation(Location location) { this.location = location; }
        public LivingEntity entity() { return entity; }
        public void setEntity(LivingEntity entity) { this.entity = entity; }
    }
}

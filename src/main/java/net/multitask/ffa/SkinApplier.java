package net.multitask.ffa;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mannequin;

import java.net.URL;
import java.util.UUID;

public final class SkinApplier {

    private final MultiTaskFFA plugin;

    public SkinApplier(MultiTaskFFA plugin) {
        this.plugin = plugin;
    }

    public void applySkinUrl(LivingEntity entity, String npcId, String skinUrl, String model) {
        if (entity == null || skinUrl == null || skinUrl.isBlank()) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                UUID profileId = UUID.nameUUIDFromBytes(("multitask_npc_" + npcId).getBytes());
                PlayerProfile profile = Bukkit.createProfile(profileId, truncateName("NPC_" + npcId));
                profile.getTextures().setSkin(new URL(skinUrl));

                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!entity.isValid() || entity.isDead()) {
                        return;
                    }
                    if (entity instanceof Mannequin mannequin) {
                        mannequin.setPlayerProfile(profile);
                    } else {
                        for (ProfileProperty prop : profile.getProperties()) {
                            entity.getPersistentDataContainer().set(
                                    plugin.getKeys().npcId,
                                    org.bukkit.persistence.PersistentDataType.STRING,
                                    npcId
                            );
                            break;
                        }
                    }
                });
            } catch (Exception ex) {
                plugin.getLogger().warning("Failed to apply NPC skin URL for '" + npcId + "': " + ex.getMessage());
            }
        });
    }

    private String truncateName(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "ShopNPC";
        }
        return raw.length() > 16 ? raw.substring(0, 16) : raw;
    }
}

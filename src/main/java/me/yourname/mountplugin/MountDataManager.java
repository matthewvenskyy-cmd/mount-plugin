    package me.yourname.mountplugin;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MountDataManager {
    
    private final MountPlugin plugin;
    private final File dataFile;
    private FileConfiguration dataConfig;
    
    private final Map<String, String> glowTeams = new HashMap<>();
    
    public MountDataManager(MountPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "mounts.yml");
        loadData();
    }
    
    private void loadData() {
        if (!dataFile.exists()) {
            plugin.getDataFolder().mkdirs();
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Could not create mounts.yml!");
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }
    
    public void saveAll() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save mounts.yml!");
        }
    }
    
    private String getKey(Player player, LivingEntity mount) {
        return player.getUniqueId().toString() + "." + mount.getUniqueId().toString();
    }
    
    private String getKey(Player player, UUID mountUUID) {
        return player.getUniqueId().toString() + "." + mountUUID.toString();
    }
    
    public boolean isTamed(Player player, LivingEntity mount) {
        String key = getKey(player, mount);
        return dataConfig.getBoolean(key + ".tamed", false);
    }
    
    public void setTamed(Player player, LivingEntity mount) {
        String key = getKey(player, mount);
        dataConfig.set(key + ".tamed", true);
        dataConfig.set(key + ".type", mount.getType().name());
        saveAll();
    }
    
    public boolean hasSaddle(Player player, LivingEntity mount) {
        String key = getKey(player, mount);
        return dataConfig.getBoolean(key + ".saddle", false);
    }
    
    public void setSaddle(Player player, LivingEntity mount, boolean hasSaddle) {
        String key = getKey(player, mount);
        dataConfig.set(key + ".saddle", hasSaddle);
        saveAll();
    }
    
    public boolean hasArmor(Player player, LivingEntity mount) {
        String key = getKey(player, mount);
        return dataConfig.getBoolean(key + ".armor", false);
    }
    
    public void setArmor(Player player, LivingEntity mount, boolean hasArmor) {
        String key = getKey(player, mount);
        dataConfig.set(key + ".armor", hasArmor);
        saveAll();
    }
    
    public String getArmorType(Player player, LivingEntity mount) {
        String key = getKey(player, mount);
        return dataConfig.getString(key + ".armorType", "NONE");
    }
    
    public void setArmorType(Player player, LivingEntity mount, String armorType) {
        String key = getKey(player, mount);
        dataConfig.set(key + ".armorType", armorType);
        saveAll();
    }
    
    // Glow team tracking
    public void setGlowTeam(Player owner, LivingEntity mount, String teamName) {
        String key = owner.getUniqueId().toString() + "_" + mount.getUniqueId().toString();
        glowTeams.put(key, teamName);
    }
    
    public String getGlowTeam(Player owner, LivingEntity mount) {
        String key = owner.getUniqueId().toString() + "_" + mount.getUniqueId().toString();
        return glowTeams.get(key);
    }
    
    public void removeGlowTeam(Player owner, LivingEntity mount) {
        String key = owner.getUniqueId().toString() + "_" + mount.getUniqueId().toString();
        glowTeams.remove(key);
    }
    
    // Get tamed mount data for menu
    public TamedMountData getTamedData(Player player, LivingEntity mount) {
        String key = getKey(player, mount);
        if (!dataConfig.getBoolean(key + ".tamed", false)) {
            return null;
        }
        
        TamedMountData data = new TamedMountData();
        data.hasSaddle = dataConfig.getBoolean(key + ".saddle", false);
        data.hasArmor = dataConfig.getBoolean(key + ".armor", false);
        data.armorType = dataConfig.getString(key + ".armorType", "NONE");
        return data;
    }
    
    // Update mount equipment from menu
    public void updateMountEquipment(Player player, UUID mountUUID, ItemStack saddle, ItemStack armor) {
        String key = getKey(player, mountUUID);
        
        boolean hasSaddle = saddle != null && saddle.getType() == Material.SADDLE;
        dataConfig.set(key + ".saddle", hasSaddle);
        
        boolean hasArmor = armor != null && isArmorItem(armor.getType());
        dataConfig.set(key + ".armor", hasArmor);
        if (hasArmor) {
            dataConfig.set(key + ".armorType", armor.getType().name());
        } else {
            dataConfig.set(key + ".armorType", "NONE");
        }
        
        saveAll();
    }
    
    private boolean isArmorItem(Material material) {
        return material == Material.LEATHER_HORSE_ARMOR ||
               material == Material.IRON_HORSE_ARMOR ||
               material == Material.GOLDEN_HORSE_ARMOR ||
               material == Material.DIAMOND_HORSE_ARMOR;
    }
    
    // Data class with getter methods for MountMenu compatibility
    public static class TamedMountData {
        public boolean hasSaddle = false;
        public boolean hasArmor = false;
        public String armorType = "NONE";
        
        // Getter methods required by MountMenu
        public boolean getSaddle() {
            return hasSaddle;
        }
        
        public boolean getArmor() {
            return hasArmor;
        }
        
        public String getArmorType() {
            return armorType;
        }
    }
}

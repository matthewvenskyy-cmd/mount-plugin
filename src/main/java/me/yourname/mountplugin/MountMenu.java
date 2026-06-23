package me.yourname.mountplugin;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Arrays;

public class MountMenu {
    
    private final MountPlugin plugin;
    private final Player player;
    private final LivingEntity mount;
    private final MountDataManager dataManager;
    private Inventory inventory;
    
    public static final String MENU_TITLE = "§6Mount Equipment";
    
    public MountMenu(MountPlugin plugin, Player player, LivingEntity mount, MountDataManager dataManager) {
        this.plugin = plugin;
        this.player = player;
        this.mount = mount;
        this.dataManager = dataManager;
    }
    
    public void open() {
        inventory = Bukkit.createInventory(null, 27, MENU_TITLE);
        
        // Get current mount data
        MountDataManager.TamedMountData data = dataManager.getTamedData(player, mount);
        
        // Slot 11 - Saddle slot
        if (data != null && data.hasSaddle) {
            inventory.setItem(11, new ItemStack(Material.SADDLE));
        } else {
            inventory.setItem(11, createPlaceholder(Material.GRAY_STAINED_GLASS_PANE, "§7Saddle Slot", "§8Place a saddle here"));
        }
        
        // Slot 15 - Armor slot
        if (data != null && data.hasArmor && !data.armorType.equals("NONE")) {
            try {
                Material armorMat = Material.valueOf(data.armorType);
                inventory.setItem(15, new ItemStack(armorMat));
            } catch (Exception e) {
                inventory.setItem(15, createPlaceholder(Material.GRAY_STAINED_GLASS_PANE, "§7Armor Slot", "§8Place horse armor here"));
            }
        } else {
            inventory.setItem(15, createPlaceholder(Material.GRAY_STAINED_GLASS_PANE, "§7Armor Slot", "§8Place horse armor here"));
        }
        
        // Slot 13 - Mount info
        ItemStack info = createInfoItem();
        inventory.setItem(13, info);
        
        // Fill borders
        ItemStack border = createPlaceholder(Material.BLACK_STAINED_GLASS_PANE, " ", null);
        for (int i = 0; i < 27; i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, border);
            }
        }
        
        // Clear the actual slots for items
        if (data == null || !data.hasSaddle) {
            inventory.setItem(11, null);
        }
        if (data == null || !data.hasArmor) {
            inventory.setItem(15, null);
        }
        
        player.openInventory(inventory);
    }
    
    private ItemStack createPlaceholder(Material material, String name, String lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null) {
                meta.setLore(Arrays.asList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }
    
    private ItemStack createInfoItem() {
        ItemStack item = new ItemStack(Material.NAME_TAG);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§6" + mount.getType().name());
            String ability = MountAbilities.getAbilityDescription(mount);
            meta.setLore(Arrays.asList(
                "§7Type: §f" + mount.getType().name(),
                "§7Health: §c" + (int)mount.getHealth() + "§7/§c" + (int)mount.getMaxHealth(),
                "§7Ability: §e" + ability,
                "",
                "§8Place saddle in left slot",
                "§8Place armor in right slot"
            ));
            item.setItemMeta(meta);
        }
        return item;
    }
    
    public LivingEntity getMount() {
        return mount;
    }
    
    public Player getPlayer() {
        return player;
    }
}

package me.yourname.mountplugin;

import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MenuListener implements Listener
{

    
    private final MountPlugin plugin;
    private final MountDataManager dataManager;
    
    // Track which mount each player has open in menu
    private final Map<UUID, UUID> openMenus = new HashMap<>();
    
    public MenuListener(MountPlugin plugin, MountDataManager dataManager) {
        this.plugin = plugin;
        this.dataManager = dataManager;
    }
    
    public void trackMenu(Player player, LivingEntity mount)
    {
        openMenus.put(player.getUniqueId(), mount.getUniqueId());
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event)
    {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        
        String title = event.getView().getTitle();
        if (!title.equals(MountMenu.MENU_TITLE)) return;
        
        int slot = event.getRawSlot();
        
        // Allow interaction only with slots 11 (saddle) and 15 (armor)
        if (slot == 11 || slot == 15) {
            // Allow normal inventory interaction for these slots
            return;
        }
        
        // Block clicking on other slots in the menu
        if (slot >= 0 && slot < 27) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event)
    {
        if (!(event.getPlayer() instanceof Player player)) return;
        
        String title = event.getView().getTitle();
        if (!title.equals(MountMenu.MENU_TITLE)) return;
        
        UUID mountUUID = openMenus.remove(player.getUniqueId());
        if (mountUUID == null) return;
        
        Inventory inv = event.getInventory();
        
        // Get items from slots
        ItemStack saddleItem = inv.getItem(11);
        ItemStack armorItem = inv.getItem(15);
        
        // Update mount equipment data
        dataManager.updateMountEquipment(player, mountUUID, saddleItem, armorItem);
        
        // Return non-equipment items to player
        if (saddleItem != null && saddleItem.getType() != Material.SADDLE) {
            returnItem(player, saddleItem);
            saddleItem = null;
        }
        
        if (armorItem != null && !isHorseArmor(armorItem.getType())) {
            returnItem(player, armorItem);
            armorItem = null;
        }
    }
    
    private boolean isHorseArmor(Material material)
    {
        return material == Material.LEATHER_HORSE_ARMOR ||
               material == Material.IRON_HORSE_ARMOR ||
               material == Material.GOLDEN_HORSE_ARMOR ||
               material == Material.DIAMOND_HORSE_ARMOR;
    }
    
    private void returnItem(Player player, ItemStack item) {
        HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        if (!leftover.isEmpty()) {
            // Drop items that don't fit
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }
    }
}

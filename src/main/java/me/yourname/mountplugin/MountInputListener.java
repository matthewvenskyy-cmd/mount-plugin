package me.yourname.mountplugin;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.lang.reflect.Method;

public class MountInputListener implements Listener {
    
    private final MountPlugin plugin;
    private final MountManager mountManager;
    private final MountDataManager dataManager;
    
    private Method getCurrentInputMethod;
    private Method isForwardMethod;
    private Method isBackwardMethod;
    private Method isLeftMethod;
    private Method isRightMethod;
    private Method isJumpMethod;
    private boolean reflectionAvailable = false;
    
    public MountInputListener(MountPlugin plugin, MountManager mountManager, MountDataManager dataManager) {
        this.plugin = plugin;
        this.mountManager = mountManager;
        this.dataManager = dataManager;
        
        initReflection();
        Bukkit.getScheduler().runTaskTimer(plugin, this::checkAllMountedPlayers, 1L, 1L);
    }
    
    private void initReflection() {
        try {
            getCurrentInputMethod = Player.class.getMethod("getCurrentInput");
            Class<?> inputClass = getCurrentInputMethod.getReturnType();
            isForwardMethod = inputClass.getMethod("isForward");
            isBackwardMethod = inputClass.getMethod("isBackward");
            isLeftMethod = inputClass.getMethod("isLeft");
            isRightMethod = inputClass.getMethod("isRight");
            isJumpMethod = inputClass.getMethod("isJump");
            
            reflectionAvailable = true;
            plugin.getLogger().info("Mount control: Full WASD support enabled!");
        } catch (Exception e) {
            reflectionAvailable = false;
            plugin.getLogger().warning("Mount control: Paper getCurrentInput() not available.");
            plugin.getLogger().warning("Update to Paper 1.21.1 build 119+ for full WASD control.");
        }
    }
    
    private void checkAllMountedPlayers() {
        if (!reflectionAvailable) {
            return;
        }
        
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!mountManager.isPlayerMounted(player)) {
                continue;
            }
            
            MountManager.MountSession session = mountManager.getActiveMount(player);
            if (session == null) continue;
            
            LivingEntity mount = session.getMount();
            if (mount == null) continue;
            if (mount instanceof Player) continue;
            if (!dataManager.isTamed(player, mount)) continue;
            if (!dataManager.hasSaddle(player, mount)) continue;
            
            try {
                Object input = getCurrentInputMethod.invoke(player);
                boolean forward = (Boolean) isForwardMethod.invoke(input);
                boolean backward = (Boolean) isBackwardMethod.invoke(input);
                boolean left = (Boolean) isLeftMethod.invoke(input);
                boolean right = (Boolean) isRightMethod.invoke(input);
                boolean jump = (Boolean) isJumpMethod.invoke(input);
                
                mountManager.setPlayerInput(player, forward, backward, left, right, jump);
            } catch (Exception e) {
                // Silent fail
            }
        }
    }
    
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        
        if (!mountManager.isPlayerMounted(player)) {
            return;
        }
        
        MountManager.MountSession session = mountManager.getActiveMount(player);
        if (session == null) return;
        
        LivingEntity mount = session.getMount();
        if (mount == null) return;
        if (mount instanceof Player) return;
        if (!dataManager.isTamed(player, mount)) return;
        if (!dataManager.hasSaddle(player, mount)) return;
        
        if (player.getInventory().getItemInMainHand().getType() != Material.AIR) {
            return;
        }
        
        event.setCancelled(true);
        mountManager.useSpecialAbility(player);
    }

    // Also trigger abilities when right-clicking on entities (for long-range targeting)
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;

        Player player = event.getPlayer();

        if (!mountManager.isPlayerMounted(player)) {
            return;
        }

        MountManager.MountSession session = mountManager.getActiveMount(player);
        if (session == null) return;

        LivingEntity mount = session.getMount();
        if (mount == null) return;
        if (mount instanceof Player) return;
        if (!dataManager.isTamed(player, mount)) return;
        if (!dataManager.hasSaddle(player, mount)) return;

        // Only trigger ability if hand is empty and not sneaking (sneaking opens menu)
        if (player.getInventory().getItemInMainHand().getType() != Material.AIR) {
            return;
        }
        if (player.isSneaking()) {
            return;
        }

        // Don't trigger if clicking on the mount itself
        if (event.getRightClicked().equals(mount)) {
            return;
        }

        event.setCancelled(true);
        mountManager.useSpecialAbility(player);
    }
}

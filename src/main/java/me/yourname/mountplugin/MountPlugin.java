package me.yourname.mountplugin;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public class MountPlugin extends JavaPlugin {
    
    private MountManager mountManager;
    private MountDataManager dataManager;
    
    @Override
    public void onEnable() {
        // Initialize data manager
        dataManager = new MountDataManager(this);
        
        // Initialize mount manager
        mountManager = new MountManager(this, dataManager);
        
        // Create listeners
        MountListener mountListener = new MountListener(this, mountManager, dataManager);
        MenuListener menuListener = new MenuListener(this, dataManager);
        MountInputListener inputListener = new MountInputListener(this, mountManager, dataManager);
        
        // Wire up menu listener to mount listener
        mountListener.setMenuListener(menuListener);
        
        // Register listeners
        Bukkit.getPluginManager().registerEvents(mountListener, this);
        Bukkit.getPluginManager().registerEvents(menuListener, this);
        Bukkit.getPluginManager().registerEvents(inputListener, this);

        getCommand("mount").setExecutor(new MountCommand(mountManager));
        getCommand("unmount").setExecutor(new UnmountCommand(mountManager));
        
        // Start movement task
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            mountManager.processMovement();
            mountManager.processTaming();
        }, 1L, 1L);
        
        getLogger().info("MountPlugin enabled! Right-click any creature to tame and ride it.");
    }
    
    @Override
    public void onDisable() {
        if (mountManager != null) {
            mountManager.dismountAll();
        }
        if (dataManager != null) {
            dataManager.saveAll();
        }
        getLogger().info("MountPlugin disabled!");
    }
    
    public MountManager getMountManager() {
        return mountManager;
    }
    
    public MountDataManager getDataManager() {
        return dataManager;
    }
}

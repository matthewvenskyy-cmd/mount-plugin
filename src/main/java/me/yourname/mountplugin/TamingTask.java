package me.yourname.mountplugin;

import org.bukkit.scheduler.BukkitRunnable;

public class TamingTask extends BukkitRunnable {
    
    private final MountManager mountManager;
    
    public TamingTask(MountManager mountManager) {
        this.mountManager = mountManager;
    }
    
    @Override
    public void run() {
        mountManager.processTaming();
    }
}

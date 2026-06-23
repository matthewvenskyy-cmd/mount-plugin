package me.yourname.mountplugin;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

public class MountCommand implements CommandExecutor {
    
    private final MountManager mountManager;
    
    public MountCommand(MountManager mountManager) {
        this.mountManager = mountManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can use this command!");
            return true;
        }
        
        if (mountManager.getActiveMount(player) != null) {
            player.sendMessage("§cYou are already mounted! Use /unmount or press SHIFT first.");
            return true;
        }
        
        RayTraceResult result = player.getWorld().rayTraceEntities(
            player.getEyeLocation(),
            player.getLocation().getDirection(),
            6.0,
            0.5,
            entity -> entity instanceof LivingEntity && entity != player && !entity.isDead()
        );
        
        if (result == null || result.getHitEntity() == null) {
            player.sendMessage("§cNo creature found! Look at a creature within 6 blocks and try again.");
            return true;
        }
        
        Entity entity = result.getHitEntity();
        if (!(entity instanceof LivingEntity mount)) {
            player.sendMessage("§cYou can only mount living creatures!");
            return true;
        }
        
        if (!mount.getPassengers().isEmpty()) {
            player.sendMessage("§cThis creature is already being ridden!");
            return true;
        }
        
        mountManager.startMount(player, mount);
        
        return true;
    }
}

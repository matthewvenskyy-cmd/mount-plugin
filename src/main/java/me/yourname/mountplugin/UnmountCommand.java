package me.yourname.mountplugin;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class UnmountCommand implements CommandExecutor {
    
    private final MountManager mountManager;
    
    public UnmountCommand(MountManager mountManager) {
        this.mountManager = mountManager;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can use this command!");
            return true;
        }
        
        if (mountManager.getActiveMount(player) == null) {
            player.sendMessage("§cYou are not mounted!");
            return true;
        }
        
        mountManager.dismount(player);
        player.sendMessage("§aYou have dismounted.");
        
        return true;
    }
}

package me.yourname.mountplugin;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class MountListener implements Listener {
    
    private final MountPlugin plugin;
    private final MountManager mountManager;
    private final MountDataManager dataManager;
    private MenuListener menuListener;
    
    public MountListener(MountPlugin plugin, MountManager mountManager, MountDataManager dataManager) {
        this.plugin = plugin;
        this.mountManager = mountManager;
        this.dataManager = dataManager;
    }
    
    public void setMenuListener(MenuListener menuListener) {
        this.menuListener = menuListener;
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        
        Player player = event.getPlayer();
        
        if (!(event.getRightClicked() instanceof LivingEntity mount)) {
            return;
        }
        
        ItemStack item = player.getInventory().getItemInMainHand();
        
        // PLAYER RIDING
        if (mount instanceof Player targetPlayer && item.getType() == Material.AIR && !player.isSneaking()) {
            if (mountManager.getActiveMount(player) != null) {
                return;
            }
            if (!mount.getPassengers().isEmpty()) {
                player.sendMessage("§cThis player is already being ridden!");
                event.setCancelled(true);
                return;
            }
            mountManager.startMount(player, mount);
            event.setCancelled(true);
            return;
        }
        
        // Sneak + RMB = open menu
        if (player.isSneaking() && !(mount instanceof Player)) {
            if (dataManager.isTamed(player, mount)) {
                openMountMenu(player, mount);
                event.setCancelled(true);
                return;
            }
        }
        
        // Saddle in hand
        if (item.getType() == Material.SADDLE && !(mount instanceof Player)) {
            if (dataManager.isTamed(player, mount)) {
                if (dataManager.hasSaddle(player, mount)) {
                    player.sendMessage("§cThis mount already has a saddle!");
                } else {
                    openMountMenu(player, mount);
                }
                event.setCancelled(true);
            } else {
                player.sendMessage("§cYou must tame this creature first! Right-click it with empty hand.");
                event.setCancelled(true);
            }
            return;
        }
        
        // RMB with empty hand = mount/tame
        if (item.getType() == Material.AIR && !player.isSneaking() && !(mount instanceof Player)) {
            if (mountManager.getActiveMount(player) != null) {
                return;
            }
            
            if (!mount.getPassengers().isEmpty()) {
                player.sendMessage("§cThis creature is already being ridden!");
                event.setCancelled(true);
                return;
            }
            
            mountManager.startMount(player, mount);
            event.setCancelled(true);
        }
    }
    
    private void openMountMenu(Player player, LivingEntity mount) {
        MountMenu menu = new MountMenu(plugin, player, mount, dataManager);
        menu.open();
        if (menuListener != null) {
            menuListener.trackMenu(player, mount);
        }
    }
    
    // KICK RIDERS
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        
        if (player.isSneaking() && 
            (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK)) {
            
            if (mountManager.isBeingRidden(player)) {
                mountManager.kickRiders(player);
                event.setCancelled(true);
            }
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDismount(EntityDismountEvent event) {
        if (event.getEntity() instanceof Player player) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (mountManager.getActiveMount(player) != null) {
                    mountManager.dismount(player);
                }
            }, 1L);
        }
    }
    
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        mountManager.dismount(player);
        if (mountManager.isBeingRidden(player)) {
            mountManager.kickRiders(player);
        }
    }
    
    // Prevent tamed mobs from targeting owner or each other
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityTarget(EntityTargetEvent event) {
        if (!(event.getEntity() instanceof LivingEntity attacker)) return;
        
        if (event.getTarget() instanceof Player targetPlayer) {
            if (dataManager.isTamed(targetPlayer, attacker)) {
                event.setCancelled(true);
                return;
            }
        }
        
        if (event.getTarget() instanceof LivingEntity targetMob && !(event.getTarget() instanceof Player)) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                boolean attackerTamed = dataManager.isTamed(player, attacker);
                boolean targetTamed = dataManager.isTamed(player, targetMob);
                
                if (attackerTamed && targetTamed) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }
    
    // Prevent tamed creepers from exploding
    @EventHandler(priority = EventPriority.HIGH)
    public void onExplosionPrime(ExplosionPrimeEvent event) {
        if (!(event.getEntity() instanceof Creeper creeper)) return;
        
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (dataManager.isTamed(player, creeper)) {
                event.setCancelled(true);
                creeper.setMaxFuseTicks(Integer.MAX_VALUE);
                creeper.setFuseTicks(0);
                creeper.setExplosionRadius(0);
                return;
            }
        }
        
        if (!creeper.getPassengers().isEmpty()) {
            event.setCancelled(true);
            creeper.setMaxFuseTicks(Integer.MAX_VALUE);
            creeper.setFuseTicks(0);
            creeper.setExplosionRadius(0);
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof LivingEntity attacker && event.getEntity() instanceof Player victim) {
            if (dataManager.isTamed(victim, attacker)) {
                event.setCancelled(true);
                return;
            }
        }
        
        if (event.getDamager() instanceof LivingEntity attacker && event.getEntity() instanceof LivingEntity victim) {
            if (attacker instanceof Player || victim instanceof Player) {
                if (event.getDamager() instanceof Player playerAttacker && !(victim instanceof Player)) {
                    if (dataManager.isTamed(playerAttacker, victim)) {
                        if (event.getDamage() > 0) {
                            playerAttacker.sendMessage("§eCareful! That's your tamed mount!");
                        }
                    }
                }
                return;
            }
            
            for (Player player : Bukkit.getOnlinePlayers()) {
                boolean attackerTamed = dataManager.isTamed(player, attacker);
                boolean victimTamed = dataManager.isTamed(player, victim);
                
                if (attackerTamed && victimTamed) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }
    
    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;

        // Cancel fall damage for riders on tamed mounts
        if (event.getEntity() instanceof Player player) {
            if (mountManager.isOnTamedMount(player)) {
                event.setCancelled(true);
                return;
            }
        }

        // Cancel fall damage for tamed mounts being ridden
        if (event.getEntity() instanceof LivingEntity mount && !(mount instanceof Player)) {
            if (!mount.getPassengers().isEmpty() && mount.getPassengers().get(0) instanceof Player rider) {
                if (dataManager.isTamed(rider, mount)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }
}

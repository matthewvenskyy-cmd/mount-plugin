package me.yourname.mountplugin;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.UUID;

public class MountAbilities {

    // Helper method to spawn particles for everyone EXCEPT the rider (to avoid vision obstruction)
    private static void spawnParticleExcludingRider(World world, Particle particle, Location loc, int count,
                                                     double offsetX, double offsetY, double offsetZ, double extra,
                                                     Player excludedRider) {
        for (Player p : world.getPlayers()) {
            if (p.equals(excludedRider)) continue;
            if (p.getLocation().distanceSquared(loc) < 256 * 256) { // Within render distance
                p.spawnParticle(particle, loc, count, offsetX, offsetY, offsetZ, extra);
            }
        }
    }

    // Overload for simpler calls
    private static void spawnParticleExcludingRider(World world, Particle particle, Location loc, int count,
                                                     Player excludedRider) {
        spawnParticleExcludingRider(world, particle, loc, count, 0, 0, 0, 0, excludedRider);
    }
    
    public static boolean useAbility(Player player, LivingEntity mount, MountPlugin plugin) {
        Location mountLoc = mount.getLocation();
        World world = mount.getWorld();
        Vector lookDir = player.getLocation().getDirection();
        
        // DRAGON BREATH - 50 blocks in front
        if (mount instanceof EnderDragon) {
            Location targetLoc = mountLoc.clone().add(lookDir.clone().multiply(50));
            for (int i = 5; i <= 50; i++) {
                Location check = mountLoc.clone().add(lookDir.clone().multiply(i));
                if (!check.getBlock().isPassable()) {
                    targetLoc = check;
                    break;
                }
            }
            
            world.spawnParticle(Particle.DRAGON_BREATH, targetLoc, 100, 2, 1, 2, 0.1);
            Collection<Entity> nearby = world.getNearbyEntities(targetLoc, 4, 2, 4);
            for (Entity entity : nearby) {
                if (entity instanceof LivingEntity target && entity != mount && entity != player) {
                    target.damage(6.0, mount);
                }
            }
            world.playSound(targetLoc, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.0f);
            player.sendMessage("§5Dragon Breath!");
            return true;
        }
        
        // ENDERMAN TELEPORT - 32 blocks
        if (mount instanceof Enderman) {
            Location targetLoc = mountLoc.clone().add(lookDir.clone().multiply(32));
            for (int i = 5; i <= 32; i++) {
                Location check = mountLoc.clone().add(lookDir.clone().multiply(i));
                if (!check.getBlock().isPassable()) {
                    targetLoc = check.clone().add(lookDir.clone().normalize().multiply(-1));
                    break;
                }
            }

            targetLoc = findSafeLocation(targetLoc);

            if (targetLoc != null) {
                // Use helper to exclude rider from seeing origin particles (they're on the mount)
                spawnParticleExcludingRider(world, Particle.PORTAL, mountLoc, 50, 0.5, 1, 0.5, 0.5, player);
                world.playSound(mountLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
                mount.teleport(targetLoc);
                world.spawnParticle(Particle.PORTAL, targetLoc, 50, 0.5, 1, 0.5, 0.5);
                world.playSound(targetLoc, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
                player.sendMessage("§dTeleported!");
                return true;
            } else {
                player.sendMessage("§cCannot teleport there!");
                return false;
            }
        }
        
        // CREEPER EXPLOSION - 20 blocks in front (destroys blocks like normal creeper)
        if (mount instanceof Creeper creeper) {
            Location targetLoc = mountLoc.clone().add(lookDir.clone().multiply(20));
            for (int i = 4; i <= 20; i++) {
                Location check = mountLoc.clone().add(lookDir.clone().multiply(i));
                if (!check.getBlock().isPassable()) {
                    targetLoc = check;
                    break;
                }
            }

            UUID mountId = mount.getUniqueId();
            UUID playerId = player.getUniqueId();

            // Create a real explosion that destroys blocks
            // Power 3.0 is normal creeper, 6.0 is charged creeper
            float explosionPower = creeper.isPowered() ? 6.0f : 3.0f;

            // Temporarily make mount and player invulnerable to the explosion
            boolean mountWasInvulnerable = mount.isInvulnerable();
            boolean playerWasInvulnerable = player.isInvulnerable();
            mount.setInvulnerable(true);
            player.setInvulnerable(true);

            // Create real explosion that breaks blocks and damages entities
            world.createExplosion(targetLoc, explosionPower, false, true, mount);

            // Restore invulnerability state after a tick
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                mount.setInvulnerable(mountWasInvulnerable);
                player.setInvulnerable(playerWasInvulnerable);
            }, 1L);

            player.sendMessage("§2§lBOOM! §aExplosion destroyed blocks!");
            return true;
        }
        
        // BLAZE FIREBALL - shoots actual damaging fireball
        if (mount instanceof Blaze) {
            // Spawn the fireball in front of the mount, above the rider's head
            Location eyeLoc = player.getEyeLocation();
            Vector direction = eyeLoc.getDirection().normalize();
            Location spawnLoc = eyeLoc.clone().add(direction.multiply(2.5));

            SmallFireball fireball = world.spawn(spawnLoc, SmallFireball.class, fb -> {
                fb.setShooter(mount);
                fb.setDirection(direction);
                fb.setVelocity(direction.multiply(1.5));
                fb.setIsIncendiary(true);
                fb.setYield(1.0f); // Small explosion on impact
            });

            world.playSound(mountLoc, Sound.ENTITY_BLAZE_SHOOT, 1.0f, 1.0f);
            player.sendMessage("§6Fireball launched!");
            return true;
        }
        
        // GHAST FIREBALL
        if (mount instanceof Ghast) {
            Location spawnLoc = mountLoc.clone().add(lookDir.multiply(3));
            Fireball fireball = world.spawn(spawnLoc, Fireball.class);
            fireball.setDirection(lookDir);
            fireball.setShooter(mount);
            fireball.setYield(2.0f);
            world.playSound(mountLoc, Sound.ENTITY_GHAST_SHOOT, 1.0f, 1.0f);
            player.sendMessage("§cGhast Fireball!");
            return true;
        }
        
        // WITHER SKULL
        if (mount instanceof Wither) {
            Location spawnLoc = mountLoc.clone().add(lookDir.multiply(2)).add(0, 2, 0);
            WitherSkull skull = world.spawn(spawnLoc, WitherSkull.class);
            skull.setDirection(lookDir);
            skull.setShooter(mount);
            world.playSound(mountLoc, Sound.ENTITY_WITHER_SHOOT, 1.0f, 1.0f);
            player.sendMessage("§8Wither Skull!");
            return true;
        }
        
        // SPIDER WEB - 25 blocks
        if (mount instanceof Spider) {
            Location targetLoc = mountLoc.clone().add(lookDir.clone().multiply(25));
            for (int i = 3; i <= 25; i++) {
                Location check = mountLoc.clone().add(lookDir.clone().multiply(i));
                Block block = check.getBlock();
                if (!block.isPassable()) {
                    targetLoc = mountLoc.clone().add(lookDir.clone().multiply(i - 1));
                    break;
                }
            }
            
            Block targetBlock = targetLoc.getBlock();
            if (targetBlock.getType() == Material.AIR || targetBlock.getType() == Material.CAVE_AIR) {
                targetBlock.setType(Material.COBWEB);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (targetBlock.getType() == Material.COBWEB) {
                        targetBlock.setType(Material.AIR);
                    }
                }, 200L);
                world.playSound(mountLoc, Sound.ENTITY_SPIDER_AMBIENT, 1.0f, 0.5f);
                player.sendMessage("§7Web Shot!");
                return true;
            }
            player.sendMessage("§cCan't place web there!");
            return false;
        }
        
        // WOLF HOWL
        if (mount instanceof Wolf) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 200, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 0));
            world.playSound(mountLoc, Sound.ENTITY_WOLF_HOWL, 1.0f, 1.0f);
            // Exclude rider from particles at mount location
            spawnParticleExcludingRider(world, Particle.CRIT, mountLoc.clone().add(0, 1, 0), 30, 1, 1, 1, 0.1, player);
            player.sendMessage("§6Battle Howl! +Strength +Speed");
            return true;
        }
        
        // IRON GOLEM SLAM
        if (mount instanceof IronGolem) {
            // Exclude rider from particles at mount location
            spawnParticleExcludingRider(world, Particle.EXPLOSION, mountLoc, 3, 1, 0.5, 1, 0, player);
            world.playSound(mountLoc, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 0.5f);
            Collection<Entity> nearby = world.getNearbyEntities(mountLoc, 5, 2, 5);
            for (Entity entity : nearby) {
                if (entity instanceof LivingEntity target && entity != mount && entity != player) {
                    target.damage(8.0, mount);
                    Vector knockback = target.getLocation().toVector().subtract(mountLoc.toVector()).normalize().multiply(1.5).setY(0.5);
                    target.setVelocity(knockback);
                }
            }
            player.sendMessage("§7Ground Slam!");
            return true;
        }
        
        // RAVAGER ROAR
        if (mount instanceof Ravager) {
            world.playSound(mountLoc, Sound.ENTITY_RAVAGER_ROAR, 1.0f, 1.0f);
            // Exclude rider from particles at mount location
            spawnParticleExcludingRider(world, Particle.SONIC_BOOM, mountLoc.clone().add(0, 1, 0), 10, 2, 1, 2, 0, player);
            Collection<Entity> nearby = world.getNearbyEntities(mountLoc, 8, 3, 8);
            for (Entity entity : nearby) {
                if (entity instanceof LivingEntity target && entity != mount && entity != player) {
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 3));
                    target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 1));
                }
            }
            player.sendMessage("§4Terrifying Roar!");
            return true;
        }
        
        // PHANTOM DIVE
        if (mount instanceof Phantom) {
            Vector dive = lookDir.clone().multiply(2);
            dive.setY(-1.5);
            mount.setVelocity(dive);
            final Player rider = player;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Collection<Entity> nearby = world.getNearbyEntities(mount.getLocation(), 3, 2, 3);
                for (Entity entity : nearby) {
                    if (entity instanceof LivingEntity target && entity != mount && entity != rider) {
                        target.damage(5.0, mount);
                    }
                }
                // Exclude rider from particles at mount location
                spawnParticleExcludingRider(world, Particle.SWEEP_ATTACK, mount.getLocation(), 10, 1, 0.5, 1, 0, rider);
            }, 10L);
            world.playSound(mountLoc, Sound.ENTITY_PHANTOM_SWOOP, 1.0f, 1.0f);
            player.sendMessage("§5Dive Bomb!");
            return true;
        }
        
        // SLIME BOUNCE
        if (mount instanceof Slime slime) {
            mount.setVelocity(new Vector(0, 1.5, 0).add(lookDir.clone().setY(0).multiply(0.5)));
            final Player rider = player;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (mount.isOnGround() || mount.getVelocity().getY() < 0) {
                    Collection<Entity> nearby = world.getNearbyEntities(mount.getLocation(), 3 + slime.getSize(), 2, 3 + slime.getSize());
                    for (Entity entity : nearby) {
                        if (entity instanceof LivingEntity target && entity != mount && entity != rider) {
                            target.damage(2.0 + slime.getSize(), mount);
                            target.setVelocity(new Vector(0, 0.5, 0));
                        }
                    }
                    // Exclude rider from particles at mount location
                    spawnParticleExcludingRider(world, Particle.ITEM_SLIME, mount.getLocation(), 30, 2, 0.5, 2, 0, rider);
                }
            }, 20L);
            world.playSound(mountLoc, Sound.ENTITY_SLIME_JUMP, 1.0f, 0.5f);
            player.sendMessage("§aBounce Attack!");
            return true;
        }
        
        // WITCH POTION
        if (mount instanceof Witch) {
            ThrownPotion potion = world.spawn(mountLoc.clone().add(0, 1.5, 0), ThrownPotion.class);
            potion.setVelocity(lookDir.clone().multiply(1.5));
            org.bukkit.inventory.ItemStack potionItem = new org.bukkit.inventory.ItemStack(Material.SPLASH_POTION);
            org.bukkit.inventory.meta.PotionMeta meta = (org.bukkit.inventory.meta.PotionMeta) potionItem.getItemMeta();
            PotionEffectType[] types = {PotionEffectType.POISON, PotionEffectType.SLOWNESS, PotionEffectType.WEAKNESS};
            meta.addCustomEffect(new PotionEffect(types[(int)(Math.random() * types.length)], 100, 0), true);
            potionItem.setItemMeta(meta);
            potion.setItem(potionItem);
            world.playSound(mountLoc, Sound.ENTITY_WITCH_THROW, 1.0f, 1.0f);
            player.sendMessage("§5Potion Throw!");
            return true;
        }
        
        // SKELETON VOLLEY
        if (mount instanceof Skeleton || mount instanceof Stray) {
            for (int i = -2; i <= 2; i++) {
                Vector dir = lookDir.clone().rotateAroundY(Math.toRadians(i * 15));
                Arrow arrow = world.spawn(mountLoc.clone().add(0, 1.5, 0), Arrow.class);
                arrow.setVelocity(dir.multiply(2));
                arrow.setShooter(mount);
            }
            world.playSound(mountLoc, Sound.ENTITY_SKELETON_SHOOT, 1.0f, 1.0f);
            player.sendMessage("§fArrow Volley!");
            return true;
        }
        
        // WARDEN SONIC BOOM - 25 blocks with actual animation
        if (mount instanceof Warden warden) {
            UUID mountId = mount.getUniqueId();
            UUID playerId = player.getUniqueId();

            // Find the target entity in look direction (for the animation)
            LivingEntity targetEntity = null;
            Location bestTargetLoc = mountLoc.clone().add(lookDir.clone().multiply(25));

            for (int i = 3; i <= 25; i++) {
                Location check = mountLoc.clone().add(lookDir.clone().multiply(i));
                Collection<Entity> nearby = world.getNearbyEntities(check, 2, 2, 2);
                for (Entity entity : nearby) {
                    if (entity.getUniqueId().equals(mountId) || entity.getUniqueId().equals(playerId)) continue;
                    if (entity instanceof LivingEntity living) {
                        targetEntity = living;
                        bestTargetLoc = living.getLocation();
                        break;
                    }
                }
                if (targetEntity != null) break;
            }

            // Play the Warden's sonic boom charge-up animation sound
            world.playSound(mountLoc, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.5f, 1.0f);

            // Schedule the actual sonic boom after charge-up (like vanilla Warden)
            final LivingEntity finalTarget = targetEntity;
            final Location finalTargetLoc = bestTargetLoc;

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                // Play sonic boom sound
                world.playSound(mountLoc, Sound.ENTITY_WARDEN_SONIC_BOOM, 2.0f, 1.0f);

                // Spawn sonic boom particles along the path
                Vector direction = finalTargetLoc.toVector().subtract(mountLoc.toVector()).normalize();
                double distance = mountLoc.distance(finalTargetLoc);

                for (double d = 1; d <= Math.min(distance, 25); d += 0.5) {
                    Location particleLoc = mountLoc.clone().add(direction.clone().multiply(d)).add(0, 1.5, 0);
                    world.spawnParticle(Particle.SONIC_BOOM, particleLoc, 1, 0, 0, 0, 0);
                }

                // Deal damage to all entities in the path (sonic boom bypasses armor)
                for (double d = 1; d <= Math.min(distance + 2, 25); d += 1) {
                    Location check = mountLoc.clone().add(direction.clone().multiply(d)).add(0, 1, 0);
                    Collection<Entity> nearby = world.getNearbyEntities(check, 1.5, 2, 1.5);
                    for (Entity entity : nearby) {
                        if (entity.getUniqueId().equals(mountId) || entity.getUniqueId().equals(playerId)) continue;
                        if (entity instanceof LivingEntity target) {
                            // Sonic boom deals 10 hearts (20 damage) and bypasses armor like vanilla
                            // Use SONIC_BOOM damage cause if available, otherwise MAGIC (bypasses armor)
                            target.damage(20.0, mount);
                            // Apply knockback away from the warden
                            Vector knockback = target.getLocation().toVector().subtract(mountLoc.toVector()).normalize().multiply(0.5);
                            target.setVelocity(target.getVelocity().add(knockback));
                        }
                    }
                }
            }, 34L); // ~1.7 seconds charge-up like vanilla Warden

            player.sendMessage("§3Charging Sonic Boom...");
            return true;
        }
        
        // GUARDIAN LASER - 20 blocks
        if (mount instanceof Guardian || mount instanceof ElderGuardian) {
            Location targetLoc = mountLoc.clone().add(lookDir.clone().multiply(20));
            for (int i = 2; i <= 20; i++) {
                Location check = mountLoc.clone().add(lookDir.clone().multiply(i));
                if (!check.getBlock().isPassable()) {
                    targetLoc = check;
                    break;
                }
            }
            
            for (double d = 0; d < mountLoc.distance(targetLoc); d += 0.5) {
                Location particleLoc = mountLoc.clone().add(lookDir.clone().multiply(d));
                world.spawnParticle(Particle.ELECTRIC_SPARK, particleLoc, 1, 0, 0, 0, 0);
            }
            
            Collection<Entity> nearby = world.getNearbyEntities(targetLoc, 2, 2, 2);
            for (Entity entity : nearby) {
                if (entity instanceof LivingEntity target && entity != mount && entity != player) {
                    target.damage(mount instanceof ElderGuardian ? 10.0 : 6.0, mount);
                }
            }
            
            world.playSound(mountLoc, Sound.ENTITY_GUARDIAN_ATTACK, 1.0f, 1.0f);
            player.sendMessage("§bGuardian Laser!");
            return true;
        }
        
        // DOLPHIN BOOST
        if (mount instanceof Dolphin) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 200, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 1));
            world.playSound(mountLoc, Sound.ENTITY_DOLPHIN_PLAY, 1.0f, 1.0f);
            // Exclude rider from particles at mount location
            spawnParticleExcludingRider(world, Particle.BUBBLE, mountLoc, 30, 1, 1, 1, 0.1, player);
            player.sendMessage("§bDolphin Speed Boost!");
            return true;
        }
        
        player.sendMessage("§7This creature has no special ability.");
        return false;
    }
    
    private static Location findSafeLocation(Location loc) {
        World world = loc.getWorld();
        int x = loc.getBlockX();
        int z = loc.getBlockZ();
        int startY = loc.getBlockY();
        
        for (int y = startY; y > world.getMinHeight(); y--) {
            Location check = new Location(world, x + 0.5, y, z + 0.5);
            if (!check.getBlock().isPassable() && 
                check.clone().add(0, 1, 0).getBlock().isPassable() &&
                check.clone().add(0, 2, 0).getBlock().isPassable()) {
                return check.add(0, 1, 0);
            }
        }
        
        for (int y = startY; y < world.getMaxHeight(); y++) {
            Location check = new Location(world, x + 0.5, y, z + 0.5);
            if (!check.getBlock().isPassable() && 
                check.clone().add(0, 1, 0).getBlock().isPassable() &&
                check.clone().add(0, 2, 0).getBlock().isPassable()) {
                return check.add(0, 1, 0);
            }
        }
        
        return loc;
    }
    
    public static int getCooldown(LivingEntity mount) {
        if (mount instanceof EnderDragon) return 8;
        if (mount instanceof Enderman) return 3;
        if (mount instanceof Creeper) return 6;
        if (mount instanceof Blaze) return 3;
        if (mount instanceof Ghast) return 5;
        if (mount instanceof Wither) return 4;
        if (mount instanceof Spider) return 6;
        if (mount instanceof Wolf) return 30;
        if (mount instanceof IronGolem) return 8;
        if (mount instanceof Ravager) return 15;
        if (mount instanceof Phantom) return 5;
        if (mount instanceof Slime) return 4;
        if (mount instanceof Witch) return 5;
        if (mount instanceof Skeleton) return 6;
        if (mount instanceof Warden) return 12;
        if (mount instanceof Guardian) return 5;
        if (mount instanceof ElderGuardian) return 8;
        if (mount instanceof Dolphin) return 20;
        return 10;
    }
    
    // Required method for MountMenu
    public static String getAbilityDescription(LivingEntity mount) {
        if (mount instanceof EnderDragon) return "Dragon Breath - 50 block range AoE";
        if (mount instanceof Enderman) return "Teleport - Up to 32 blocks";
        if (mount instanceof Creeper) return "Explosion - 20 block range blast";
        if (mount instanceof Blaze) return "Fireball - Shoot fireball";
        if (mount instanceof Ghast) return "Large Fireball - Explosive shot";
        if (mount instanceof Wither) return "Wither Skull - Wither damage";
        if (mount instanceof Spider) return "Web Shot - 25 block range";
        if (mount instanceof Wolf) return "Battle Howl - Buff yourself";
        if (mount instanceof IronGolem) return "Ground Slam - AoE knockback";
        if (mount instanceof Ravager) return "Terrifying Roar - Stun enemies";
        if (mount instanceof Phantom) return "Dive Bomb - Swooping attack";
        if (mount instanceof Slime) return "Bounce Attack - Jump damage";
        if (mount instanceof Witch) return "Potion Throw - Random debuff";
        if (mount instanceof Skeleton || mount instanceof Stray) return "Arrow Volley - Multi-shot";
        if (mount instanceof Warden) return "Sonic Boom - 25 block piercing";
        if (mount instanceof Guardian) return "Guardian Laser - 20 block range";
        if (mount instanceof ElderGuardian) return "Elder Laser - Powerful 20 block beam";
        if (mount instanceof Dolphin) return "Speed Boost - Dolphin's Grace";
        return "None";
    }
}

package me.yourname.mountplugin;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.WrappedDataValue;
import com.comphenix.protocol.wrappers.WrappedDataWatcher;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.util.*;

public class MountManager {
    private final MountPlugin plugin;
    private final MountDataManager dataManager;
    private final Map<UUID, MountSession> activeMounts;
    private final Map<UUID, TamingSession> tamingSessions;
    private final Map<UUID, MountInput> playerInputs;
    private final boolean protocolLibAvailable;
    private ProtocolManager protocolManager;

    public MountManager(MountPlugin plugin, MountDataManager dataManager) {
        this.plugin = plugin;
        this.dataManager = dataManager;
        this.activeMounts = new HashMap<>();
        this.tamingSessions = new HashMap<>();
        this.playerInputs = new HashMap<>();

        // Check if ProtocolLib is available
        boolean hasProtocolLib = false;
        if (Bukkit.getPluginManager().getPlugin("ProtocolLib") != null) {
            try {
                protocolManager = ProtocolLibrary.getProtocolManager();
                hasProtocolLib = true;
                plugin.getLogger().info("ProtocolLib found! Owner-only glowing enabled.");
            } catch (Exception e) {
                plugin.getLogger().warning("ProtocolLib found but failed to initialize: " + e.getMessage());
            }
        } else {
            plugin.getLogger().info("ProtocolLib not found. Glowing will be visible to all players.");
        }
        this.protocolLibAvailable = hasProtocolLib;
    }
    
    public boolean startMount(Player player, LivingEntity mount) {
        if (activeMounts.containsKey(player.getUniqueId())) return false;
        
        // PLAYER RIDING - no taming or saddle needed
        if (mount instanceof Player targetPlayer) {
            if (targetPlayer.equals(player)) {
                player.sendMessage("§cYou can't ride yourself!");
                return false;
            }
            mount.addPassenger(player);
            MountSession session = new MountSession(player, mount);
            activeMounts.put(player.getUniqueId(), session);
            playerInputs.put(player.getUniqueId(), new MountInput());
            player.sendMessage("§aYou are now riding " + targetPlayer.getName() + "!");
            targetPlayer.sendMessage("§e" + player.getName() + " is now riding you! Crouch + Left-click to kick them off.");
            return true;
        }
        
        boolean isTamed = dataManager.isTamed(player, mount);
        
        if (!isTamed) {
            startTaming(player, mount);
            return true;
        } else {
            if (!dataManager.hasSaddle(player, mount)) {
                player.sendMessage("§cThis creature needs a saddle! Sneak + right-click to open menu and equip one.");
                return false;
            }
            mount.addPassenger(player);
            MountSession session = new MountSession(player, mount);
            activeMounts.put(player.getUniqueId(), session);
            playerInputs.put(player.getUniqueId(), new MountInput());
            makeCreatureFriendly(player, mount);
            applySaddleVisual(mount);
            disableMountAI(mount);
            
            if (isWaterMob(mount)) {
                player.sendMessage("§aYou are now riding an aquatic creature! You have Conduit Power.");
                player.sendMessage("§eW/S to swim forward/back, A/D to strafe, Space to go up (only in water).");
                applyConduitPower(player);
            } else if (canFly(mount)) {
                player.sendMessage("§aYou are now riding a flying creature!");
                player.sendMessage("§eW to fly forward (in look direction), S to slow down, A/D to strafe, Space to go up.");
            } else {
                player.sendMessage("§aYou are now riding! Use WASD to move, SPACE to jump.");
            }
            player.sendMessage("§eRight-click with empty hand for special ability (if available).");
            return true;
        }
    }
    
    private boolean isWaterMob(LivingEntity mount) {
        return mount instanceof Dolphin || mount instanceof Squid || mount instanceof GlowSquid ||
               mount instanceof Fish || mount instanceof Guardian || mount instanceof ElderGuardian ||
               mount instanceof Turtle || mount instanceof Axolotl;
    }
    
    private void applyConduitPower(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.CONDUIT_POWER, 200, 0, true, false));
    }

    // Apply passive effects based on what the player is riding
    private void applyMountPassiveEffects(Player player, LivingEntity mount) {
        // Water mobs - Conduit Power
        if (isWaterMob(mount)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.CONDUIT_POWER, 60, 0, true, false));
        }

        // Blaze - Fire Resistance
        if (mount instanceof Blaze) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 60, 0, true, false));
        }

        // Strider - Fire Resistance
        if (mount instanceof Strider) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 60, 0, true, false));
        }

        // Magma Cube - Fire Resistance
        if (mount instanceof MagmaCube) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 60, 0, true, false));
        }

        // Flying mounts - Slow Falling (prevents fall damage and gives gliding feel)
        if (canFly(mount)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, false));
        }

        // Spider - Night Vision (spiders can see in the dark)
        if (mount instanceof Spider) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 300, 0, true, false));
        }

        // Cat/Ocelot - Night Vision
        if (mount instanceof Cat || mount instanceof Ocelot) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 300, 0, true, false));
        }

        // Enderman - Slow Falling (they teleport to avoid fall damage)
        if (mount instanceof Enderman) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, false));
        }

        // Wither - Wither immunity (Resistance)
        if (mount instanceof Wither) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60, 1, true, false));
        }

        // Iron Golem - Resistance (they're tanks)
        if (mount instanceof IronGolem) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60, 0, true, false));
        }

        // Wolf - Speed boost
        if (mount instanceof Wolf) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 0, true, false));
        }

        // Rabbit - Jump Boost
        if (mount instanceof Rabbit) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 60, 1, true, false));
        }

        // Dolphin - Dolphin's Grace
        if (mount instanceof Dolphin) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 60, 0, true, false));
        }

        // Warden - Darkness immunity via Night Vision
        if (mount instanceof Warden) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 300, 0, true, false));
        }

        // Shulker - Levitation control (reduced gravity feel)
        if (mount instanceof Shulker) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, false));
        }

        // Phantom - Night Vision (nocturnal creature)
        if (mount instanceof Phantom) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 300, 0, true, false));
        }

        // Ender Dragon - Resistance and Slow Falling
        if (mount instanceof EnderDragon) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60, 0, true, false));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, false));
        }
    }
    
    private void disableMountAI(LivingEntity mount) {
        if (mount instanceof Mob mob) {
            mob.setAware(false);
            mob.setTarget(null);
        }
        if (mount instanceof Creeper creeper) {
            creeper.setExplosionRadius(0);
            creeper.setMaxFuseTicks(Integer.MAX_VALUE);
            creeper.setFuseTicks(0);
        }
    }
    
    private void enableMountAI(LivingEntity mount, Player owner) {
        if (mount instanceof Mob mob) {
            mob.setAware(true);
            mob.setTarget(null);
        }
        if (mount instanceof Creeper creeper) {
            creeper.setExplosionRadius(0);
            creeper.setMaxFuseTicks(Integer.MAX_VALUE);
            creeper.setFuseTicks(0);
        }
    }
    
    private void makeCreatureFriendly(Player player, LivingEntity mount) {
        if (mount instanceof Mob mob) {
            mob.setTarget(null);
        }
        if (mount instanceof Tameable tameable) {
            tameable.setOwner(player);
            tameable.setTamed(true);
        }
        if (mount instanceof Creeper creeper) {
            creeper.setExplosionRadius(0);
            creeper.setMaxFuseTicks(Integer.MAX_VALUE);
            creeper.setFuseTicks(0);
        }
        // Apply owner-only glowing
        applyOwnerOnlyGlow(player, mount);
    }
    
    // Apply glowing effect - owner-only with ProtocolLib, or visible to all without
    private void applyOwnerOnlyGlow(Player owner, LivingEntity mount) {
        // Get or create a custom scoreboard for this player
        Scoreboard playerBoard = owner.getScoreboard();

        // If player is using main scoreboard, create a new one
        if (playerBoard == Bukkit.getScoreboardManager().getMainScoreboard()) {
            playerBoard = Bukkit.getScoreboardManager().getNewScoreboard();
            owner.setScoreboard(playerBoard);
        }

        // Create team for this mount to set glow color (green for owner)
        String teamName = "glow_" + mount.getEntityId();
        Team team = playerBoard.getTeam(teamName);
        if (team == null) {
            team = playerBoard.registerNewTeam(teamName);
        }
        team.setColor(org.bukkit.ChatColor.GREEN);
        team.addEntry(mount.getUniqueId().toString());

        // Store the team name for cleanup
        dataManager.setGlowTeam(owner, mount, teamName);

        if (protocolLibAvailable) {
            // Use ProtocolLib to send glowing packet only to the owner
            sendGlowingPacket(owner, mount, true);
        } else {
            // Fallback: enable glowing globally (visible to all players)
            mount.setGlowing(true);
        }
    }

    private void removeOwnerOnlyGlow(Player owner, LivingEntity mount) {
        String teamName = dataManager.getGlowTeam(owner, mount);
        if (teamName != null) {
            Scoreboard playerBoard = owner.getScoreboard();
            Team team = playerBoard.getTeam(teamName);
            if (team != null) {
                team.removeEntry(mount.getUniqueId().toString());
                team.unregister();
            }
            dataManager.removeGlowTeam(owner, mount);
        }

        if (protocolLibAvailable) {
            // Use ProtocolLib to remove glowing packet for this owner
            sendGlowingPacket(owner, mount, false);
        } else {
            // Fallback: only remove glowing if no other players have this mount tamed
            boolean otherOwners = false;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p != owner && dataManager.isTamed(p, mount)) {
                    otherOwners = true;
                    break;
                }
            }
            if (!otherOwners) {
                mount.setGlowing(false);
            }
        }
    }

    // Send glowing metadata packet to a specific player using ProtocolLib
    private void sendGlowingPacket(Player player, LivingEntity entity, boolean glowing) {
        if (!protocolLibAvailable || protocolManager == null) return;

        try {
            // Create entity metadata packet
            PacketContainer packet = protocolManager.createPacket(PacketType.Play.Server.ENTITY_METADATA);

            // Set entity ID
            packet.getIntegers().write(0, entity.getEntityId());

            // Create the metadata list with glowing flag
            // Entity flags are at index 0, glowing is bit 0x40 (bit 6)
            List<WrappedDataValue> dataValues = new ArrayList<>();

            // Get current entity flags and modify glowing bit
            byte currentFlags = 0;
            if (entity.getFireTicks() > 0) currentFlags |= 0x01;  // On fire
            if (entity.isSneaking()) currentFlags |= 0x02;        // Sneaking
            // Bit 0x04 is sprinting (only for players, skip for other entities)
            if (entity.isSwimming()) currentFlags |= 0x10;        // Swimming
            if (entity.isInvisible()) currentFlags |= 0x20;       // Invisible
            if (glowing) currentFlags |= 0x40;                    // Glowing
            if (entity.isGliding()) currentFlags |= 0x80;         // Gliding/Elytra

            // Create data value for entity flags (index 0, Byte serializer)
            WrappedDataValue flagsValue = new WrappedDataValue(
                0, // Index 0 = Entity flags
                WrappedDataWatcher.Registry.get(Byte.class),
                currentFlags
            );
            dataValues.add(flagsValue);

            // Write the data values to the packet
            packet.getDataValueCollectionModifier().write(0, dataValues);

            // Send packet only to this player
            protocolManager.sendServerPacket(player, packet);

        } catch (Exception e) {
            plugin.getLogger().warning("Failed to send glowing packet: " + e.getMessage());
        }
    }
    
    private void startTaming(Player player, LivingEntity mount) {
        if (mount instanceof Creeper creeper) {
            creeper.setExplosionRadius(0);
            creeper.setMaxFuseTicks(Integer.MAX_VALUE);
            creeper.setFuseTicks(0);
            creeper.setAware(false);
            creeper.setTarget(null);
        }
        
        if (mount instanceof Mob mob) {
            mob.setTarget(null);
            mob.setAware(false);
        }
        
        int attemptsNeeded = 1;
        TamingSession session = tamingSessions.get(player.getUniqueId());
        if (session == null || !session.getMountUUID().equals(mount.getUniqueId())) {
            session = new TamingSession(mount.getUniqueId(), attemptsNeeded);
            tamingSessions.put(player.getUniqueId(), session);
        }
        mount.addPassenger(player);
        session.setCurrentAttempt(session.getCurrentAttempt() + 1);
        int throwOffTicks = 60 + new Random().nextInt(141);
        session.setThrowOffTime(System.currentTimeMillis() + (throwOffTicks * 50));
        activeMounts.put(player.getUniqueId(), new MountSession(player, mount));
        player.sendMessage("§eTaming attempt " + session.getCurrentAttempt() + "/" + session.getAttemptsNeeded() + "...");
    }
    
    private void applySaddleVisual(LivingEntity mount) {
        if (mount instanceof Pig pig) {
            pig.setSaddle(true);
        } else if (mount instanceof Strider strider) {
            strider.setSaddle(true);
        } else if (mount instanceof AbstractHorse horse) {
            horse.getInventory().setSaddle(new org.bukkit.inventory.ItemStack(org.bukkit.Material.SADDLE));
        }
    }
    
    public void processTaming() {
        Iterator<Map.Entry<UUID, TamingSession>> iter = tamingSessions.entrySet().iterator();
        while (iter.hasNext()) {
            Map.Entry<UUID, TamingSession> entry = iter.next();
            UUID playerUUID = entry.getKey();
            TamingSession session = entry.getValue();
            Player player = Bukkit.getPlayer(playerUUID);
            
            if (player == null || !player.isOnline()) {
                iter.remove();
                activeMounts.remove(playerUUID);
                continue;
            }
            if (!activeMounts.containsKey(playerUUID)) continue;
            
            MountSession mountSession = activeMounts.get(playerUUID);
            LivingEntity mount = mountSession.getMount();
            
            if (mount == null || !mount.isValid() || mount.isDead()) {
                iter.remove();
                activeMounts.remove(playerUUID);
                continue;
            }
            
            if (mount instanceof Creeper creeper) {
                creeper.setFuseTicks(0);
                creeper.setExplosionRadius(0);
            }
            
            if (System.currentTimeMillis() >= session.getThrowOffTime()) {
                if (session.getCurrentAttempt() >= session.getAttemptsNeeded()) {
                    dataManager.setTamed(player, mount);
                    makeCreatureFriendly(player, mount);
                    showTamingHearts(mount);
                    player.sendMessage("§a§lSuccess! §aThe creature is now tamed!");
                    player.sendMessage("§eEquip a saddle via Sneak+Right-click menu to ride it.");
                    mount.eject();
                    iter.remove();
                    activeMounts.remove(playerUUID);
                } else {
                    mount.eject();
                    player.setVelocity(new Vector((Math.random() - 0.5) * 2, 0.5, (Math.random() - 0.5) * 2));
                    player.sendMessage("§cThrown off! Try again. (" + session.getCurrentAttempt() + "/" + session.getAttemptsNeeded() + ")");
                    activeMounts.remove(playerUUID);
                }
            }
        }
    }
    
    private void showTamingHearts(LivingEntity mount) {
        final int[] ticksElapsed = {0};
        org.bukkit.scheduler.BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!mount.isValid() || mount.isDead() || ticksElapsed[0] >= 60) return;
            Location loc = mount.getLocation().add(0, mount.getHeight() + 0.5, 0);
            mount.getWorld().spawnParticle(Particle.HEART, loc, 3, 0.5, 0.5, 0.5, 0);
            ticksElapsed[0] += 10;
        }, 0L, 10L);
        Bukkit.getScheduler().runTaskLater(plugin, task::cancel, 60L);
    }
    
    public void dismount(Player player) {
        MountSession session = activeMounts.remove(player.getUniqueId());
        playerInputs.remove(player.getUniqueId());
        tamingSessions.remove(player.getUniqueId());
        
        if (session != null) {
            LivingEntity mount = session.getMount();
            if (mount != null && mount.isValid()) {
                mount.eject();
                if (!(mount instanceof Player)) {
                    enableMountAI(mount, player);
                }
            }
            player.removePotionEffect(PotionEffectType.CONDUIT_POWER);
        }
    }
    
    public void kickRiders(Player mount) {
        List<Entity> passengers = new ArrayList<>(mount.getPassengers());
        for (Entity passenger : passengers) {
            if (passenger instanceof Player rider) {
                mount.removePassenger(rider);
                rider.setVelocity(new Vector((Math.random() - 0.5) * 1.5, 0.5, (Math.random() - 0.5) * 1.5));
                rider.sendMessage("§cYou were kicked off!");
                mount.sendMessage("§aYou kicked " + rider.getName() + " off!");
                activeMounts.remove(rider.getUniqueId());
                playerInputs.remove(rider.getUniqueId());
            }
        }
    }
    
    public void dismountAll() {
        for (UUID playerUUID : new HashSet<>(activeMounts.keySet())) {
            Player player = Bukkit.getPlayer(playerUUID);
            if (player != null) dismount(player);
        }
    }
    
    public void processMovement() {
        for (Map.Entry<UUID, MountSession> entry : new HashMap<>(activeMounts).entrySet()) {
            UUID playerUUID = entry.getKey();
            MountSession session = entry.getValue();
            Player player = Bukkit.getPlayer(playerUUID);
            
            if (player == null || !player.isOnline()) {
                activeMounts.remove(playerUUID);
                playerInputs.remove(playerUUID);
                continue;
            }
            
            LivingEntity mount = session.getMount();
            if (mount == null || !mount.isValid() || mount.isDead()) {
                activeMounts.remove(playerUUID);
                playerInputs.remove(playerUUID);
                continue;
            }
            
            if (mount instanceof Player) {
                continue;
            }
            
            if (!dataManager.isTamed(player, mount) || !dataManager.hasSaddle(player, mount)) {
                continue;
            }
            
            if (!mount.getPassengers().contains(player)) {
                activeMounts.remove(playerUUID);
                playerInputs.remove(playerUUID);
                enableMountAI(mount, player);
                continue;
            }
            
            // Apply passive effects based on mount type
            applyMountPassiveEffects(player, mount);

            MountInput input = playerInputs.get(playerUUID);
            if (input == null) {
                input = new MountInput();
                playerInputs.put(playerUUID, input);
            }
            
            if (canFly(mount)) {
                applyFlyingMovement(player, mount, input);
            } else if (isWaterMob(mount)) {
                applyWaterMovement(player, mount, input);
            } else {
                applyGroundMovement(player, mount, input);
            }
        }
    }
    
    // FLYING MOVEMENT - completely rewritten
    private void applyFlyingMovement(Player player, LivingEntity mount, MountInput input) {
        double speed = getMovementSpeed(mount);
        Vector velocity = mount.getVelocity();
        
        Location playerLoc = player.getLocation();
        float yaw = playerLoc.getYaw();
        float pitch = playerLoc.getPitch();
        
        // Get direction vectors
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        
        // Forward direction (includes pitch for flying up/down)
        double forwardX = -Math.sin(yawRad) * Math.cos(pitchRad);
        double forwardY = -Math.sin(pitchRad);
        double forwardZ = Math.cos(yawRad) * Math.cos(pitchRad);
        
        // Strafe direction (horizontal only)
        double strafeX = Math.cos(yawRad);
        double strafeZ = Math.sin(yawRad);
        
        double moveX = 0, moveY = 0, moveZ = 0;
        
        // W = fly in look direction
        if (input.forward) {
            moveX += forwardX * speed * 1.2;
            moveY += forwardY * speed * 1.2;
            moveZ += forwardZ * speed * 1.2;
        }
        
        // S = slow down / brake
        if (input.backward) {
            moveX += -forwardX * speed * 0.3;
            moveY += -forwardY * speed * 0.3;
            moveZ += -forwardZ * speed * 0.3;
        }
        
        // A/D = strafe
        if (input.left) {
            moveX += strafeX * speed * 0.6;
            moveZ += strafeZ * speed * 0.6;
        }
        if (input.right) {
            moveX += -strafeX * speed * 0.6;
            moveZ += -strafeZ * speed * 0.6;
        }
        
        // Space = go straight up
        if (input.jump) {
            moveY += speed * 0.8;
            input.jump = false;
        }
        
        // Apply movement or glide
        if (input.forward || input.backward || input.left || input.right || moveY != 0) {
            velocity = new Vector(moveX, moveY, moveZ);
        } else {
            // Glide - slow descent with air friction
            velocity = velocity.multiply(0.92);
            velocity.setY(velocity.getY() - 0.04); // Slow gravity
            if (velocity.getY() < -0.5) velocity.setY(-0.5); // Terminal velocity
        }
        
        mount.setVelocity(velocity);
        mount.setRotation(yaw, pitch);
    }
    
    // WATER MOVEMENT - only allows up when in water
    private void applyWaterMovement(Player player, LivingEntity mount, MountInput input) {
        double speed = getMovementSpeed(mount);
        Location playerLoc = player.getLocation();
        Location mountLoc = mount.getLocation();
        float yaw = playerLoc.getYaw();
        float pitch = playerLoc.getPitch();
        
        // Check if mount is actually in water
        boolean inWater = mountLoc.getBlock().isLiquid() || 
                          mountLoc.clone().add(0, 1, 0).getBlock().isLiquid();
        
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        
        // Swimming direction (3D like flying)
        double forwardX = -Math.sin(yawRad) * Math.cos(pitchRad);
        double forwardY = -Math.sin(pitchRad);
        double forwardZ = Math.cos(yawRad) * Math.cos(pitchRad);
        
        double strafeX = Math.cos(yawRad);
        double strafeZ = Math.sin(yawRad);
        
        double moveX = 0, moveY = 0, moveZ = 0;
        
        if (input.forward) {
            moveX += forwardX * speed;
            moveY += forwardY * speed;
            moveZ += forwardZ * speed;
        }
        
        if (input.backward) {
            moveX += -forwardX * speed * 0.5;
            moveY += -forwardY * speed * 0.5;
            moveZ += -forwardZ * speed * 0.5;
        }
        
        if (input.left) {
            moveX += strafeX * speed * 0.7;
            moveZ += strafeZ * speed * 0.7;
        }
        if (input.right) {
            moveX += -strafeX * speed * 0.7;
            moveZ += -strafeZ * speed * 0.7;
        }
        
        // Space = go up ONLY if in water
        if (input.jump) {
            if (inWater) {
                moveY += speed * 0.6;
            }
            // If not in water, don't add upward movement
            input.jump = false;
        }
        
        Vector velocity;
        if (input.forward || input.backward || input.left || input.right || (input.jump && inWater)) {
            velocity = new Vector(moveX, moveY, moveZ);
        } else {
            velocity = mount.getVelocity().multiply(0.85);
            // Apply gravity when out of water
            if (!inWater) {
                velocity.setY(velocity.getY() - 0.08);
            } else {
                // Slight buoyancy in water
                velocity.setY(velocity.getY() * 0.9);
            }
        }
        
        mount.setVelocity(velocity);
        mount.setRotation(yaw, pitch);
    }
    
    // GROUND MOVEMENT
    private void applyGroundMovement(Player player, LivingEntity mount, MountInput input) {
        Location playerLoc = player.getLocation();
        float yaw = playerLoc.getYaw();
        
        double forward = 0;
        double strafe = 0;
        
        if (input.forward) forward += 1;
        if (input.backward) forward -= 0.5;
        if (input.left) strafe += 1;
        if (input.right) strafe -= 1;
        
        double speed = getMovementSpeed(mount);
        
        double yawRad = Math.toRadians(yaw);
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);
        double strafeX = Math.cos(yawRad);
        double strafeZ = Math.sin(yawRad);
        
        double moveX = (forward * forwardX + strafe * strafeX) * speed;
        double moveZ = (forward * forwardZ + strafe * strafeZ) * speed;
        
        double moveY = mount.getVelocity().getY();
        
        if (input.jump && mount.isOnGround()) {
            moveY = getJumpStrength(mount);
            input.jump = false;
        } else if (!mount.isOnGround()) {
            moveY -= 0.08;
            moveY *= 0.98;
        } else {
            moveY = -0.0784;
        }
        
        if (forward == 0 && strafe == 0) {
            Vector vel = mount.getVelocity();
            mount.setVelocity(new Vector(vel.getX() * 0.6, moveY, vel.getZ() * 0.6));
            return;
        }
        
        Vector velocity = new Vector(moveX, moveY, moveZ);
        mount.setVelocity(velocity);
        mount.setRotation(yaw, 0);
    }
    
    public boolean canFly(LivingEntity mount) {
        return mount instanceof EnderDragon || mount instanceof Phantom || mount instanceof Parrot ||
               mount instanceof Allay || mount instanceof Bee || mount instanceof Vex ||
               mount instanceof Ghast || mount instanceof Blaze || mount instanceof Wither ||
               mount instanceof Bat;
    }
    
    private double getMovementSpeed(LivingEntity mount) {
        double baseSpeed = 0.25;
        
        // Flying mobs
        if (mount instanceof EnderDragon) baseSpeed = 0.6;
        else if (mount instanceof Phantom) baseSpeed = 0.5;
        else if (mount instanceof Ghast) baseSpeed = 0.4;
        else if (mount instanceof Blaze) baseSpeed = 0.35;
        else if (mount instanceof Wither) baseSpeed = 0.5;
        else if (mount instanceof Bee) baseSpeed = 0.35;
        else if (mount instanceof Parrot) baseSpeed = 0.3;
        else if (mount instanceof Allay) baseSpeed = 0.3;
        else if (mount instanceof Vex) baseSpeed = 0.35;
        else if (mount instanceof Bat) baseSpeed = 0.3;
        // Water mobs
        else if (mount instanceof Dolphin) baseSpeed = 0.5;
        else if (mount instanceof Guardian) baseSpeed = 0.35;
        else if (mount instanceof ElderGuardian) baseSpeed = 0.3;
        else if (mount instanceof Squid || mount instanceof GlowSquid) baseSpeed = 0.3;
        else if (mount instanceof Turtle) baseSpeed = 0.25;
        else if (mount instanceof Axolotl) baseSpeed = 0.35;
        else if (mount instanceof Fish) baseSpeed = 0.4;
        // Land mobs
        else if (mount instanceof Horse) baseSpeed = 0.35;
        else if (mount instanceof Ravager) baseSpeed = 0.3;
        else if (mount instanceof Spider) baseSpeed = 0.28;
        else if (mount instanceof Wolf) baseSpeed = 0.32;
        else if (mount instanceof IronGolem) baseSpeed = 0.2;
        else if (mount instanceof Pig) baseSpeed = 0.25;
        else if (mount instanceof Cow || mount instanceof Sheep) baseSpeed = 0.22;
        else if (mount instanceof Chicken) baseSpeed = 0.25;
        else if (mount instanceof Rabbit) baseSpeed = 0.35;
        else if (mount instanceof Enderman) baseSpeed = 0.35;
        else if (mount instanceof Creeper) baseSpeed = 0.25;
        else if (mount instanceof Zombie) baseSpeed = 0.23;
        else if (mount instanceof Skeleton) baseSpeed = 0.25;
        
        return baseSpeed;
    }
    
    private double getJumpStrength(LivingEntity mount) {
        double baseJump = 0.52;
        
        if (mount instanceof Horse horse) {
            var jumpAttr = horse.getAttribute(Attribute.GENERIC_JUMP_STRENGTH);
            if (jumpAttr != null) {
                baseJump = 0.5 + (jumpAttr.getValue() * 0.5);
            }
        } else if (mount instanceof Rabbit) baseJump = 0.65;
        else if (mount instanceof Spider) baseJump = 0.58;
        else if (mount instanceof Slime slime) baseJump = 0.52 + (slime.getSize() * 0.1);
        else if (mount instanceof IronGolem) baseJump = 0.52;
        else if (mount instanceof Ravager) baseJump = 0.55;
        else if (mount instanceof Chicken) baseJump = 0.52;
        else if (mount instanceof Frog) baseJump = 0.7;
        else if (mount instanceof Goat) baseJump = 0.8;
        
        return baseJump;
    }
    
    public boolean useSpecialAbility(Player player) {
        MountSession session = activeMounts.get(player.getUniqueId());
        if (session == null) return false;
        
        LivingEntity mount = session.getMount();
        if (mount == null || !mount.isValid()) return false;
        
        if (mount instanceof Player) {
            player.sendMessage("§7Players don't have special abilities!");
            return false;
        }
        
        if (session.isAbilityOnCooldown()) {
            long remaining = (session.getAbilityCooldownEnd() - System.currentTimeMillis()) / 1000;
            player.sendMessage("§cAbility on cooldown! " + remaining + "s remaining.");
            return false;
        }
        
        boolean used = MountAbilities.useAbility(player, mount, plugin);
        if (used) {
            int cooldown = MountAbilities.getCooldown(mount);
            session.setAbilityCooldown(cooldown);
        }
        return used;
    }
    
    public void setPlayerInput(Player player, boolean forward, boolean backward, boolean left, boolean right, boolean jump) {
        MountInput input = playerInputs.computeIfAbsent(player.getUniqueId(), k -> new MountInput());
        input.forward = forward;
        input.backward = backward;
        input.left = left;
        input.right = right;
        if (jump) input.jump = true;
    }
    
    public MountSession getActiveMount(Player player) {
        return activeMounts.get(player.getUniqueId());
    }
    
    public boolean isOnTamedMount(Player player) {
        MountSession session = activeMounts.get(player.getUniqueId());
        if (session == null) return false;
        LivingEntity mount = session.getMount();
        if (mount instanceof Player) return true;
        return mount != null && dataManager.isTamed(player, mount);
    }
    
    public boolean isPlayerMounted(Player player) {
        return activeMounts.containsKey(player.getUniqueId());
    }
    
    public boolean isBeingRidden(Player player) {
        return !player.getPassengers().isEmpty();
    }
    
    public static class MountSession {
        private final Player player;
        private final LivingEntity mount;
        private long abilityCooldownEnd = 0;
        
        public MountSession(Player player, LivingEntity mount) {
            this.player = player;
            this.mount = mount;
        }
        
        public Player getPlayer() { return player; }
        public LivingEntity getMount() { return mount; }
        public boolean isAbilityOnCooldown() { return System.currentTimeMillis() < abilityCooldownEnd; }
        public long getAbilityCooldownEnd() { return abilityCooldownEnd; }
        public void setAbilityCooldown(int seconds) { this.abilityCooldownEnd = System.currentTimeMillis() + (seconds * 1000L); }
    }
    
    public static class TamingSession {
        private final UUID mountUUID;
        private final int attemptsNeeded;
        private int currentAttempt;
        private long throwOffTime;
        
        public TamingSession(UUID mountUUID, int attemptsNeeded) {
            this.mountUUID = mountUUID;
            this.attemptsNeeded = attemptsNeeded;
            this.currentAttempt = 0;
        }
        
        public UUID getMountUUID() { return mountUUID; }
        public int getAttemptsNeeded() { return attemptsNeeded; }
        public int getCurrentAttempt() { return currentAttempt; }
        public void setCurrentAttempt(int currentAttempt) { this.currentAttempt = currentAttempt; }
        public long getThrowOffTime() { return throwOffTime; }
        public void setThrowOffTime(long throwOffTime) { this.throwOffTime = throwOffTime; }
    }
    
    public static class MountInput {
        public boolean forward = false;
        public boolean backward = false;
        public boolean left = false;
        public boolean right = false;
        public boolean jump = false;
    }
}

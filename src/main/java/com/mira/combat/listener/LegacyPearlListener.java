package com.mira.combat.listener;

import com.mira.combat.MiraCombatPlugin;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Gate;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import java.util.HashSet;
import java.util.Set;

public final class LegacyPearlListener implements Listener, Runnable {
    private static final String ROOT = "combat.ender-pearls.legacy-collision.";
    private final MiraCombatPlugin plugin;
    private final Set<EnderPearl> tracked = new HashSet<>();

    public LegacyPearlListener(MiraCombatPlugin plugin) { this.plugin = plugin; }

    private boolean enabled() {
        return plugin.combatEnabled() && plugin.getConfig().getBoolean(ROOT + "enabled", false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void launch(ProjectileLaunchEvent event) {
        if (enabled() && event.getEntity() instanceof EnderPearl pearl && pearl.getShooter() instanceof Player)
            tracked.add(pearl);
    }

    @Override public void run() {
        if (!enabled()) { tracked.clear(); return; }
        var iterator = tracked.iterator();
        while (iterator.hasNext()) {
            EnderPearl pearl = iterator.next();
            if (!pearl.isValid() || pearl.isDead() || pearl.getTicksLived() > 1200
                    || !(pearl.getShooter() instanceof Player player) || !player.isOnline()
                    || player.isDead() || player.getWorld() != pearl.getWorld()) {
                iterator.remove();
                continue;
            }
            if (impact(pearl, player)) iterator.remove();
        }
    }

    private boolean selected(Block block) {
        if (block.getType() == Material.TRIPWIRE) return plugin.getConfig().getBoolean(ROOT + "string", true);
        if (block.getType() == Material.COBWEB) return plugin.getConfig().getBoolean(ROOT + "cobwebs", true);
        return block.getBlockData() instanceof Gate gate && gate.isOpen()
                && plugin.getConfig().getBoolean(ROOT + "open-fence-gates", true);
    }

    private boolean impact(EnderPearl pearl, Player player) {
        Location start = pearl.getLocation();
        World world = pearl.getWorld();
        Vector motion = pearl.getVelocity();
        double distance = motion.length();
        if (!Double.isFinite(distance) || distance < 0.0001 || distance > 5.0) return false;
        if (player.getGameMode() == GameMode.SPECTATOR || player.isInsideVehicle()) return false;
        Location end = start.clone().add(motion);
        if (!loaded(world, start.getBlockX()-1, start.getBlockZ()-1)
                || !loaded(world, start.getBlockX()+1, start.getBlockZ()+1)
                || !loaded(world, end.getBlockX()-1, end.getBlockZ()-1)
                || !loaded(world, end.getBlockX()+1, end.getBlockZ()+1)
                || !loaded(world, start.getBlockX()-1, end.getBlockZ()+1)
                || !loaded(world, end.getBlockX()+1, start.getBlockZ()-1)) return false;
        Vector direction = motion.clone().normalize();
        RayTraceResult hit = world.rayTraceBlocks(start, direction, distance, FluidCollisionMode.NEVER, false);
        if (hit == null || hit.getHitBlock() == null || !selected(hit.getHitBlock())) return false;
        double hitDistance = hit.getHitPosition().distance(start.toVector());
        // Never replace a nearer normal block or entity collision.
        RayTraceResult nativeHit = world.rayTraceBlocks(start, direction, distance, FluidCollisionMode.NEVER, true);
        if (nativeHit != null && nativeHit.getHitPosition().distance(start.toVector()) <= hitDistance + 0.00001) return false;
        RayTraceResult entityHit = world.rayTraceEntities(start, direction, hitDistance, 0.3,
                entity -> !entity.equals(pearl) && pearl.canHitEntity(entity));
        if (entityHit != null) return false;
        // Legacy approximation: land at the pearl's pre-impact location, not beyond the obstacle.
        Location destination = start.clone();
        destination.setYaw(player.getLocation().getYaw());
        destination.setPitch(player.getLocation().getPitch());
        if (!safe(destination)) return false;
        pearl.remove();
        if (player.teleport(destination, PlayerTeleportEvent.TeleportCause.ENDER_PEARL)) {
            player.setFallDistance(0);
            if (player.getGameMode() != GameMode.CREATIVE)
                player.damage(5.0, DamageSource.builder(DamageType.FALL).build());
        }
        return true;
    }

    private boolean loaded(World world, int x, int z) { return world.isChunkLoaded(x >> 4, z >> 4); }

    private boolean safe(Location at) {
        World world = at.getWorld();
        if (at.getY() < world.getMinHeight() || at.getY()+1.8 >= world.getMaxHeight()) return false;
        // Conservative standing-player clearance check: do not add new wall clipping.
        for (double dx : new double[]{-0.301, 0.301})
            for (double dz : new double[]{-0.301, 0.301})
                if (!world.getWorldBorder().isInside(at.clone().add(dx,0,dz))) return false;
        for (int x=(int)Math.floor(at.getX()-0.301); x<=(int)Math.floor(at.getX()+0.301); x++)
            for (int z=(int)Math.floor(at.getZ()-0.301); z<=(int)Math.floor(at.getZ()+0.301); z++)
                for (int y=at.getBlockY(); y<=(int)Math.floor(at.getY()+1.8); y++)
                    if (!loaded(world,x,z) || !world.getBlockAt(x,y,z).isPassable()) return false;
        return true;
    }
}

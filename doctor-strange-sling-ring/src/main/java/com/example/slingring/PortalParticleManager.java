package com.example.slingring;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import qouteall.imm_ptl.core.portal.Portal;

/**
 * Draws the spinning golden-orange Doctor Strange spark ring around the exact circular
 * perimeter of every active Sling Ring portal.
 */
public final class PortalParticleManager {
    private static final Map<UUID, Portal> TRACKED = new LinkedHashMap<>();

    // Bright Doctor Strange gold inner rim + fiery orange outer rim
    private static final DustParticleOptions INNER_GOLD =
        new DustParticleOptions(new Vector3f(1.0f, 0.74f, 0.14f), 0.90f);
    private static final DustParticleOptions OUTER_ORANGE =
        new DustParticleOptions(new Vector3f(1.0f, 0.36f, 0.03f), 1.15f);

    private static final int POINTS_PER_RING = 24;

    private PortalParticleManager() {}

    public static void track(Portal portal) {
        TRACKED.put(portal.getUUID(), portal);
    }

    public static void untrack(UUID portalUuid) {
        TRACKED.remove(portalUuid);
    }

    public static void tick(MinecraftServer server) {
        int ticks = server.getTickCount();
        // Run every 2 ticks to keep the ring lush without spamming network packets
        if (ticks % 2 != 0 || TRACKED.isEmpty()) {
            return;
        }

        double spinPhase = ticks * 0.24;
        Iterator<Map.Entry<UUID, Portal>> it = TRACKED.entrySet().iterator();

        while (it.hasNext()) {
            Portal portal = it.next().getValue();
            if (portal == null || portal.isRemoved()) {
                it.remove();
                continue;
            }
            if (!(portal.level() instanceof ServerLevel level)) {
                continue;
            }

            Vec3 center = portal.getOriginPos();
            if (!level.isLoaded(BlockPos.containing(center))) {
                continue;
            }

            Vec3 u = portal.axisW.normalize();
            Vec3 v = portal.axisH.normalize();
            double radiusW = portal.width * 0.5;
            double radiusH = portal.height * 0.5;

            for (int i = 0; i < POINTS_PER_RING; i++) {
                double angle = (Math.PI * 2.0 * i / POINTS_PER_RING) + spinPhase;
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);

                // Inner glowing gold ring hugging the circular portal cutout
                double ix = center.x + u.x * (cos * radiusW * 0.98) + v.x * (sin * radiusH * 0.98);
                double iy = center.y + u.y * (cos * radiusW * 0.98) + v.y * (sin * radiusH * 0.98);
                double iz = center.z + u.z * (cos * radiusW * 0.98) + v.z * (sin * radiusH * 0.98);
                level.sendParticles(INNER_GOLD, ix, iy, iz, 1, 0.01, 0.01, 0.01, 0.0);

                // Outer fiery orange halo floating slightly around the edge
                double ox = center.x + u.x * (cos * radiusW * 1.06) + v.x * (sin * radiusH * 1.06);
                double oy = center.y + u.y * (cos * radiusW * 1.06) + v.y * (sin * radiusH * 1.06);
                double oz = center.z + u.z * (cos * radiusW * 1.06) + v.z * (sin * radiusH * 1.06);
                level.sendParticles(OUTER_ORANGE, ox, oy, oz, 1, 0.03, 0.03, 0.03, 0.0);

                // Tangential small sparks flying off the spinning ring
                if ((i + ticks) % 4 == 0) {
                    // Tangent direction: derivative of (cos, sin) is (-sin, cos)
                    double tx = (u.x * -sin + v.x * cos) * 0.04;
                    double ty = (u.y * -sin + v.y * cos) * 0.04;
                    double tz = (u.z * -sin + v.z * cos) * 0.04;
                    level.sendParticles(
                        ParticleTypes.SMALL_FLAME,
                        ox, oy, oz,
                        0, // count=0 enables explicit velocity vector (tx, ty, tz)
                        tx, ty, tz,
                        1.0
                    );
                }
            }
        }
    }

    /**
     * Quick burst of orange sparks when marking Point A or closing a portal.
     */
    public static void spawnBurst(ServerLevel level, Vec3 center, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / count;
            double x = center.x + Math.cos(angle) * radius * 0.65;
            double y = center.y + Math.sin(angle) * radius * 0.65;
            double z = center.z;
            level.sendParticles(OUTER_ORANGE, x, y, z, 1, 0.15, 0.15, 0.15, 0.02);
            level.sendParticles(ParticleTypes.SMALL_FLAME, x, y, z, 1, 0.1, 0.1, 0.1, 0.02);
        }
    }
}

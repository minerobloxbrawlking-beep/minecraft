package com.example.slingring;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import qouteall.imm_ptl.core.portal.GeometryPortalShape;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.q_misc_util.my_util.DQuaternion;

/**
 * Spawns circular, two-way, double-sided Immersive Portals linked between two points
 * (same dimension or cross-dimension).
 */
public final class PortalSpawner {
    public static final String TAG_PORTAL = "sling_ring_portal";
    public static final String TAG_PARTICLES = "sling_ring_particles";
    public static final String TAG_OWNER_PREFIX = "sling_owner_";
    public static final String TAG_PAIR_PREFIX = "sling_pair_";

    public static final double DEFAULT_RADIUS = 1.4; // 2.8-block diameter circle
    private static final int CIRCLE_SEGMENTS = 32;

    private PortalSpawner() {}

    /**
     * Builds a smooth circle shape in Immersive Portals local coordinates
     * ([-radius, +radius] along width and height).
     *
     * NOTE for newer Immersive Portals (MC 1.20.4 / 1.21+):
     * `portal.specialShape` was refactored to PortalShape / SpecialFlatPortalShape.
     * See README.md for the 2-line update if porting off 1.20.1.
     */
    public static GeometryPortalShape createCircleShape(double radius, int segments) {
        GeometryPortalShape shape = new GeometryPortalShape();
        shape.triangles = new ArrayList<>(segments);

        double twoPi = Math.PI * 2.0;
        for (int i = 0; i < segments; i++) {
            double a1 = twoPi * i / segments;
            double a2 = twoPi * (i + 1) / segments;
            shape.triangles.add(new GeometryPortalShape.TriangleInPlane(
                0.0, 0.0,
                radius * Math.cos(a1), radius * Math.sin(a1),
                radius * Math.cos(a2), radius * Math.sin(a2)
            ));
        }
        return shape;
    }

    /**
     * Returns a clean unit-length horizontal normal vector from a player's yaw angle.
     */
    public static Vec3 horizontalForwardFromYaw(float yawDegrees) {
        double rad = Math.toRadians(yawDegrees);
        double x = -Math.sin(rad);
        double z = Math.cos(rad);
        Vec3 v = new Vec3(x, 0.0, z);
        return v.lengthSqr() < 1.0e-6 ? new Vec3(0.0, 0.0, 1.0) : v.normalize();
    }

    /**
     * Computes the Y-axis rotation in degrees that maps horizontal vector `from` to `to`
     * using Minecraft's right-handed Y-up coordinate system.
     */
    private static double horizontalAngleDegrees(Vec3 from, Vec3 to) {
        double dot = from.x * to.x + from.z * to.z;
        double crossY = from.z * to.x - from.x * to.z;
        return Math.toDegrees(Math.atan2(crossY, dot));
    }

    /**
     * Creates a linked circular see-through portal pair (4 portal entities total:
     * front & back at A, front & back at B) so players can look and walk through
     * from either side at either end.
     */
    public static UUID spawnPortalPair(
        ServerLevel levelA,
        Vec3 centerA,
        Vec3 normalA,
        ServerLevel levelB,
        Vec3 centerB,
        Vec3 normalB,
        double radius,
        UUID ownerUuid
    ) {
        Vec3 nA = new Vec3(normalA.x, 0.0, normalA.z).normalize();
        Vec3 nB = new Vec3(normalB.x, 0.0, normalB.z).normalize();
        Vec3 up = new Vec3(0.0, 1.0, 0.0);

        Vec3 axisWA = up.cross(nA).normalize();
        Vec3 axisWB = up.cross(nB).normalize();

        // Walking INTO A along -nA exits B heading along +nB (so nA maps to -nB).
        double rotAtoB = horizontalAngleDegrees(nA, nB.scale(-1.0));
        double rotBtoA = -rotAtoB;

        UUID pairId = UUID.randomUUID();
        String ownerTag = ownerUuid != null ? TAG_OWNER_PREFIX + ownerUuid : null;
        String pairTag = TAG_PAIR_PREFIX + pairId;

        double diameter = radius * 2.0;

        // Front & back at Point A (only front gets particle tag so the ring isn't doubled)
        Portal aFront = createSinglePortal(
            levelA, centerA, levelB, centerB, axisWA, up, diameter, radius, rotAtoB,
            true, ownerTag, pairTag
        );
        Portal aBack = createSinglePortal(
            levelA, centerA, levelB, centerB, axisWA.scale(-1.0), up, diameter, radius, rotAtoB,
            false, ownerTag, pairTag
        );

        // Front & back at Point B
        Portal bFront = createSinglePortal(
            levelB, centerB, levelA, centerA, axisWB, up, diameter, radius, rotBtoA,
            true, ownerTag, pairTag
        );
        Portal bBack = createSinglePortal(
            levelB, centerB, levelA, centerA, axisWB.scale(-1.0), up, diameter, radius, rotBtoA,
            false, ownerTag, pairTag
        );

        spawnAndTrack(levelA, aFront, true);
        spawnAndTrack(levelA, aBack, false);
        spawnAndTrack(levelB, bFront, true);
        spawnAndTrack(levelB, bBack, false);

        return pairId;
    }

    private static Portal createSinglePortal(
        ServerLevel originLevel,
        Vec3 originPos,
        ServerLevel destLevel,
        Vec3 destPos,
        Vec3 axisW,
        Vec3 axisH,
        double diameter,
        double radius,
        double yRotDeg,
        boolean emitParticles,
        String ownerTag,
        String pairTag
    ) {
        Portal portal = Portal.entityType.create(originLevel);
        if (portal == null) {
            throw new IllegalStateException("Could not create Immersive Portals Portal entity!");
        }

        portal.setOriginPos(originPos);
        portal.setDestinationDimension(destLevel.dimension());
        portal.setDestination(destPos);
        portal.setOrientationAndSize(axisW, axisH, diameter, diameter);

        // Apply circular shape
        portal.specialShape = createCircleShape(radius, CIRCLE_SEGMENTS);
        portal.cullableXStart = 0.0;
        portal.cullableXEnd = 0.0;
        portal.cullableYStart = 0.0;
        portal.cullableYEnd = 0.0;

        if (Math.abs(yRotDeg) > 0.5) {
            portal.setRotationTransformation(
                DQuaternion.rotationByDegrees(new Vec3(0.0, 1.0, 0.0), yRotDeg)
            );
        }

        portal.addTag(TAG_PORTAL);
        portal.addTag(pairTag);
        if (ownerTag != null) {
            portal.addTag(ownerTag);
        }
        if (emitParticles) {
            portal.addTag(TAG_PARTICLES);
        }

        return portal;
    }

    private static void spawnAndTrack(ServerLevel level, Portal portal, boolean emitParticles) {
        level.addFreshEntity(portal);
        portal.reloadAndSyncToClient();
        if (emitParticles) {
            PortalParticleManager.track(portal);
        }
    }

    /**
     * Closes all loaded Sling Ring portals (optionally filtered to a single owner UUID).
     * Returns the number of portal entities removed (4 per double-sided pair).
     */
    public static int removePortals(MinecraftServer server, UUID ownerUuid) {
        int removed = 0;
        String ownerTag = ownerUuid != null ? TAG_OWNER_PREFIX + ownerUuid : null;

        for (ServerLevel level : server.getAllLevels()) {
            List<Entity> toRemove = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Portal && entity.getTags().contains(TAG_PORTAL)) {
                    if (ownerTag == null || entity.getTags().contains(ownerTag)) {
                        toRemove.add(entity);
                    }
                }
            }
            for (Entity entity : toRemove) {
                PortalParticleManager.spawnBurst(
                    level,
                    entity.position(),
                    1.2,
                    18
                );
                PortalParticleManager.untrack(entity.getUUID());
                entity.discard();
                removed++;
            }
        }
        return removed;
    }
}

package com.example.slingring;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Sling Ring item:
 * - Right-click once: marks Portal A (origin).
 * - Right-click somewhere else (even another dimension!): spawns the circular orange portal A <-> B.
 * - Shift + Right-click: cancels pending Portal A, or closes your active portals.
 */
public class SlingRingItem extends Item {
    private static final String KEY_HAS_ORIGIN = "HasOrigin";
    private static final String KEY_ORIGIN_DIM = "OriginDim";
    private static final String KEY_OX = "OriginX";
    private static final String KEY_OY = "OriginY";
    private static final String KEY_OZ = "OriginZ";
    private static final String KEY_ONX = "OriginNX";
    private static final String KEY_ONZ = "OriginNZ";
    public static final String KEY_RADIUS = "PortalRadius";

    public SlingRingItem(Properties properties) {
        super(properties);
    }

    public static double getRadius(ItemStack stack) {
        if (stack.hasTag() && stack.getTag().contains(KEY_RADIUS)) {
            double r = stack.getTag().getDouble(KEY_RADIUS);
            return Math.max(0.8, Math.min(6.0, r));
        }
        return PortalSpawner.DEFAULT_RADIUS;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        // Subtle enchanted shimmer while an origin anchor is stored
        return stack.hasTag() && stack.getTag().getBoolean(KEY_HAS_ORIGIN);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }

        ServerLevel serverLevel = (ServerLevel) level;
        MinecraftServer server = serverLevel.getServer();
        CompoundTag tag = stack.getOrCreateTag();
        double radius = getRadius(stack);

        // Shift + Right-click: cancel anchor OR close active portals
        if (player.isShiftKeyDown()) {
            if (tag.getBoolean(KEY_HAS_ORIGIN)) {
                tag.putBoolean(KEY_HAS_ORIGIN, false);
                player.displayClientMessage(
                    Component.literal("Portal origin cancelled.").withStyle(ChatFormatting.YELLOW),
                    true
                );
                serverLevel.playSound(
                    null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.3f
                );
            } else {
                int removed = PortalSpawner.removePortals(server, player.getUUID());
                if (removed > 0) {
                    int pairs = Math.max(1, removed / 4);
                    player.displayClientMessage(
                        Component.literal("Closed " + pairs + " Sling Ring portal" + (pairs == 1 ? "" : "s") + ".")
                            .withStyle(ChatFormatting.GOLD),
                        true
                    );
                    serverLevel.playSound(
                        null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 0.9f
                    );
                } else {
                    player.displayClientMessage(
                        Component.literal("No active Sling Ring portals to close.").withStyle(ChatFormatting.GRAY),
                        true
                    );
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, false);
        }

        // Compute upright portal placement 2.5 blocks in front of the player, resting on the ground
        Vec3 forward = PortalSpawner.horizontalForwardFromYaw(player.getYRot());
        Vec3 portalCenter = new Vec3(
            player.getX() + forward.x * 2.5,
            player.getY() + radius,
            player.getZ() + forward.z * 2.5
        );

        // Step 1: store Point A
        if (!tag.getBoolean(KEY_HAS_ORIGIN)) {
            tag.putBoolean(KEY_HAS_ORIGIN, true);
            tag.putString(KEY_ORIGIN_DIM, serverLevel.dimension().location().toString());
            tag.putDouble(KEY_OX, portalCenter.x);
            tag.putDouble(KEY_OY, portalCenter.y);
            tag.putDouble(KEY_OZ, portalCenter.z);
            tag.putDouble(KEY_ONX, forward.x);
            tag.putDouble(KEY_ONZ, forward.z);

            PortalParticleManager.spawnBurst(serverLevel, portalCenter, radius, 16);
            serverLevel.playSound(
                null, portalCenter.x, portalCenter.y, portalCenter.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.2f
            );

            player.displayClientMessage(
                Component.literal(String.format(
                    "Portal A set at (%.1f, %.1f, %.1f). Right-click elsewhere to open!",
                    portalCenter.x, portalCenter.y, portalCenter.z
                )).withStyle(ChatFormatting.GOLD),
                true
            );
            return InteractionResultHolder.sidedSuccess(stack, false);
        }

        // Step 2: spawn circular see-through portal from Point A to Point B
        ResourceLocation dimLoc = new ResourceLocation(tag.getString(KEY_ORIGIN_DIM));
        ResourceKey<Level> originKey = ResourceKey.create(Registries.DIMENSION, dimLoc);
        ServerLevel originLevel = server.getLevel(originKey);

        if (originLevel == null) {
            tag.putBoolean(KEY_HAS_ORIGIN, false);
            player.displayClientMessage(
                Component.literal("Saved origin dimension could not be found — anchor reset.")
                    .withStyle(ChatFormatting.RED),
                true
            );
            return InteractionResultHolder.fail(stack);
        }

        Vec3 originCenter = new Vec3(tag.getDouble(KEY_OX), tag.getDouble(KEY_OY), tag.getDouble(KEY_OZ));
        Vec3 originNormal = new Vec3(tag.getDouble(KEY_ONX), 0.0, tag.getDouble(KEY_ONZ)).normalize();

        // Prevent spawning A and B on the exact same block
        if (originLevel == serverLevel && originCenter.distanceTo(portalCenter) < 1.5) {
            player.displayClientMessage(
                Component.literal("Move a little further away from Portal A first!")
                    .withStyle(ChatFormatting.YELLOW),
                true
            );
            return InteractionResultHolder.fail(stack);
        }

        PortalSpawner.spawnPortalPair(
            originLevel, originCenter, originNormal,
            serverLevel, portalCenter, forward,
            radius,
            player.getUUID()
        );

        tag.putBoolean(KEY_HAS_ORIGIN, false);

        serverLevel.playSound(
            null, portalCenter.x, portalCenter.y, portalCenter.z,
            SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f, 0.85f
        );
        originLevel.playSound(
            null, originCenter.x, originCenter.y, originCenter.z,
            SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f, 0.85f
        );
        PortalParticleManager.spawnBurst(serverLevel, portalCenter, radius, 24);
        PortalParticleManager.spawnBurst(originLevel, originCenter, radius, 24);

        player.displayClientMessage(
            Component.literal("Portal opened! Shift + Right-click to close.")
                .withStyle(ChatFormatting.GOLD),
            true
        );

        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(
        ItemStack stack,
        @Nullable Level level,
        List<Component> tooltip,
        TooltipFlag flag
    ) {
        tooltip.add(Component.translatable("item.slingring.sling_ring.tooltip1")
            .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("item.slingring.sling_ring.tooltip2")
            .withStyle(ChatFormatting.GRAY));
        if (stack.hasTag() && stack.getTag().getBoolean(KEY_HAS_ORIGIN)) {
            CompoundTag t = stack.getTag();
            tooltip.add(Component.literal(String.format(
                "Anchor: %s (%.1f, %.1f, %.1f)",
                t.getString(KEY_ORIGIN_DIM),
                t.getDouble(KEY_OX), t.getDouble(KEY_OY), t.getDouble(KEY_OZ)
            )).withStyle(ChatFormatting.YELLOW));
        }
    }
}

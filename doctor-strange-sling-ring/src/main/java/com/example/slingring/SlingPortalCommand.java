package com.example.slingring;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Helper commands:
 *  /slingportal open <x1> <y1> <z1> <x2> <y2> <z2>
 *  /slingportal radius <1.0..6.0>
 *  /slingportal clear
 *  /slingportal give
 */
public final class SlingPortalCommand {
    private SlingPortalCommand() {}

    public static void register(
        CommandDispatcher<CommandSourceStack> dispatcher,
        CommandBuildContext registryAccess,
        Commands.CommandSelection environment
    ) {
        dispatcher.register(
            Commands.literal("slingportal")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("open")
                    .then(Commands.argument("from", Vec3Argument.vec3())
                        .then(Commands.argument("to", Vec3Argument.vec3())
                            .executes(ctx -> {
                                CommandSourceStack src = ctx.getSource();
                                ServerLevel level = src.getLevel();
                                Vec3 from = Vec3Argument.getVec3(ctx, "from");
                                Vec3 to = Vec3Argument.getVec3(ctx, "to");

                                Vec3 forward = src.getEntity() != null
                                    ? PortalSpawner.horizontalForwardFromYaw(src.getEntity().getYRot())
                                    : new Vec3(0.0, 0.0, 1.0);

                                double radius = PortalSpawner.DEFAULT_RADIUS;
                                PortalSpawner.spawnPortalPair(
                                    level, from.add(0.0, radius, 0.0), forward,
                                    level, to.add(0.0, radius, 0.0), forward,
                                    radius,
                                    src.getEntity() != null ? src.getEntity().getUUID() : null
                                );

                                src.sendSuccess(() -> Component.literal(
                                    "Opened circular Doctor Strange portal!"
                                ).withStyle(ChatFormatting.GOLD), true);
                                return 1;
                            })
                        )
                    )
                )
                .then(Commands.literal("radius")
                    .then(Commands.argument("blocks", DoubleArgumentType.doubleArg(0.8, 6.0))
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            ServerPlayer player = src.getPlayerOrException();
                            ItemStack held = player.getMainHandItem();
                            if (!held.is(SlingRingMod.SLING_RING)) {
                                src.sendFailure(Component.literal("Hold a Sling Ring in your main hand first!"));
                                return 0;
                            }
                            double r = DoubleArgumentType.getDouble(ctx, "blocks");
                            held.getOrCreateTag().putDouble(SlingRingItem.KEY_RADIUS, r);
                            src.sendSuccess(() -> Component.literal(
                                String.format("Portal radius set to %.1f blocks (%.1f-block circle).", r, r * 2.0)
                            ).withStyle(ChatFormatting.GOLD), false);
                            return 1;
                        })
                    )
                )
                .then(Commands.literal("clear")
                    .executes(ctx -> {
                        CommandSourceStack src = ctx.getSource();
                        int removed = PortalSpawner.removePortals(src.getServer(), null);
                        int pairs = removed / 4;
                        src.sendSuccess(() -> Component.literal(
                            "Removed " + pairs + " circular portal pair" + (pairs == 1 ? "." : "s.")
                        ).withStyle(ChatFormatting.GOLD), true);
                        return removed;
                    })
                )
                .then(Commands.literal("give")
                    .executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                        player.getInventory().add(new ItemStack(SlingRingMod.SLING_RING));
                        ctx.getSource().sendSuccess(() -> Component.literal(
                            "Gave you a Sling Ring!"
                        ).withStyle(ChatFormatting.GOLD), false);
                        return 1;
                    })
                )
        );
    }
}

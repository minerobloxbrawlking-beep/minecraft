package com.example.slingring;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import qouteall.imm_ptl.core.portal.Portal;

public class SlingRingMod implements ModInitializer {
    public static final String MOD_ID = "slingring";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Item SLING_RING = new SlingRingItem(
        new FabricItemSettings().stacksTo(1).rarity(Rarity.EPIC)
    );

    @Override
    public void onInitialize() {
        Registry.register(
            BuiltInRegistries.ITEM,
            new ResourceLocation(MOD_ID, "sling_ring"),
            SLING_RING
        );

        // Add the Sling Ring to the Tools & Utilities creative tab
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
            .register(entries -> entries.accept(SLING_RING));

        // Register /slingportal command
        CommandRegistrationCallback.EVENT.register(SlingPortalCommand::register);

        // Re-track portals after chunk reloads or server restarts so orange particles keep swirling
        ServerEntityEvents.ENTITY_LOAD.register((entity, serverLevel) -> {
            if (entity instanceof Portal portal
                && portal.getTags().contains(PortalSpawner.TAG_PARTICLES)) {
                PortalParticleManager.track(portal);
            }
        });

        // Tick swirling orange particles around every active circular portal
        ServerTickEvents.END_SERVER_TICK.register(PortalParticleManager::tick);

        LOGGER.info("Doctor Strange Sling Ring initialized (requires Immersive Portals).");
    }
}

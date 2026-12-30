package dev.realisticphysics;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RealisticPhysics implements ModInitializer {
    public static final String MOD_ID = "realisticphysics";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Realistic Physics initialized.");
        StructuralCollapseManager.register();
        LeavesPhysicsManager.register();
        FluidCurrentManager.register();
        MobPhysicsManager.register();
    }
}

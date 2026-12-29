package dev.realisticphysics;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RealisticPhysics implements ModInitializer {
    public static final String MOD_ID = "realisticphysics";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerWorld serverWorld && !state.isAir()) {
                spawnDebris(serverWorld, pos, state);
            }
        });

        LOGGER.info("Realistic Physics initialized: lightweight debris prototype enabled.");
    }

    private static void spawnDebris(ServerWorld world, BlockPos pos, BlockState state) {
        // Keep the first implementation deliberately bounded for low-memory devices.
        int particleCount = 8;
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;

        world.spawnParticles(
                new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
                x, y, z,
                particleCount,
                0.28, 0.28, 0.28,
                0.12
        );
    }
}

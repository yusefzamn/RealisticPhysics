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
    private static final int MAX_DEBRIS_PARTICLES = 6;

    @Override
    public void onInitialize() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(world instanceof ServerWorld serverWorld) || state.isAir()) return;
            spawnBreakDebris(serverWorld, pos, state);
        });
        LOGGER.info("Realistic Physics initialized (experimental debris prototype).");
    }

    private static void spawnBreakDebris(ServerWorld world, BlockPos pos, BlockState state) {
        world.spawnParticles(
                new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                MAX_DEBRIS_PARTICLES, 0.22, 0.22, 0.22, 0.035
        );
    }
}

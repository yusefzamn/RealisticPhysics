package dev.realisticphysics;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RealisticPhysics implements ModInitializer {
    public static final String MOD_ID = "realisticphysics";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    // Hard limits keep mining large areas from flooding low-memory devices with entities.
    private static final int MAX_DEBRIS_PARTICLES = 6;
    private static final int MAX_ACTIVE_DEBRIS_NEAR_PLAYER = 4;
    private static final double DEBRIS_LIMIT_RADIUS = 12.0;

    @Override
    public void onInitialize() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(world instanceof ServerWorld serverWorld) || state.isAir()) return;

            spawnBreakParticles(serverWorld, pos, state);
            spawnPhysicalDebris(serverWorld, pos, state);
        });

        LOGGER.info("Realistic Physics initialized (bounded falling-block debris).");
    }

    private static void spawnBreakParticles(ServerWorld world, BlockPos pos, BlockState state) {
        world.spawnParticles(
                new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                MAX_DEBRIS_PARTICLES, 0.22, 0.22, 0.22, 0.035
        );
    }

    private static void spawnPhysicalDebris(ServerWorld world, BlockPos pos, BlockState state) {
        // Never turn inventories or other block-entity data into disposable debris.
        if (state.hasBlockEntity() || state.getCollisionShape(world, pos).isEmpty()) return;

        Box nearby = new Box(pos).expand(DEBRIS_LIMIT_RADIUS);
        long activeDebris = world.getEntitiesByClass(
                FallingBlockEntity.class, nearby, FallingBlockEntity::isAlive
        ).size();
        if (activeDebris >= MAX_ACTIVE_DEBRIS_NEAR_PLAYER) return;

        FallingBlockEntity debris = FallingBlockEntity.spawnFromBlock(world, pos, state);
        debris.setDestroyedOnLanding();
        debris.dropItem = false;

        Random random = world.getRandom();
        debris.setVelocity(
                (random.nextDouble() - 0.5) * 0.14,
                0.08 + random.nextDouble() * 0.10,
                (random.nextDouble() - 0.5) * 0.14
        );
    }
}

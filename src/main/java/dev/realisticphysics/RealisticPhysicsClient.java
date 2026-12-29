package dev.realisticphysics;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

public final class RealisticPhysicsClient implements ClientModInitializer {
    private static final int FRAGMENTS_PER_BREAK = 8;
    private static final int MAX_FRAGMENTS_PER_TICK = 48;
    private static final int MAX_DUST_PER_TICK = 24;
    private static int fragmentsThisTick;
    private static int dustThisTick;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            fragmentsThisTick = 0;
            dustThisTick = 0;
        });
        RealisticPhysics.LOGGER.info("Client 3D block-fragment physics initialized.");
    }

    /**
     * Emits a single capped block-textured puff when a custom fragment hits a
     * solid surface. This is visual feedback only; it never changes the block.
     */
    public static void spawnFragmentImpactDust(
            ClientWorld world, BlockPos pos,
            double x, double y, double z,
            double velocityX, double velocityY, double velocityZ
    ) {
        if (dustThisTick >= MAX_DUST_PER_TICK
                || !world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
            return;
        }

        BlockState impactState = world.getBlockState(pos);
        if (impactState.isAir() || !impactState.isSolidBlock(world, pos)) {
            return;
        }

        double speedSquared = velocityX * velocityX
                + velocityY * velocityY + velocityZ * velocityZ;
        if (speedSquared < 0.0064) {
            return;
        }

        BlockStateParticleEffect dust =
                new BlockStateParticleEffect(ParticleTypes.BLOCK, impactState);
        world.addParticle(
                dust, x, y, z,
                velocityX * 0.08, 0.025, velocityZ * 0.08
        );
        dustThisTick++;
    }

    /**
     * Called from ClientWorld.addBlockBreakParticles so local, remote and
     * server-broadcast block-break effects share one path without double-spawning.
     */
    public static void spawnBlockBreakEffects(ClientWorld world, BlockPos pos, BlockState state) {
        if (state.isAir()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.world != world) return;

        Random random = Random.create();
        double centerX = pos.getX() + 0.5;
        double centerZ = pos.getZ() + 0.5;
        int fragmentCount = Math.min(FRAGMENTS_PER_BREAK,
                Math.max(0, MAX_FRAGMENTS_PER_TICK - fragmentsThisTick));

        for (int i = 0; i < fragmentCount; i++) {
            double x = pos.getX() + 0.18 + random.nextDouble() * 0.64;
            double y = pos.getY() + 0.18 + random.nextDouble() * 0.64;
            double z = pos.getZ() + 0.18 + random.nextDouble() * 0.64;
            double vx = (x - centerX) * 0.72 + (random.nextDouble() - 0.5) * 0.16;
            double vy = 0.10 + random.nextDouble() * 0.24;
            double vz = (z - centerZ) * 0.72 + (random.nextDouble() - 0.5) * 0.16;

            client.particleManager.addParticle(new BlockFragmentParticle(
                    world, x, y, z, vx, vy, vz, state, pos,
                    0.07f + random.nextFloat() * 0.11f,
                    0.07f + random.nextFloat() * 0.11f,
                    0.07f + random.nextFloat() * 0.11f,
                    (random.nextFloat() - 0.5f) * 0.38f,
                    (random.nextFloat() - 0.5f) * 0.38f,
                    (random.nextFloat() - 0.5f) * 0.38f
            ));
            fragmentsThisTick++;
        }

        int dustCount = Math.min(4, Math.max(0, MAX_DUST_PER_TICK - dustThisTick));
        BlockStateParticleEffect dust = new BlockStateParticleEffect(ParticleTypes.BLOCK, state);
        for (int i = 0; i < dustCount; i++) {
            double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
            double y = pos.getY() + 0.2 + random.nextDouble() * 0.6;
            double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
            client.particleManager.addParticle(dust, x, y, z,
                    (random.nextDouble() - 0.5) * 0.08,
                    random.nextDouble() * 0.10,
                    (random.nextDouble() - 0.5) * 0.08);
            dustThisTick++;
        }
    }
}
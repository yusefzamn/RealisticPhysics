package dev.realisticphysics;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.random.Random;

public final class RealisticPhysicsClient implements ClientModInitializer {
    private static final int FRAGMENTS_PER_BREAK = 8;

    @Override
    public void onInitializeClient() {
        ClientPlayerBlockBreakEvents.AFTER.register((world, player, pos, state) -> {
            if (state.isAir() || state.getCollisionShape(world, pos).isEmpty()) return;

            Random random = Random.create();
            MinecraftClient client = MinecraftClient.getInstance();
            double centerX = pos.getX() + 0.5;
            double centerY = pos.getY() + 0.5;
            double centerZ = pos.getZ() + 0.5;

            for (int i = 0; i < FRAGMENTS_PER_BREAK; i++) {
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
            }
        });
        RealisticPhysics.LOGGER.info("Client 3D block-fragment physics initialized.");
    }
}

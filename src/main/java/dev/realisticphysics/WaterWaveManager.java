package dev.realisticphysics;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Client-side surface ripple approximation. Emits short radial splash rings
 * around moving entities that disturb water. This is a particle effect, not
 * a shader or a geometrically displaced water surface.
 */
public final class WaterWaveManager {
    private static final double RADIUS = 10.0;
    private static final double MIN_SPEED_SQUARED = 0.0025;
    private static final int RING_PARTICLES = 10;
    private static final int MAX_PARTICLES_PER_TICK = 50;
    private static int tickCounter;
    private static int emittedThisTick;

    private WaterWaveManager() {
    }

    public static void register() {
        WaterWaveRenderer.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            WaterWaveRenderer.tick();
            tick(client);
        });
        RealisticPhysics.LOGGER.info("Client water surface ripple effects initialized.");
    }

    private static void tick(MinecraftClient client) {
        ClientWorld world = client.world;
        if (world == null || client.player == null) return;

        tickCounter++;
        emittedThisTick = 0;
        if (tickCounter % 4 != 0) return;

        Box area = client.player.getBoundingBox().expand(RADIUS);
        for (Entity entity : world.getEntitiesByClass(
                Entity.class,
                area,
                candidate -> candidate.isAlive()
                        && candidate.isTouchingWater()
                        && candidate.getVelocity().horizontalLengthSquared() >= MIN_SPEED_SQUARED
        )) {
            emitSurfaceRing(world, entity);
            if (emittedThisTick >= MAX_PARTICLES_PER_TICK) return;
        }
    }

    private static void emitSurfaceRing(ClientWorld world, Entity entity) {
        BlockPos waterPos = BlockPos.ofFloored(entity.getX(), entity.getY(), entity.getZ());
        if (!world.getFluidState(waterPos).isIn(FluidTags.WATER)) {
            waterPos = entity.getBlockPos().down();
            if (!world.getFluidState(waterPos).isIn(FluidTags.WATER)) return;
        }

        double surfaceY = waterPos.getY() + 0.88;
        Vec3d velocity = entity.getVelocity();
        double speed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        double strength = Math.min(1.35, 0.55 + speed * 0.9);
        WaterWaveRenderer.addWave(entity.getX(), surfaceY + 0.012, entity.getZ(), strength);
        double particleStrength = Math.min(0.10, 0.035 + speed * 0.12);
        double ringRadius = 0.48 + Math.min(0.22, speed * 0.35);

        for (int i = 0; i < RING_PARTICLES && emittedThisTick < MAX_PARTICLES_PER_TICK; i++) {
            double angle = (Math.PI * 2.0 * i) / RING_PARTICLES;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            double x = entity.getX() + dx * ringRadius;
            double z = entity.getZ() + dz * ringRadius;
            BlockPos sample = BlockPos.ofFloored(x, surfaceY - 0.05, z);
            if (!world.getFluidState(sample).isIn(FluidTags.WATER)) continue;

            world.addParticle(
                    ParticleTypes.SPLASH,
                    x, surfaceY, z,
                    dx * particleStrength + velocity.x * 0.10,
                    0.015 + particleStrength * 0.12,
                    dz * particleStrength + velocity.z * 0.10
            );
            emittedThisTick++;
        }
    }
}

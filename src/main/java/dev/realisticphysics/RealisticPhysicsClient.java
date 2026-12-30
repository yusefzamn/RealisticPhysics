package dev.realisticphysics;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.explosion.Explosion;

public final class RealisticPhysicsClient implements ClientModInitializer {
    private static final int FRAGMENTS_PER_BREAK = 8;
    private static final int MAX_FRAGMENTS_PER_TICK = 48;
    private static final int MAX_DUST_PER_TICK = 24;
    private static int fragmentsThisTick;
    private static int dustThisTick;
    private static final Map<Explosion, List<ExplosionFragmentSource>> EXPLOSION_SNAPSHOTS = new IdentityHashMap<>();

    @Override
    public void onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            fragmentsThisTick = 0;
            dustThisTick = 0;
        });
        WaterWaveManager.register();
        RealisticPhysics.LOGGER.info("Client 3D block-fragment and water-wave effects initialized.");
    }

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

    /** Capture original block states before vanilla removes explosion blocks. */
    public static void captureExplosionFragments(ClientWorld world, Explosion explosion) {
        List<ExplosionFragmentSource> sources = new ArrayList<>();
        int inspected = 0;
        for (BlockPos pos : explosion.getAffectedBlocks()) {
            if (++inspected > 64) break;
            if ((inspected & 1) == 0) continue;
            BlockState state = world.getBlockState(pos);
            if (!state.isAir()) sources.add(new ExplosionFragmentSource(pos.toImmutable(), state));
        }
        if (EXPLOSION_SNAPSHOTS.size() > 32) EXPLOSION_SNAPSHOTS.clear();
        EXPLOSION_SNAPSHOTS.put(explosion, sources);
    }

    /** Creates outward-moving fragments from the pre-explosion block snapshot. */
    public static void spawnExplosionFragments(ClientWorld world, Explosion explosion) {
        List<ExplosionFragmentSource> sources = EXPLOSION_SNAPSHOTS.remove(explosion);
        if (sources == null || sources.isEmpty()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.world != world) return;

        int allowance = Math.min(12, Math.max(0, MAX_FRAGMENTS_PER_TICK - fragmentsThisTick));
        if (allowance == 0) return;

        Vec3d center = explosion.getPosition();
        Random random = Random.create();
        int emitted = 0;
        for (ExplosionFragmentSource source : sources) {
            if (emitted >= allowance) break;
            BlockPos pos = source.pos();
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            BlockState state = source.state();
            double x = pos.getX() + 0.18 + random.nextDouble() * 0.64;
            double y = pos.getY() + 0.18 + random.nextDouble() * 0.64;
            double z = pos.getZ() + 0.18 + random.nextDouble() * 0.64;
            Vec3d outward = new Vec3d(x - center.x, y - center.y, z - center.z);
            outward = outward.lengthSquared() < 1.0E-5
                    ? new Vec3d(0.0, 1.0, 0.0) : outward.normalize();
            double speed = 0.16 + random.nextDouble() * 0.22;
            double vx = outward.x * speed + (random.nextDouble() - 0.5) * 0.07;
            double vy = outward.y * speed + 0.05 + random.nextDouble() * 0.10;
            double vz = outward.z * speed + (random.nextDouble() - 0.5) * 0.07;
            client.particleManager.addParticle(new BlockFragmentParticle(
                    world, x, y, z, vx, vy, vz, state, pos,
                    0.055f + random.nextFloat() * 0.085f,
                    0.055f + random.nextFloat() * 0.085f,
                    0.055f + random.nextFloat() * 0.085f,
                    (random.nextFloat() - 0.5f) * 0.58f,
                    (random.nextFloat() - 0.5f) * 0.58f,
                    (random.nextFloat() - 0.5f) * 0.58f
            ));
            fragmentsThisTick++;
            emitted++;
        }
    }

    private record ExplosionFragmentSource(BlockPos pos, BlockState state) {}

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

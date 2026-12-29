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

    // Keep each block break visually readable without flooding low-memory devices.
    private static final int FRAGMENTS_PER_BREAK = 16;
    private static final double FRAGMENT_SPREAD = 0.28;
    private static final double FRAGMENT_SPEED = 0.12;

    @Override
    public void onInitialize() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(world instanceof ServerWorld serverWorld) || state.isAir()) return;
            spawnBlockFragments(serverWorld, pos, state);
        });

        LOGGER.info("Realistic Physics initialized (lightweight block fragment particles).");
    }

    private static void spawnBlockFragments(ServerWorld world, BlockPos pos, BlockState state) {
        // Vanilla block particles inherit the broken block's texture and use Minecraft's
        // native particle gravity, movement, and collision handling on the client.
        // This deliberately replaces the awkward full-size falling-block entity.
        world.spawnParticles(
                new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                FRAGMENTS_PER_BREAK,
                FRAGMENT_SPREAD, FRAGMENT_SPREAD, FRAGMENT_SPREAD,
                FRAGMENT_SPEED
        );
    }
}

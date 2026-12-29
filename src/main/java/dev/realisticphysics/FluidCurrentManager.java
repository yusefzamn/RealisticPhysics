package dev.realisticphysics;

import java.util.HashSet;
import java.util.Set;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Adds a small, bounded extra current impulse to loose debris.
 *
 * Vanilla remains responsible for fluid propagation, entity buoyancy/drag,
 * collision and the normal fluid-current response. This manager only adds a
 * subtle extra horizontal impulse to item and falling-block debris near players.
 */
public final class FluidCurrentManager {
    private static final long UPDATE_INTERVAL_TICKS = 4L;
    private static final double SEARCH_RADIUS = 12.0;
    private static final double CURRENT_SCALE = 0.35;
    private static final double MAX_IMPULSE = 0.012;
    private static final int MAX_AFFECTED_ENTITIES_PER_WORLD_TICK = 24;

    private FluidCurrentManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(FluidCurrentManager::tick);
        RealisticPhysics.LOGGER.info("Bounded water-current debris interaction initialized.");
    }

    private static void tick(ServerWorld world) {
        if (world.getTime() % UPDATE_INTERVAL_TICKS != 0L || world.getPlayers().isEmpty()) {
            return;
        }

        Set<Integer> processedEntityIds = new HashSet<>();
        int affected = 0;

        for (var player : world.getPlayers()) {
            Box area = player.getBoundingBox().expand(SEARCH_RADIUS);

            for (ItemEntity item : world.getEntitiesByClass(
                    ItemEntity.class, area, entity -> entity.getFluidHeight(FluidTags.WATER) > 0.0
            )) {
                if (processedEntityIds.add(item.getId())) {
                    applyCurrent(world, item);
                    affected++;
                    if (affected >= MAX_AFFECTED_ENTITIES_PER_WORLD_TICK) {
                        return;
                    }
                }
            }

            for (FallingBlockEntity debris : world.getEntitiesByClass(
                    FallingBlockEntity.class, area, entity -> entity.getFluidHeight(FluidTags.WATER) > 0.0
            )) {
                if (processedEntityIds.add(debris.getId())) {
                    applyCurrent(world, debris);
                    affected++;
                    if (affected >= MAX_AFFECTED_ENTITIES_PER_WORLD_TICK) {
                        return;
                    }
                }
            }
        }
    }

    private static void applyCurrent(ServerWorld world, Entity entity) {
        BlockPos pos = entity.getBlockPos();
        FluidState fluid = world.getFluidState(pos);
        if (fluid.isEmpty() || !fluid.isIn(FluidTags.WATER)) {
            return;
        }

        Vec3d flow = fluid.getVelocity(world, pos);
        double horizontalLengthSquared = flow.x * flow.x + flow.z * flow.z;
        if (horizontalLengthSquared < 1.0E-6) {
            return;
        }

        double scale = Math.min(
                MAX_IMPULSE / Math.sqrt(horizontalLengthSquared),
                CURRENT_SCALE
        );
        Vec3d impulse = new Vec3d(flow.x * scale, 0.0, flow.z * scale);
        entity.setVelocity(entity.getVelocity().add(impulse));
    }
}

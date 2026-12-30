package dev.realisticphysics;

import java.util.HashSet;
import java.util.Set;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Adds a small, bounded water response to loose objects, boats and non-player
 * living entities. Vanilla remains responsible for water propagation, drag,
 * collision and the ordinary fluid-current response.
 */
public final class FluidCurrentManager {
    private static final long UPDATE_INTERVAL_TICKS = 4L;
    private static final double SEARCH_RADIUS = 12.0;
    private static final int MAX_AFFECTED_ENTITIES_PER_UPDATE = 32;
    private static final Set<Integer> PROCESSED_ENTITY_IDS = new HashSet<>();

    private FluidCurrentManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(FluidCurrentManager::tick);
        RealisticPhysics.LOGGER.info("Bounded water interaction for debris, boats and mobs initialized.");
    }

    private static void tick(ServerWorld world) {
        if (world.getTime() % UPDATE_INTERVAL_TICKS != 0L || world.getPlayers().isEmpty()) {
            return;
        }

        PROCESSED_ENTITY_IDS.clear();
        int affected = 0;

        for (PlayerEntity player : world.getPlayers()) {
            Box area = player.getBoundingBox().expand(SEARCH_RADIUS);
            for (Entity entity : world.getEntitiesByClass(
                    Entity.class,
                    area,
                    candidate -> isSupportedWaterEntity(candidate)
                            && candidate.getFluidHeight(FluidTags.WATER) > 0.0
            )) {
                if (!PROCESSED_ENTITY_IDS.add(entity.getId())) {
                    continue;
                }
                applyWaterResponse(world, entity);
                if (++affected >= MAX_AFFECTED_ENTITIES_PER_UPDATE) {
                    return;
                }
            }
        }
    }

    private static boolean isSupportedWaterEntity(Entity entity) {
        return entity instanceof ItemEntity
                || entity instanceof FallingBlockEntity
                || entity instanceof BoatEntity
                || (entity instanceof LivingEntity && !(entity instanceof PlayerEntity));
    }

    private static void applyWaterResponse(ServerWorld world, Entity entity) {
        BlockPos bodyPos = entity.getBlockPos();
        BlockPos feetPos = BlockPos.ofFloored(
                entity.getX(),
                entity.getBoundingBox().minY + 0.05,
                entity.getZ()
        );

        Vec3d flow = getWaterFlow(world, bodyPos);
        if (flow == null && !feetPos.equals(bodyPos)) {
            flow = getWaterFlow(world, feetPos);
        }
        if (flow != null) {
            double horizontalLengthSquared = flow.x * flow.x + flow.z * flow.z;
            if (horizontalLengthSquared >= 1.0E-6) {
                double impulse = entity instanceof LivingEntity ? 0.012
                        : entity instanceof BoatEntity ? 0.024 : 0.018;
                double inverseLength = 1.0 / Math.sqrt(horizontalLengthSquared);
                entity.setVelocity(entity.getVelocity().add(
                        flow.x * inverseLength * impulse,
                        0.0,
                        flow.z * inverseLength * impulse
                ));
            }
        }

        // Falling-block debris receives a tiny lift while submerged. This is
        // deliberately weak; it complements rather than replaces vanilla fluid
        // drag and collision, and does not alter water block states.
        if (entity instanceof FallingBlockEntity) {
            double submerged = entity.getFluidHeight(FluidTags.WATER);
            double lift = Math.min(0.003, 0.0005 + submerged * 0.001);
            entity.setVelocity(entity.getVelocity().add(0.0, lift, 0.0));
        }
    }

    private static Vec3d getWaterFlow(ServerWorld world, BlockPos pos) {
        FluidState fluid = world.getFluidState(pos);
        if (fluid.isEmpty() || !fluid.isIn(FluidTags.WATER)) {
            return null;
        }
        return fluid.getVelocity(world, pos);
    }
}

package dev.realisticphysics;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SideShapeType;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.explosion.Explosion;
import net.minecraft.world.World;

/**
 * Conservative, server-authoritative support-loss handling.
 *
 * All safe, breakable full-cube blocks participate. A bounded six-direction
 * scan finds their connected component. A component is kept in place if any
 * member touches a non-eligible block and both facing sides satisfy Minecraft's
 * CENTER side-support test. Members must be full cubes because connectivity is
 * currently grid-based, not shape-based.
 * Components that exceed the scan limit or contain unsafe members are left
 * untouched rather than partially collapsed.
 */
public final class StructuralCollapseManager {
    private static final int MAX_PENDING_PER_WORLD = 64;
    private static final int MAX_CHECKS_PER_WORLD_TICK = 2;
    private static final int MAX_ACTIVE_FALLING_BLOCKS_NEARBY = 8;
    private static final int MAX_COMPONENT_BLOCKS = 32;
    private static final int MAX_COMPONENT_RADIUS = 6;
    private static final double ACTIVE_ENTITY_RADIUS = 16.0;
    private static final double MAX_EXPLOSION_IMPULSE = 0.42;

    private static final Map<RegistryKey<World>, PendingChecks> PENDING = new HashMap<>();

    private StructuralCollapseManager() {
    }

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerWorld serverWorld) {
                // A neighboring eligible full-cube block is a candidate only when
                // the removed block actually supported it at their shared face.
                // Adjacency alone must not trigger a collapse check.
                for (Direction direction : Direction.values()) {
                    BlockPos neighbor = pos.offset(direction);
                    if (!isChunkLoaded(serverWorld, neighbor)) {
                        continue;
                    }

                    BlockState neighborState = serverWorld.getBlockState(neighbor);
                    if (isEligibleStructuralBlock(serverWorld, neighbor, neighborState)
                            && state.isSideSolid(
                                    serverWorld, pos, direction, SideShapeType.CENTER)
                            && neighborState.isSideSolid(
                                    serverWorld, neighbor, direction.getOpposite(), SideShapeType.CENTER)) {
                        enqueue(serverWorld, neighbor, false);
                    }
                }
            }
        });

        ServerTickEvents.END_WORLD_TICK.register(StructuralCollapseManager::process);
        ServerWorldEvents.UNLOAD.register((server, world) ->
                PENDING.remove(world.getRegistryKey())
        );
        RealisticPhysics.LOGGER.info("Bounded full-cube structural support checks initialized.");
    }

    private static void enqueue(ServerWorld world, BlockPos candidate, boolean confirmedCollapse) {
        enqueue(world, candidate, confirmedCollapse, Vec3d.ZERO);
    }

    private static void enqueue(ServerWorld world, BlockPos candidate, boolean confirmedCollapse, Vec3d impulse) {
        PendingChecks pending = PENDING.computeIfAbsent(
                world.getRegistryKey(),
                ignored -> new PendingChecks()
        );
        BlockPos immutablePos = candidate.toImmutable();

        if (pending.queued.contains(immutablePos)) {
            if (confirmedCollapse) {
                pending.confirmedCollapse.add(immutablePos);
            }
            if (impulse.lengthSquared() > 0.0) pending.impulses.merge(immutablePos, impulse, (a, b) -> a.lengthSquared() >= b.lengthSquared() ? a : b);
            return;
        }

        if (pending.positions.size() >= MAX_PENDING_PER_WORLD) {
            return;
        }

        pending.queued.add(immutablePos);
        if (confirmedCollapse) {
            pending.confirmedCollapse.add(immutablePos);
        }
        pending.positions.addLast(immutablePos);
        if (impulse.lengthSquared() > 0.0) pending.impulses.put(immutablePos, impulse);
    }

    private static boolean enqueueConfirmedComponent(ServerWorld world, List<BlockPos> members) {
        PendingChecks pending = PENDING.computeIfAbsent(
                world.getRegistryKey(),
                ignored -> new PendingChecks()
        );

        int additionalPositions = 0;
        for (BlockPos member : members) {
            if (!pending.queued.contains(member)) {
                additionalPositions++;
            }
        }

        // Reserve capacity for the whole component before changing the queue.
        // This prevents a busy world from receiving a partial group collapse.
        if (pending.positions.size() + additionalPositions > MAX_PENDING_PER_WORLD) {
            return false;
        }

        for (BlockPos member : members) {
            BlockPos immutablePos = member.toImmutable();
            if (pending.queued.add(immutablePos)) {
                pending.positions.addLast(immutablePos);
            }
            pending.confirmedCollapse.add(immutablePos);
        }
        return true;
    }

    private static void process(ServerWorld world) {
        RegistryKey<World> worldKey = world.getRegistryKey();
        PendingChecks pending = PENDING.get(worldKey);
        if (pending == null) {
            return;
        }

        int checks = 0;
        while (checks < MAX_CHECKS_PER_WORLD_TICK && !pending.positions.isEmpty()) {
            BlockPos pos = pending.positions.removeFirst();
            pending.queued.remove(pos);
            boolean confirmedCollapse = pending.confirmedCollapse.remove(pos);
            checks++;

            // Never inspect a queued position in an unloaded chunk.
            if (!isChunkLoaded(world, pos)) {
                continue;
            }
            BlockState state = world.getBlockState(pos);
            if (!isEligibleStructuralBlock(world, pos, state)) {
                continue;
            }

            if (!confirmedCollapse) {
                Component component = inspectComponent(world, pos);
                // A null result means the scan was too large or encountered an
                // unsafe member. Fail closed: never partially collapse it.
                if (component == null || component.anchored()) {
                    continue;
                }

                if (!enqueueConfirmedComponent(world, component.blocks())) {
                    // Retry discovery after the bounded queue has drained;
                    // never enqueue only part of a connected component.
                    enqueue(world, pos, false);
                }
                continue;
            }

            // Re-discover the remaining component immediately before each
            // conversion. Queue entries may wait many ticks, during which a
            // player can place a brace or otherwise change the structure.
            Component currentComponent = inspectComponent(world, pos);
            if (currentComponent == null || currentComponent.anchored()) {
                continue;
            }

            Box nearby = new Box(pos).expand(ACTIVE_ENTITY_RADIUS);
            int activeFallingBlocks = world.getEntitiesByClass(
                    FallingBlockEntity.class,
                    nearby,
                    entity -> true
            ).size();

            if (activeFallingBlocks >= MAX_ACTIVE_FALLING_BLOCKS_NEARBY) {
                enqueue(world, pos, true);
                continue;
            }

            // Recheck immediately before mutation in case another queued action
            // or world update changed this position after component discovery.
            state = world.getBlockState(pos);
            if (!isEligibleStructuralBlock(world, pos, state)) {
                continue;
            }

            FallingBlockEntity falling = FallingBlockEntity.spawnFromBlock(world, pos, state);
            Vec3d impulse = pending.impulses.remove(pos);
            if (impulse != null && impulse.lengthSquared() > 0.0) {
                falling.setVelocity(impulse);
            }
        }

        if (pending.positions.isEmpty()) {
            PENDING.remove(worldKey);
        }
    }

    /**
     * Convert a small subset of blocks selected for destruction into falling
     * debris before vanilla processes the affected-block list. This prevents
     * duplicate item drops: vanilla sees air at those positions and skips them.
     */
    public static void beforeExplosion(ServerWorld world, Explosion explosion) {
        if (!explosion.shouldDestroy()) return;
        Vec3d center = explosion.getPosition();
        double power = Math.min(6.0, Math.max(0.0, explosion.getPower()));
        if (power <= 0.0) return;

        int active = world.getEntitiesByClass(
                FallingBlockEntity.class,
                new Box(center.x, center.y, center.z, center.x, center.y, center.z).expand(16.0),
                entity -> true
        ).size();
        int converted = 0;
        int inspected = 0;
        for (BlockPos pos : explosion.getAffectedBlocks()) {
            if (++inspected > 96 || converted >= 10 || active + converted >= MAX_ACTIVE_FALLING_BLOCKS_NEARBY) break;
            if (inspected % 3 != 1 || !isChunkLoaded(world, pos)) continue;
            BlockState state = world.getBlockState(pos);
            if (!isEligibleStructuralBlock(world, pos, state)) continue;

            Vec3d impulse = explosionImpulse(center, pos, power);
            if (impulse.lengthSquared() <= 0.0001) continue;
            FallingBlockEntity debris = FallingBlockEntity.spawnFromBlock(world, pos, state);
            debris.setVelocity(impulse);
            converted++;
        }
    }

    /** Called on the server after vanilla has applied an explosion. */
    public static void onExplosion(ServerWorld world, Explosion explosion) {
        Vec3d center = explosion.getPosition();
        double power = Math.min(6.0, Math.max(0.0, explosion.getPower()));
        if (power <= 0.0) return;
        int inspected = 0;
        for (BlockPos affected : explosion.getAffectedBlocks()) {
            if (++inspected > 96) break;
            for (Direction direction : Direction.values()) {
                BlockPos candidate = affected.offset(direction);
                if (!isChunkLoaded(world, candidate)) continue;
                BlockState state = world.getBlockState(candidate);
                if (!isEligibleStructuralBlock(world, candidate, state)) continue;
                Vec3d impulse = explosionImpulse(center, candidate, power);
                if (impulse.lengthSquared() > 0.0001) enqueue(world, candidate, false, impulse);
            }
        }
        LeavesPhysicsManager.queueExplosionLeaves(world, explosion);
    }

    private static Vec3d explosionImpulse(Vec3d center, BlockPos pos, double power) {
        double dx = pos.getX() + 0.5 - center.x;
        double dy = pos.getY() + 0.5 - center.y;
        double dz = pos.getZ() + 0.5 - center.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double falloff = Math.max(0.0, 1.0 - distance / Math.max(1.0, power * 2.0));
        if (falloff <= 0.0) return Vec3d.ZERO;
        double length = Math.max(0.001, distance);
        double strength = Math.min(MAX_EXPLOSION_IMPULSE, 0.08 + power * 0.035) * falloff;
        // Apply the impulse radially away from the explosion center. The
        // vertical component must follow the block's relative height: adding
        // a constant upward lift made blocks below the blast rise as well.
        return new Vec3d(
                dx / length * strength,
                dy / length * strength,
                dz / length * strength
        );
    }

    private static Component inspectComponent(ServerWorld world, BlockPos start) {
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> members = new ArrayList<>();

        BlockPos immutableStart = start.toImmutable();
        frontier.add(immutableStart);
        visited.add(immutableStart);

        boolean anchored = false;

        while (!frontier.isEmpty()) {
            BlockPos current = frontier.removeFirst();
            if (!isChunkLoaded(world, current)) {
                return null;
            }
            BlockState currentState = world.getBlockState(current);

            if (!isEligibleStructuralBlock(world, current, currentState)) {
                return null;
            }

            members.add(current);
            if (members.size() > MAX_COMPONENT_BLOCKS) {
                return null;
            }

            for (Direction direction : Direction.values()) {
                BlockPos neighborPos = current.offset(direction);
                if (squaredDistance(start, neighborPos) > MAX_COMPONENT_RADIUS * MAX_COMPONENT_RADIUS) {
                    // A connected member beyond the scan radius makes this
                    // component ambiguous; do not collapse only its near part.
                    if (!isChunkLoaded(world, neighborPos)) {
                        return null;
                    }
                    BlockState outside = world.getBlockState(neighborPos);
                    if (isEligibleStructuralBlock(world, neighborPos, outside)) {
                        return null;
                    }
                    continue;
                }

                if (!isChunkLoaded(world, neighborPos)) {
                    return null;
                }
                BlockState neighborState = world.getBlockState(neighborPos);
                if (isEligibleStructuralBlock(world, neighborPos, neighborState)) {
                    if (visited.add(neighborPos.toImmutable())) {
                        frontier.addLast(neighborPos.toImmutable());
                    }
                    continue;
                }

                // Use Minecraft's side-support semantics instead of requiring
                // a full cube face. CENTER recognizes partial faces (for
                // example, many slab/stair support configurations) only when
                // both blocks provide support at the shared face's center.
                // This deliberately favors preserving a structure over a
                // speculative collapse from a tiny decorative contact.
                if (currentState.isSideSolid(world, current, direction, SideShapeType.CENTER)
                        && neighborState.isSideSolid(
                                world, neighborPos, direction.getOpposite(), SideShapeType.CENTER)) {
                    anchored = true;
                }
            }
        }

        return new Component(List.copyOf(members), anchored);
    }

    private static boolean isChunkLoaded(ServerWorld world, BlockPos pos) {
        return world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static boolean isEligibleStructuralBlock(
            ServerWorld world,
            BlockPos pos,
            BlockState state
    ) {
        return !state.isAir()
                && !state.hasBlockEntity()
                // Do not discard a fluid state (including waterlogged contents)
                // or turn an unbreakable block into a falling entity.
                && state.getFluidState().isEmpty()
                && state.getHardness(world, pos) >= 0.0F
                && state.isSolidBlock(world, pos)
                // Falling-block clusters are currently grid-connected rather
                // than shape-connected. Restrict moving members to full cubes
                // so slabs, stairs, fences, panes and walls cannot be joined
                // across empty space and then dropped as a false component.
                && state.isFullCube(world, pos);
    }

    private static long squaredDistance(BlockPos first, BlockPos second) {
        long dx = (long) first.getX() - second.getX();
        long dy = (long) first.getY() - second.getY();
        long dz = (long) first.getZ() - second.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    private record Component(List<BlockPos> blocks, boolean anchored) {
    }

    private static final class PendingChecks {
        private final ArrayDeque<BlockPos> positions = new ArrayDeque<>();
        private final Set<BlockPos> queued = new HashSet<>();
        private final Set<BlockPos> confirmedCollapse = new HashSet<>();
        private final Map<BlockPos, Vec3d> impulses = new HashMap<>();
    }
}

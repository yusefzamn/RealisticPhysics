package dev.realisticphysics;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;

/**
 * Converts only naturally detached, non-persistent leaves into a small,
 * bounded number of falling leaf blocks. Vanilla distance-to-log updates
 * remain authoritative; persistent leaves are never moved.
 */
public final class LeavesPhysicsManager {
    private static final int SCAN_RADIUS = 6;
    private static final int CHECKS_PER_TICK = 64;
    private static final int MAX_FALLING_LEAVES_PER_TICK = 2;
    private static final int MAX_LEAVES_PER_SCAN = 24;
    private static final int MAX_SCANS_PER_WORLD = 4;
    private static final int INITIAL_DELAY_TICKS = 10;

    private static final Map<RegistryKey<World>, ScanQueue> QUEUES = new HashMap<>();

    private LeavesPhysicsManager() {}

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerWorld serverWorld) queueScan(serverWorld, pos);
        });
        ServerTickEvents.END_WORLD_TICK.register(LeavesPhysicsManager::tick);
        ServerWorldEvents.UNLOAD.register((server, world) -> QUEUES.remove(world.getRegistryKey()));
        RealisticPhysics.LOGGER.info("Bounded detached-leaf physics initialized.");
    }

    public static void queueExplosionLeaves(ServerWorld world, Explosion explosion) {
        int added = 0;
        for (BlockPos pos : explosion.getAffectedBlocks()) {
            queueScan(world, pos);
            if (++added >= 16) break;
        }
    }

    private static void queueScan(ServerWorld world, BlockPos center) {
        ScanQueue queue = QUEUES.computeIfAbsent(world.getRegistryKey(), ignored -> new ScanQueue());
        BlockPos key = center.toImmutable();
        if (queue.centers.contains(key) || queue.tasks.size() >= MAX_SCANS_PER_WORLD) return;
        queue.centers.add(key);
        queue.tasks.addLast(new ScanTask(key));
    }

    private static void tick(ServerWorld world) {
        ScanQueue queue = QUEUES.get(world.getRegistryKey());
        if (queue == null) return;

        int checks = 0;
        int spawned = 0;
        while (checks < CHECKS_PER_TICK && spawned < MAX_FALLING_LEAVES_PER_TICK && !queue.tasks.isEmpty()) {
            ScanTask task = queue.tasks.peekFirst();
            if (task.delay > 0) {
                task.delay--;
                break;
            }
            if (task.cursor >= task.totalPositions() || task.spawned >= MAX_LEAVES_PER_SCAN) {
                queue.tasks.removeFirst();
                queue.centers.remove(task.center);
                continue;
            }

            BlockPos pos = task.positionAt(task.cursor++);
            checks++;
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) continue;

            BlockState state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof LeavesBlock)
                    || !state.contains(LeavesBlock.DISTANCE)
                    || !state.contains(LeavesBlock.PERSISTENT)
                    || state.get(LeavesBlock.PERSISTENT)
                    || state.get(LeavesBlock.DISTANCE) < 7) {
                continue;
            }

            FallingBlockEntity falling = FallingBlockEntity.spawnFromBlock(world, pos, state);
            falling.setVelocity(0.0, -0.04, 0.0);
            task.spawned++;
            spawned++;
        }

        if (queue.tasks.isEmpty()) QUEUES.remove(world.getRegistryKey());
    }

    private static final class ScanQueue {
        private final ArrayDeque<ScanTask> tasks = new ArrayDeque<>();
        private final Set<BlockPos> centers = new HashSet<>();
    }

    private static final class ScanTask {
        private final BlockPos center;
        private final int delay = INITIAL_DELAY_TICKS;
        private final int side = SCAN_RADIUS * 2 + 1;
        private final int total = side * side * side;
        private int cursor;
        private int spawned;

        private ScanTask(BlockPos center) { this.center = center; }
        private int totalPositions() { return total; }

        private BlockPos positionAt(int index) {
            int x = index % side - SCAN_RADIUS;
            int z = (index / side) % side - SCAN_RADIUS;
            int y = index / (side * side) - SCAN_RADIUS;
            return center.add(x, y, z);
        }
    }
}

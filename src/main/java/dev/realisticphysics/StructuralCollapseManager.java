package dev.realisticphysics;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * Conservative, server-authoritative support-loss handling.
 *
 * Only blocks explicitly added to the structural_blocks block tag are eligible.
 * A candidate is considered unsupported only when none of its six neighboring
 * blocks provides a full-square supporting face. Block entities and non-solid
 * blocks are never moved.
 */
public final class StructuralCollapseManager {
    public static final TagKey<Block> STRUCTURAL_BLOCKS = TagKey.of(
            RegistryKeys.BLOCK,
            Identifier.of(RealisticPhysics.MOD_ID, "structural_blocks")
    );

    private static final int MAX_PENDING_PER_WORLD = 64;
    private static final int MAX_CHECKS_PER_WORLD_TICK = 2;
    private static final int MAX_ACTIVE_FALLING_BLOCKS_NEARBY = 8;
    private static final double ACTIVE_ENTITY_RADIUS = 16.0;

    private static final Map<RegistryKey<World>, PendingChecks> PENDING = new HashMap<>();

    private StructuralCollapseManager() {
    }

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerWorld serverWorld) {
                enqueue(serverWorld, pos.up());
            }
        });

        ServerTickEvents.END_WORLD_TICK.register(StructuralCollapseManager::process);
        RealisticPhysics.LOGGER.info("Opt-in structural support checks initialized.");
    }

    private static void enqueue(ServerWorld world, BlockPos candidate) {
        PendingChecks pending = PENDING.computeIfAbsent(
                world.getRegistryKey(),
                ignored -> new PendingChecks()
        );

        BlockPos immutablePos = candidate.toImmutable();
        if (pending.positions.size() >= MAX_PENDING_PER_WORLD) {
            return;
        }

        if (pending.queued.add(immutablePos)) {
            pending.positions.addLast(immutablePos);
        }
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
            checks++;

            BlockState state = world.getBlockState(pos);
            if (state.isAir()
                    || !state.isIn(STRUCTURAL_BLOCKS)
                    || state.hasBlockEntity()
                    || !state.isSolidBlock(world, pos)) {
                continue;
            }

            if (hasFullSquareSupport(world, pos)) {
                continue;
            }

            Box nearby = new Box(pos).expand(ACTIVE_ENTITY_RADIUS);
            int activeFallingBlocks = world.getEntitiesByClass(
                    FallingBlockEntity.class,
                    nearby,
                    entity -> true
            ).size();

            if (activeFallingBlocks >= MAX_ACTIVE_FALLING_BLOCKS_NEARBY) {
                continue;
            }

            // Vanilla handles entity movement, synchronization, collision and landing.
            FallingBlockEntity.spawnFromBlock(world, pos, state);
        }

        if (pending.positions.isEmpty()) {
            PENDING.remove(worldKey);
        }
    }

    private static boolean hasFullSquareSupport(ServerWorld world, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = pos.offset(direction);
            BlockState neighborState = world.getBlockState(neighborPos);
            if (neighborState.isSideSolidFullSquare(
                    world,
                    neighborPos,
                    direction.getOpposite()
            )) {
                return true;
            }
        }
        return false;
    }

    private static final class PendingChecks {
        private final ArrayDeque<BlockPos> positions = new ArrayDeque<>();
        private final Set<BlockPos> queued = new HashSet<>();
    }
}

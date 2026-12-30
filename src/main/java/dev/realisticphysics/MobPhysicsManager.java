package dev.realisticphysics;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Adds a small momentum response when nearby non-player living entities land
 * after a hard fall. Vanilla keeps control of gravity, collision and fall damage.
 * The scan and state cache are strictly bounded for low-memory devices.
 */
public final class MobPhysicsManager {
    private static final long UPDATE_INTERVAL_TICKS = 2L;
    private static final double SEARCH_RADIUS = 14.0;
    private static final int MAX_MOBS_PER_UPDATE = 24;
    private static final int MAX_TRACKED_MOBS_PER_WORLD = 96;
    private static final double MIN_LANDING_SPEED = 0.58;
    private static final Map<RegistryKey<World>, Map<Integer, MotionState>> STATES = new HashMap<>();
    private static final Set<Integer> PROCESSED_IDS = new HashSet<>();

    private MobPhysicsManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(MobPhysicsManager::tick);
        ServerWorldEvents.UNLOAD.register((server, world) -> STATES.remove(world.getRegistryKey()));
        RealisticPhysics.LOGGER.info("Bounded mob landing-response physics initialized.");
    }

    private static void tick(ServerWorld world) {
        if (world.getTime() % UPDATE_INTERVAL_TICKS != 0L) {
            return;
        }

        RegistryKey<World> worldKey = world.getRegistryKey();
        Map<Integer, MotionState> states = STATES.computeIfAbsent(worldKey, ignored -> new HashMap<>());
        if (world.getPlayers().isEmpty()) {
            states.clear();
            return;
        }

        PROCESSED_IDS.clear();
        int processed = 0;
        for (PlayerEntity player : world.getPlayers()) {
            Box area = player.getBoundingBox().expand(SEARCH_RADIUS);
            for (LivingEntity mob : world.getEntitiesByClass(
                    LivingEntity.class,
                    area,
                    candidate -> candidate.isAlive() && !(candidate instanceof PlayerEntity)
            )) {
                if (!PROCESSED_IDS.add(mob.getId())) {
                    continue;
                }

                if (!states.containsKey(mob.getId()) && states.size() >= MAX_TRACKED_MOBS_PER_WORLD) {
                    continue;
                }
                MotionState state = states.computeIfAbsent(mob.getId(), ignored -> new MotionState());
                updateMob(mob, state, world.getTime());
                if (++processed >= MAX_MOBS_PER_UPDATE) {
                    break;
                }
            }
            if (processed >= MAX_MOBS_PER_UPDATE) {
                break;
            }
        }

        long staleBefore = world.getTime() - 100L;
        Iterator<Map.Entry<Integer, MotionState>> iterator = states.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue().lastSeenTick < staleBefore) {
                iterator.remove();
            }
        }
    }

    private static void updateMob(LivingEntity mob, MotionState state, long worldTime) {
        state.lastSeenTick = worldTime;
        Vec3d velocity = mob.getVelocity();

        if (!mob.isOnGround()) {
            state.wasAirborne = true;
            if (velocity.y < state.strongestDownwardVelocity) {
                state.strongestDownwardVelocity = velocity.y;
                state.horizontalVelocityX = velocity.x;
                state.horizontalVelocityZ = velocity.z;
            }
            return;
        }

        if (state.wasAirborne) {
            double impactSpeed = -state.strongestDownwardVelocity;
            if (impactSpeed >= MIN_LANDING_SPEED) {
                double horizontalSpeed = Math.sqrt(
                        state.horizontalVelocityX * state.horizontalVelocityX
                                + state.horizontalVelocityZ * state.horizontalVelocityZ
                );
                double slideImpulse = Math.min(0.11, (impactSpeed - MIN_LANDING_SPEED) * 0.10);
                double impulseX = 0.0;
                double impulseZ = 0.0;
                if (horizontalSpeed > 0.025) {
                    impulseX = state.horizontalVelocityX / horizontalSpeed * slideImpulse;
                    impulseZ = state.horizontalVelocityZ / horizontalSpeed * slideImpulse;
                }

                // A very small rebound makes hard landings visibly transfer
                // momentum without replacing vanilla fall damage or AI.
                double rebound = Math.min(0.045, (impactSpeed - MIN_LANDING_SPEED) * 0.022);
                mob.setVelocity(
                        velocity.x + impulseX,
                        Math.max(0.0, velocity.y) + rebound,
                        velocity.z + impulseZ
                );
            }
        }

        state.resetAirborne();
    }

    private static final class MotionState {
        private boolean wasAirborne;
        private double strongestDownwardVelocity;
        private double horizontalVelocityX;
        private double horizontalVelocityZ;
        private long lastSeenTick;

        private void resetAirborne() {
            wasAirborne = false;
            strongestDownwardVelocity = 0.0;
            horizontalVelocityX = 0.0;
            horizontalVelocityZ = 0.0;
        }
    }
}

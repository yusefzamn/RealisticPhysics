# RealisticPhysics

A performance-conscious Fabric mod for Minecraft Java Edition 1.21.1.

## Development status

The project is developed in staged milestones. The current development branch contains client-side block fragments, server-side structural support-loss handling, explosion debris, flowing-water responses for loose objects/boats/mobs, and bounded mob landing reactions. The new water and mob changes are build candidates only until CI and in-game tests complete. This is not a full fluid solver or a skeletal ragdoll system.

### Block-break fragment physics

- Creates up to eight independently moving, block-textured 3D cuboid fragments for block-break particle events received by the client world.
- Gives each fragment independent dimensions, initial velocity, and rotation around all three axes, with tick-delta interpolation for smoother rendering.
- Uses Minecraft's client particle collision and gravity path, with impact-speed-based bounded bounces.
- Adds damped wall and ceiling responses when particle movement is clipped by world collision.
- Emits a small block-textured dust puff at the contacted solid surface after a sufficiently strong wall, ceiling or floor impact. Impact dust shares the existing 24-particle-per-tick budget and never changes the contacted block.
- Couples horizontal movement to visible ground rolling and applies ground friction based on the slipperiness of the block directly beneath a grounded fragment.
- Applies angular damping so fragments settle instead of spinning forever.
- In water, fragments receive horizontal drag and a small buoyant lift. A vanilla splash is emitted only on first water entry.
- Replaces the vanilla high-count block-break debris burst with up to eight custom fragments and up to four block-textured dust particles per break, subject to per-tick caps.
- Caps custom fragments at 48 spawned per client tick and 96 active in the particle manager.

### Explosion fragments and falling debris

- The client creates up to 12 small 3D block-textured fragments per explosion, directed outward from the blast center and subject to the same per-tick fragment cap.
- The server can convert a small, bounded subset of eligible blocks affected by an explosion into vanilla falling-block entities and applies a distance-falloff impulse away from the blast.
- Explosion-leaf handling and the existing structural support-loss checks remain separate, bounded systems.
- Vanilla still owns entity collision, falling-block synchronization and explosion block destruction. Explosion fragments are visual-only; they do not damage entities or blocks.

### Structural support-loss system (experimental)

- After a successful server-side player block break, the mod checks all six adjacent positions and queues an eligible neighboring block only when the removed block and neighbor both report `SideShapeType.CENTER` support at their shared face.
- Eligible safe, breakable, non-fluid, non-block-entity solid full-cube blocks are discovered through a bounded six-direction connected-component scan.
- A component remains anchored if any member has a valid supporting contact with a non-eligible block.
- Components larger than 32 blocks, components extending beyond the six-block scan radius, and components containing unsafe or unloaded members are rejected rather than partially collapsed.
- Vanilla handles falling movement, collision, landing and client synchronization. Active falling-block entities and pending work are capped per world.

This is a conservative connected-component heuristic, not a structural-strength solver. It does not calculate load distribution, stress, beams or material strength. Partial blocks may act as anchors but are not converted as moving members. The player-break trigger does not cover every possible world edit.

### Water interaction (bounded, additive)

- Minecraft remains responsible for water propagation, source/flowing states, fluid ticks, collision and ordinary fluid drag/current.
- Every four world ticks, the server checks a 12-block area around each player for submerged item entities, falling-block debris, boats and non-player living entities.
- A small horizontal impulse is derived from the local water flow vector. The impulse is lower for mobs than for loose debris and boats, and is capped per entity/update.
- Falling-block debris receives a very small additional upward impulse while submerged.
- Block fragments receive per-tick horizontal drag and a limited buoyant lift while inside water.
- The scan is deduplicated and capped at 32 affected entities per world update. No extra fluid-simulation entities are created and water block states are not rewritten.

This is not a replacement water engine: it does not change water spreading, source formation, fluid levels, pressure, erosion or terrain. Players retain vanilla water behavior. The added forces are deliberately subtle and need in-game tuning.

### Mob impact physics (initial)

- Nearby non-player living entities are sampled every two world ticks in a 14-block area around players.
- When a mob lands after a sufficiently hard fall, a small portion of its horizontal momentum is retained as a short slide, with a very small rebound for visual weight.
- Vanilla gravity, AI, collision and fall damage remain authoritative. Players are not modified.
- The manager processes at most 24 mobs per update, tracks at most 96 mobs per world, removes stale state and clears it when a world unloads.

This is a lightweight landing-response system, not a full ragdoll: it does not simulate individual limbs, joints, body rotation or animated body parts.

## Performance principles

- No extra ticking entities are created for block-break or explosion visuals.
- Fragment count, dust count, explosion debris, water candidates and mob processing are bounded.
- Particle geometry uses a fixed-size vertex-position buffer per particle.
- Water and mob checks run near players only; no world-wide entity or block scans are performed.
- Falling blocks use Minecraft's existing entity movement and collision instead of a separate rigid-body engine.

## Target

Minecraft 1.21.1, Fabric Loader 0.16.5, Fabric API 0.102.1+1.21.1, Yarn 1.21.1+build.3, Java 21.

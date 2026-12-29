# RealisticPhysics

A performance-conscious Fabric mod for Minecraft Java Edition 1.21.1.

## Development status

The project is being developed in staged milestones. The block-break fragment milestone is implemented as an initial client-side effect; phase 2 is now adding conservative, opt-in server-side support-loss behavior.

### Block-break fragment milestone

- Creates up to eight independently moving, block-textured 3D cuboid fragments for block-break particle events received by the client world.
- Gives each fragment independent dimensions, initial velocity, and rotation around all three axes, with tick-delta interpolation for smoother rendering.
- Uses Minecraft's client particle collision and gravity path, with impact-speed-based bounded bounces.
- Adds damped wall rebounds and couples horizontal movement to visible ground rolling.
- Applies ground friction and angular damping so fragments settle instead of spinning forever.
- Replaces the vanilla high-count block-break debris burst with eight custom fragments and up to four block-textured dust particles per break, subject to per-tick caps.
- Keeps Minecraft's original block-break sound and does not add a second sound layer.
- Caps the effect at 48 fragments and 24 dust particles per client tick.
- Hooks Minecraft 1.21.1's `ClientWorld.addBlockBreakParticles` method and replaces its vanilla debris burst; no separate player-mining callback is registered.
- Renders the fragments in Minecraft's terrain particle batch; no server entities are spawned and block drops are unchanged.

### Known limitations

This is a visual fragment system with simplified collision, not a full rigid-body solver. Fragments do not exchange momentum with one another, fracture into secondary pieces, or simulate material strength. The cuboid collision bounds do not rotate with the visual geometry; wall rebounds and rolling are approximations layered over Minecraft's axis-aligned particle collision, not a rigid-body contact solver. The hook only covers block breaks that pass through Minecraft's client-world break-particle method; it is not a universal observer for every possible block-state change. General structural collapse, falling trees, and fluid simulation are separate later milestones.


### Opt-in support-loss falling blocks (phase 2 foundation)

- A successful server-side player block break queues the block directly above the removed block for a later support check. If an opted-in block falls, the block directly above it is checked next, allowing a vertical collapse chain.
- Checks run on the logical server at the end of the world tick; the server owns the block removal, falling entity, landing and client synchronization.
- Only blocks explicitly added to the `realisticphysics:structural_blocks` block tag are eligible. The bundled tag is intentionally empty, so existing builds and player structures are unaffected by default.
- Eligible blocks must be solid, must not contain a block entity, and must lack a full-square support face directly below. Horizontal and ceiling attachment are not modeled as structural braces; only deliberately tagged gravity-bearing blocks should be opted in.
- Uses vanilla `FallingBlockEntity.spawnFromBlock` for movement and landing rather than a custom client-side simulation.
- Work is bounded to 64 queued positions per world, two checks per world tick, eight nearby active falling-block entities, and a maximum vertical chain depth of 16 blocks per initial break. Pending checks are cleared when a world unloads.
- To opt a block in, a datapack can add its block ID to `data/realisticphysics/tags/block/structural_blocks.json` with `replace: false`.

This is deliberately a conservative vertical support-loss feature, not a general building-strength or load-bearing solver. It propagates only upward through a vertical column of explicitly tagged blocks; it does not scan whole structures, calculate beams or load distribution, or move blocks with block entities. Since horizontal braces are not simulated, do not add ordinary building blocks to the tag unless their intended behavior is gravity-driven. Vanilla support-sensitive blocks (such as torches and rails) continue to use their own normal neighbor-update behavior. The trigger is currently limited to successful player block breaks; explosions, pistons, world edits and other block changes are not hooked yet.

## Performance principles

- No additional ticking entities are created for block-break visuals.
- Particle count and lifetime are bounded.
- Simulation uses Minecraft's client particle tick and collision path.
- Fragment geometry uses fixed-size per-particle buffers rather than allocating vertex arrays every frame.

## Target

Minecraft 1.21.1, Fabric Loader 0.16.5, Fabric API 0.102.1+1.21.1, Yarn 1.21.1+build.3, Java 21.

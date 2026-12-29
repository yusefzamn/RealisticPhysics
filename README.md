# RealisticPhysics

A performance-conscious Fabric mod for Minecraft Java Edition 1.21.1.

## Development status

The project is being developed in staged milestones. The block-break fragment milestone is implemented as an initial client-side effect. Phase 2 is an experimental, conservative, opt-in structural support-loss system; it is not a general-purpose building physics solver. Phase 3 contains an initial bounded interaction between flowing water and loose debris. Phase 4 adds bounded fragment contact response, surface-dependent sliding, one-shot water-entry feedback and capped surface-impact dust. Phase 5 reduces render-buffer allocations, reuses water-update tracking storage and imposes a hard active-fragment cap. All changes remain unbuilt and untested in-game.

### Block-break fragment milestone

- Creates up to eight independently moving, block-textured 3D cuboid fragments for block-break particle events received by the client world.
- Gives each fragment independent dimensions, initial velocity, and rotation around all three axes, with tick-delta interpolation for smoother rendering.
- Uses Minecraft's client particle collision and gravity path, with impact-speed-based bounded bounces.
- Adds damped wall and ceiling responses when particle movement is clipped by world collision.
- Emits a small block-textured dust puff at the contacted solid surface after a sufficiently strong wall, ceiling or floor impact. Impact dust shares the existing 24-particle-per-tick budget and never changes the contacted block.
- Couples horizontal movement to visible ground rolling and applies ground friction based on the slipperiness of the block directly beneath a grounded fragment. This lookup happens only while grounded and does not scan an area.
- Applies angular damping so fragments settle instead of spinning forever.
- On first contact with water, damps the fragment's velocity and emits one vanilla splash particle. Each fragment can trigger this at most once, so it does not create a continuous particle stream.
- Replaces the vanilla high-count block-break debris burst with eight custom fragments and up to four block-textured dust particles per break, subject to per-tick caps.
- Keeps Minecraft's original block-break sound and does not add a second sound layer.
- Caps the effect at 48 fragments and 24 dust particles per client tick, and uses Minecraft's particle-group limit to keep at most 96 custom fragments active in a client particle manager.
- Hooks Minecraft 1.21.1's `ClientWorld.addBlockBreakParticles` method and replaces its vanilla debris burst; no separate player-mining callback is registered.
- Renders the fragments in Minecraft's terrain particle batch; no server entities are spawned and block drops are unchanged.

### Known fragment limitations

This is a visual fragment system with simplified collision, not a full rigid-body solver. Fragments do not exchange momentum with one another, fracture into secondary pieces, or simulate material strength. The cuboid collision bounds do not rotate with the visual geometry; wall and ceiling responses are approximations layered over Minecraft's axis-aligned particle collision, not a rigid-body contact solver. Surface slipperiness is used as a simple sliding-friction approximation. Water contact is detected at the fragment's current block position, so very brief or partial fluid intersections may not trigger the splash; the effect is visual and does not simulate buoyancy or fluid forces. Surface-impact dust is also visual only: fragments do not damage, mine, or change blocks they hit. The hook only covers block breaks that pass through Minecraft's client-world break-particle method; it is not a universal observer for every possible block-state change.

### Automatic structural support-loss system (phase 2, experimental)

- After a successful server-side player block break, the mod checks all six adjacent positions and queues an eligible neighboring block only when the removed block and neighbor both report `SideShapeType.CENTER` support at their shared face.
- Eligibility is automatic: safe, breakable, non-fluid, non-block-entity, solid full-cube blocks participate. The bundled structural tag is no longer required; this fixes the previous configuration where the empty tag prevented ordinary blocks from ever being considered.
- For each eligible seed, the server performs a bounded six-direction search through its connected component of eligible full cubes.
- If any member touches a non-eligible block and both facing sides satisfy Minecraft's `SideShapeType.CENTER` support test, the component is treated as anchored and remains in place.
- If the component has no such anchor, discovered members are queued for individual vanilla falling-block conversion. The blocks are not combined into one rigid cluster.
- Components larger than 32 blocks, components extending beyond the six-block scan radius, and components containing unsafe or unloaded members are rejected conservatively; the mod does not partially collapse an ambiguous component.
- Before each individual block is converted, the remaining connected component is scanned again. If a brace is placed or the component becomes ambiguous/anchored while waiting in the queue, that block is not moved.
- Positions in unloaded chunks are skipped, and a component scan aborts if any inspected neighbor lies in an unloaded chunk; this avoids treating unknown terrain as empty support or forcing chunk reads.
- Vanilla handles falling movement, collision, landing and client synchronization. A maximum of eight nearby active falling-block entities is allowed; additional confirmed blocks wait in the bounded queue.
- A component is admitted to the queue atomically; if there is not enough room, its seed is retried after the queue drains rather than scheduling only part of the component.
- Work is bounded to 64 queued positions per world and two queue checks per world tick. Pending checks are cleared when a world unloads.

#### Structural-system limitations and safety notes

This is a bounded connected-component/anchor heuristic, not a structural-strength simulation. It does not calculate load distribution, beams, stress, or material strength. A contact with any non-eligible block counts as an anchor only when both opposing sides satisfy Minecraft's `CENTER` side-support test. Structural members must currently be full cubes; partial blocks are treated only as possible anchors, not as moving members. Components over 32 blocks or extending beyond the scan radius are deliberately preserved to avoid unsafe partial collapses. The falling blocks are spawned individually, so they do not preserve rigid connections while falling. The trigger currently covers successful player block breaks only; explosions, pistons, commands and other world edits are not hooked.

### Water and loose-debris interaction (phase 3, initial)

- Minecraft continues to own water propagation, source/flowing states, scheduled fluid ticks, collision and the standard fluid-current response. The mod does not run a second fluid-spread simulation or rewrite water block states.
- Every four world ticks, the server checks only a 12-block area around each player for item entities and falling-block debris that are currently submerged in water.
- A very small extra horizontal impulse is derived from the local `FluidState.getVelocity` vector and applied to those loose objects. The effect samples the entity's body block and, if needed, its feet block so partially submerged objects are less likely to miss the water-current sample.
- The extra impulse is capped at 0.004 per update and is applied only once every four world ticks. The pass is capped at 24 candidate entities per world update, deduplicates entities seen by multiple players, and creates no new entities or persistent per-entity state.
- Still water produces no additional impulse when its flow vector is effectively zero. Vanilla current and drag remain active, so this is only a subtle extra response rather than a replacement for Minecraft's fluid physics.

#### Water-system limitations

This is an additional debris-current effect, not a new fluid solver. It does not make water spread faster, change fluid levels, push players or mobs beyond vanilla behavior, simulate pressure, buoyancy forces, erosion, or water damage to blocks. The current pass only affects item entities and falling-block debris near players. Further work is needed for broader debris/environment interaction and visual feedback.

### Later milestones

Actual block damage or block-state changes caused by debris, richer structural behavior, broader fluid interaction and configurable performance controls remain future work.

## Performance principles

- No additional ticking entities are created for block-break visuals or water-current effects.
- Particle count and lifetime are bounded, including a hard 96-fragment active cap enforced by Minecraft's particle manager.
- Fragment simulation uses Minecraft's client particle tick and collision path.
- Surface-friction lookup occurs only for grounded fragments, with no neighborhood scan.
- Each fragment can emit at most one water-entry splash; no repeated splash particles are spawned while submerged.
- Structural discovery is bounded by component size, scan radius, queue size and per-tick work.
- Water-current checks run once every four world ticks, only around players, and are capped at 24 candidate entities per world update.
- Falling-block entities use vanilla movement and collision rather than a custom server-side rigid-body engine.
- Fragment geometry uses one flat, fixed-size vertex-position buffer per particle; it does not allocate vertex arrays during rendering.
- The water-current pass reuses a small entity-ID set on the server thread instead of allocating a new set on every update interval.

## Target

Minecraft 1.21.1, Fabric Loader 0.16.5, Fabric API 0.102.1+1.21.1, Yarn 1.21.1+build.3, Java 21.

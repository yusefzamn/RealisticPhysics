# RealisticPhysics

A performance-conscious Fabric mod for Minecraft Java Edition 1.21.1.

## Current implementation

- Block-break particles using the original block state.
- Bounded, block-shaped falling debris with vanilla gravity and collision.
- Physical debris is disabled for blocks with block entities and blocks without a collision shape.
- Debris disappears on landing and does not place a replacement block or drop an item.
- A hard local cap of four active debris entities within a 12-block radius prevents mining large areas from creating unbounded entity counts.

## Performance principles

- All world changes and debris spawning run on the logical server.
- Simulation is delegated to Minecraft's existing FallingBlockEntity implementation rather than a custom per-frame physics loop.
- Particle and entity counts are bounded.
- Inventory-bearing blocks are excluded to avoid losing block-entity data.

## Known limitations

This milestone is block-break debris, not complete rigid-body simulation. It does not yet implement structural collapse, falling trees, item rigid-body physics, fluid simulation, or multi-block destruction. The current debris is a short-lived visual/physical effect and is not a persistent dropped block.

## Build

The project targets Minecraft 1.21.1, Fabric Loader 0.16.5, Fabric API 0.102.1+1.21.1, Yarn 1.21.1+build.3, and Java 21. Run:

```sh
gradle build --no-daemon
```

# RealisticPhysics

A performance-conscious Fabric mod for Minecraft Java Edition 1.21.1.

## Current implementation

- Breaking a block emits 16 small block-textured fragments using the original block state.
- Fragments use Minecraft's native client particle simulation rather than spawning a full-size falling-block entity.
- The particle count and spread are deliberately bounded per block break for low-memory devices.
- The previous full-block falling debris prototype has been removed because it looked unnatural and created unnecessary entities.

## Performance principles

- Block-break events are handled on the logical server and sent through Minecraft's particle system.
- No custom per-particle tick loop or additional physics entities are created.
- Fragment appearance uses the broken block's own texture.

## Known limitations

This is a lightweight visual-fragment improvement, not yet a rigid-body debris system. Vanilla particles provide their built-in movement and collision behavior, but this version does not implement controllable fragment rotation, convincing rigid-body bouncing/rolling, structural collapse, falling trees, item physics, or fluid simulation. Those require a dedicated client-side particle/entity renderer and further performance testing.

## Build

The project targets Minecraft 1.21.1, Fabric Loader 0.16.5, Fabric API 0.102.1+1.21.1, Yarn 1.21.1+build.3, and Java 21. Run:

```sh
gradle build --no-daemon
```

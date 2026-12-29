# RealisticPhysics

A performance-conscious Fabric mod for Minecraft Java Edition 1.21.1.

## Development status

The project is being developed in staged milestones. The current work targets the first milestone: visible block-break fragments.

### Block-break fragment milestone

- Uses the original block state's texture through Minecraft's block-dust particle implementation.
- Spawns eight independently sized fragments per locally broken solid block.
- Gives each fragment its own initial velocity and spin.
- Adds up to two small ground bounces, horizontal damping, and a short fade-out.
- Keeps fragments client-side; it does not create server entities or alter block drops.
- Skips air blocks and blocks with empty collision shapes.

### Known limitations

These fragments are still camera-facing particle quads, not fully 3D rigid-body voxel chunks. Their rotation is a visual spin around the camera-facing axis. Full 3D fragment geometry, multi-axis rotation, and more complete contact response remain future work. This milestone does not implement unsupported-block collapse, falling trees, or fluid simulation.

## Performance principles

- No additional ticking entities are created for block-break visuals.
- Fragment count and lifetime are bounded.
- Simulation uses Minecraft's client particle tick and collision path.

## Target

Minecraft 1.21.1, Fabric Loader 0.16.5, Fabric API 0.102.1+1.21.1, Yarn 1.21.1+build.3, Java 21.

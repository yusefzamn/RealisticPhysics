# RealisticPhysics

A performance-conscious Fabric mod for Minecraft Java Edition 1.21.1.

## Development status

The project is being developed in staged milestones. The current work targets the first milestone: visible block-break fragments.

### Block-break fragment milestone

- Creates eight independently moving, block-textured 3D cuboid fragments for a locally broken solid block.
- Uses the original block's particle texture from Minecraft's baked block model.
- Gives each fragment independent dimensions, initial velocity, and rotation around all three axes.
- Uses client-side gravity and block collision, with up to two bounded ground bounces, horizontal damping, and fade-out.
- Renders the fragments in Minecraft's terrain particle batch; no server entities are spawned and block drops are unchanged.
- Reuses per-fragment geometry buffers to avoid allocating vertex arrays every render frame.

### Known limitations

This is the first visual-fragment milestone, not a complete rigid-body solver. Fragments are small cuboids with simplified collision response; they do not yet exchange momentum with one another, fracture into secondary pieces, or reproduce material-specific strength. Structural collapse, falling trees, and fluid simulation are separate later milestones.

## Performance principles

- No additional ticking entities are created for block-break visuals.
- Fragment count and lifetime are bounded.
- Simulation uses Minecraft's client particle tick and collision path.
- Fragment geometry is generated with fixed-size per-particle buffers.

## Target

Minecraft 1.21.1, Fabric Loader 0.16.5, Fabric API 0.102.1+1.21.1, Yarn 1.21.1+build.3, Java 21.

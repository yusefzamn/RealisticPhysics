# RealisticPhysics

A performance-conscious Fabric mod for Minecraft Java Edition 1.21.1.

## Development status

The project is being developed in staged milestones. The current work targets the first milestone: visible block-break fragments.

### Block-break fragment milestone

- Creates up to eight independently moving, block-textured 3D cuboid fragments for block-break particle events received by the client world.
- Gives each fragment independent dimensions, initial velocity, and rotation around all three axes.
- Uses Minecraft's client particle collision and gravity path, with impact-speed-based bounded bounces.
- Adds damped wall rebounds and couples horizontal movement to visible ground rolling.
- Applies ground friction and angular damping so fragments settle instead of spinning forever.
- Adds a small block-textured dust burst while relying on Minecraft's original break sound to avoid audio duplication.
- Caps the effect at 48 fragments and 24 dust particles per client tick.
- Hooks Minecraft's client-world block-break particle method so locally and remotely received break effects use the same path; no separate player-mining callback is registered.
- Renders the fragments in Minecraft's terrain particle batch; no server entities are spawned and block drops are unchanged.

### Known limitations

This is a visual fragment system with simplified collision, not a full rigid-body solver. Fragments do not exchange momentum with one another, fracture into secondary pieces, or simulate material strength. The cuboid collision bounds do not rotate with the visual geometry; wall rebounds and rolling are approximations layered over Minecraft's axis-aligned particle collision, not a rigid-body contact solver. The hook only covers block breaks that pass through Minecraft's client-world break-particle method; it is not a universal observer for every possible block-state change. Structural collapse, falling trees, and fluid simulation are separate later milestones.

## Performance principles

- No additional ticking entities are created for block-break visuals.
- Particle count and lifetime are bounded.
- Simulation uses Minecraft's client particle tick and collision path.
- Fragment geometry uses fixed-size per-particle buffers rather than allocating vertex arrays every frame.

## Target

Minecraft 1.21.1, Fabric Loader 0.16.5, Fabric API 0.102.1+1.21.1, Yarn 1.21.1+build.3, Java 21.

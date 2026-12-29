# RealisticPhysics

A performance-conscious Fabric mod for Minecraft Java Edition 1.21.1, designed with low-memory Android ARM64 Java runtimes in mind.

## Current implementation

- Fabric mod bootstrap targeting Minecraft 1.21.1 and Java 21.
- Lightweight block-break debris particles using the broken block's state.
- Bounded particle count to keep the initial effect modest on low-memory devices.
- GitHub Actions build workflow.

## Planned physics systems

The project is being developed in stages. Planned systems include item motion, block debris and rigid-body behavior, falling trees, fluid effects, entity interactions, and configurable visual effects. These systems are not implemented yet.

## Build

Use Java 21 and Gradle 8.11:

```sh
gradle build
```

The mod JAR is produced in `build/libs/`.

## Compatibility

Target: Minecraft Java 1.21.1 with Fabric Loader and Fabric API. Android ARM64 compatibility must be verified in the target launcher; the initial stage does not bundle native physics libraries.

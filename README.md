# RealisticPhysics

A Fabric mod workspace for Minecraft Java Edition 1.21.1.

## Included source: Lite Waves 3.5.1

This repository includes the supplied client-side **Lite Waves** Fabric mod source
(versions 3.0 through 3.5.1). It adds animated water surface waves, boat/rider
bobbing and tilt, and Arabic in-game controls.

What changed in 3.5.1:

- Explosions splash and send a shockwave ring in any water, lakes and rivers included, and fade faster.
- Wave steepness flattens automatically at high wave height, so crests no longer fold over at the maximum height setting.
- Lakes and rivers keep the vanilla water texture (with shore foam) instead of a flat glassy look.

What changed in 3.5:

- Waves only in ocean biomes; lakes, rivers and small inland water stay flat.
- Explosions send a fading shockwave ring across the ocean surface.
- Breaking a block throws physical debris (chips with gravity and a dust puff); mining sheds small chips.
- Mobs and other living entities floating on the water surface now bob and tilt with the waves.

What changed in 3.4.1:

- Softer, finer surface ripples so the water no longer looks blotchy.
- The camera now stays above the waves in a boat and when swimming at the surface.

What changed in 3.4:

- Gerstner wave model with six components, deep-water dispersion (long waves travel faster)
  and a wind direction control.
- Shore shoaling: waves flatten at the coastline, with foam along the shore.
- Foam on steep wave crests, subsurface glow on crests, sky reflection with Fresnel,
  sharper sun glint, and small surface ripples.
- Boat inertia: bobbing and tilt are smoothed and the bow lifts with boat speed.

## Build

The GitHub Actions workflow extracts `source/litewaves-3.5.1-source.tar.gz`, builds it with Java 21 and Gradle 8.10, then publishes the mod JAR as a downloadable workflow artifact named `LiteWaves-3.5.1`.

The built JAR is compatible with Minecraft 1.21.1 and Fabric Loader 0.16.5 or newer.

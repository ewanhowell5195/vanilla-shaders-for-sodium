<p align="center"><img src="logo.png" width="600" alt="Vanilla Shaders for Sodium"></p>

This mod makes resource packs with vanilla core shaders work with Sodium!

Sodium normally ignores packs that replace the terrain shaders (`terrain.vsh`, `terrain.fsh`, or the `light.glsl` and `fog.glsl` includes). With this mod they work without any changes to the pack, and Sodium no longer warns about them.

## Requirements

| Minecraft | Loaders | Java | Sodium |
|---|---|---|---|
| 26.4 | Fabric, NeoForge | 25 | 0.9.4 or newer |

Put the jar for your loader in your `mods` folder, along with Sodium.

## Terrain modes

The mode is in Sodium's video settings, on the Terrain page under Vanilla Shaders for Sodium.

| Mode | |
|---|---|
| Fast (default) | Runs the pack's shaders on Sodium's terrain. This is a lot faster, but some packs might look slightly different to vanilla. |
| Exact | Builds terrain the same way vanilla does, so packs look exactly as they should. This is slower and uses more memory. |

If a pack looks wrong in Fast, switch to Exact.

Without a pack that replaces the terrain shaders, neither mode does anything and Sodium renders as normal.

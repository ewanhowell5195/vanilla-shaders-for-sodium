<p align="center"><img src="logo.png" width="600" alt="Vanilla Shaders for Sodium"></p>

<p align="center">
  <a href="https://modrinth.com/mod/vanilla-shaders-for-sodium"><img src="https://img.shields.io/modrinth/dt/vanilla-shaders-for-sodium?logo=modrinth&label=Modrinth&color=00AF5C" alt="Modrinth"></a>
  <a href="https://www.curseforge.com/minecraft/mc-mods/vanilla-shaders-for-sodium"><img src="https://img.shields.io/curseforge/dt/1872534?logo=curseforge&label=CurseForge&color=F16436" alt="CurseForge"></a>
</p>

# Vanilla Shaders for Sodium

This mod makes resource packs with vanilla core shaders work with Sodium, unmodified!

Sodium normally ignores packs that replace the terrain shaders (`terrain.vsh`, `terrain.fsh`, or the `light.glsl` and `fog.glsl` includes). This mod makes Sodium use the pack's vanilla shaders instead, so the pack works without any changes, and Sodium no longer warns about it.

This is not a way to edit Sodium's own shaders. Packs made for vanilla work as they are, with no Sodium specific files needed.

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

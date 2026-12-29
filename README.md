# WaterErosionTFC
Unofficial 1.12.2 remake of [Water Erosion](https://www.curseforge.com/minecraft/mc-mods/water-erosion) (v1.1.1-beta1) by 13rac1, rewritten on MixinBooter for TerraFirmaCraft (TFC) and modded 1.12.2 packs.

## Changes from 1.1.1-beta1
- Stationary water sources (`level 0`) no longer breach shorelines by default (toggleable via `allowStandingWaterBreak`).
- Supports Forge `BlockFluidBase` water fluids (`tfc:fluid/fresh_water`, `salt_water`, `hot_water`) alongside vanilla `BlockLiquid`, preserving the original fluid type when eroding riverbeds.
- Supports TFC rock-variant soil chains (`grass`, `dry_grass`, `clay_grass`, `dirt`, `gravel`, `sand`, `cobble`, `mossy_cobble`) and GregTech mossy cobble (`gregtech:stone_cobble` -> `stone_cobble_mossy`).
- Protects blocks supporting tree trunks (`isWood`) and Dynamic Trees roots/branches (`BlockRooty`, `BlockSurfaceRoot`, `BlockBranch`).
- Uses MixinBooter without shaded Mixin classes and avoids `BlockFluidClassic` ASM hooks to stay compatible with `Fluidlogged API` and `Tinkers' Construct`.
- Samples water blocks around players with a per-tick block update budget (`maxChangesPerTick`), configurable max riverbed depth, slow-edge sedimentation/clay formation, and toggleable dust particles/sounds.

## Building
1. Place the `MixinBooter` jar into `libs/`.
2. Run `gradlew build` (or `./gradlew build` on Linux/macOS).
3. The compiled jar will be in `build/libs/`.

## License
GNU General Public License v3.0 (GPLv3), same as the original mod by 13rac1.

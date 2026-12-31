# What's different on 1.12.2

Mo' Bends is documented on `main`, for every version: [how it works](https://github.com/mobends/MoBends/tree/main/docs) and
[the asset formats and the settings](https://github.com/mobends/MoBends/tree/main/docs/guide). This page only has what's
different on this branch and isn't said there. Don't copy pages here: a copy goes stale.

`main` can be ahead of this branch. What it describes that isn't here yet is in
[TODO.md](../TODO.md), *Keeping up with `main`*.

## Where `main` describes this branch

| Doc | From |
|-----|------|
| [rendering.md](https://github.com/mobends/MoBends/blob/main/docs/rendering.md#how-it-hooks-into-minecraft-1122) | *How It Hooks Into Minecraft (1.12.2)* on |
| [configuration.md](https://github.com/mobends/MoBends/blob/main/docs/configuration.md#files) | *Files* on |
| [server-networking.md](https://github.com/mobends/MoBends/blob/main/docs/server-networking.md#purpose) | *Purpose* on |
| [api-communication.md](https://github.com/mobends/MoBends/blob/main/docs/api-communication.md#endpoints) | *Endpoints* on |
| [overview.md](https://github.com/mobends/MoBends/blob/main/docs/overview.md) | The whole page, but `core/` is a dependency here |

## Vanilla field names in production

Model definitions and animators name vanilla fields by their development (MCP) names, which a
production (SRG) runtime doesn't have. `./gradlew generateVanillaFields`
([GenVanillaFields](../src/tools/java/goblinbob/mobends/tools/GenVanillaFields.java)) generates
`core/vanilla/VanillaModelParts` and `core/vanilla/VanillaEntityFields`, which read each field
directly, so reobfuscation renames them. It also writes the generated section of
`META-INF/accesstransformer.cfg`, below a marker line. `DefinedFields` looks a field up there first,
then by reflection, which is how modded entities' and models' fields are found.

Only an entity's own numbers have accessors. The other fields a `field` path can reach (booleans, the
objects it goes through and what those hold) are read by reflection under their SRG names, which the same
task writes to the resource `core/vanilla/vanilla_fields.txt` (`VanillaFieldNames`).

Run it again after changing the Minecraft, Forge or mappings version: the build fails until you do
(`checkVanillaFields`). It reads the jar and the mappings ForgeGradle leaves in `build/fg_cache`.

## Rendering

- `core:vanilla_pose` reads vanilla's own parts, which the mutation took out of the model
  (`VanillaPoseReader`). The first bone read puts them back for one `setLivingAnimations` and
  `setRotationAngles`, before vanilla poses the model itself (twice), so a hook another mod has there runs
  once more. A part's scale is always 1.
- A boat's oars are drawn where the rower's hands hold them by `ModelRowedBoat`, which replaces the model
  of vanilla's `RenderBoat` in `postInit` (`main` has mixins for it). A renderer or model another mod put
  there is left alone.
- The `mobends:stray_clothing` layer (`AnimatedCopyLayer`) bends the stray's clothes. Only this branch
  registers it.

## Operations that never hold

Animators are shared with later versions, so what they name for things 1.12.2 doesn't have is known here
too, and never holds:

- `mobends:use_action`'s `trident`, `spyglass`, `horn`, `brush`, `crossbow` and `spear`, and
  `mobends:attack_action`'s `stab`, unless the config classifies an item so.
- `core:charged_crossbow_side`. `core:crossbow_charge_time` is always 25, a crossbow's usual time.
- `entityIsCrawling`.
- `mobends:compat_pal_animation_playing` and `mobends:compat_pal_bone_active`: there's no Player Animation
  Library for this version.
- `{"mobends:rowing": ["raft"]}`: every boat here is a boat.

## The animation lab

[Running it and adding scenarios](https://github.com/mobends/MoBends/blob/main/animation-lab/README.md) and
[what the goldens mean](https://github.com/mobends/MoBends/blob/main/docs/testing.md) are on `main`. Here:

- It compiles the mod's animation code with `--release 8`, against the released engine
  (`core_version` in `gradle.properties`) and stubs of 1.12.2's classes (`src/mcstub`).
- The goldens are this branch's own. `main` has re-recorded some for how later versions behave, so
  don't copy its goldens.

## Packs in `misc/`

What each one is for is in its README on `main`: [examples](https://github.com/mobends/MoBends/tree/main/misc/examples),
[dev-pack](https://github.com/mobends/MoBends/tree/main/misc/dev-pack), [legacy-pack](https://github.com/mobends/MoBends/tree/main/misc/legacy-pack). The examples and the Legacy pack
are here for the lab's tests. The Legacy pack players download is built and signed on `main`.

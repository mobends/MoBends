# What's different on 1.8.9

Mo' Bends is documented on `main`, for every version: [how it works](https://github.com/mobends/MoBends/tree/main/docs) and
[the asset formats and the settings](https://github.com/mobends/MoBends/tree/main/docs/guide). This page only has what's
different on this branch and isn't said there. Don't copy pages here: a copy goes stale.

`main` can be ahead of this branch. What it describes that isn't here yet is in
[TODO.md](../TODO.md), *Keeping up with `main`*.

1.8.9's mod is a port of 1.12.2's, so what `main` says of 1.12.2 holds here too, but for what
[1.8.9 lacks](../CONTRIBUTING.md#what-189-lacks).

## Where `main` describes the 1.12.2 mod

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

Run it again after changing the Minecraft, Forge or mappings version: the build fails until you do
(`checkVanillaFields`). Run `./gradlew compileJava` once before it, so Loom prepares the jar it reads.

## Rendering

- The first-person hand is never bent: `RenderingEventHandler` puts the vanilla model back
  before it's drawn. (`main`'s rendering.md still says it is.)

## The animation lab

[Running it and adding scenarios](https://github.com/mobends/MoBends/blob/main/animation-lab/README.md) and
[what the goldens mean](https://github.com/mobends/MoBends/blob/main/docs/testing.md) are on `main`. Here:

- It compiles the mod's animation code with `--release 8`, against the released engine
  (`core_version` in `gradle.properties`) and stubs of 1.8.9's classes (`src/mcstub`).
- The goldens are this branch's own. `main` has re-recorded some for how later versions behave, so
  don't copy its goldens.
- `LaterVersionsOnlyTest` names the scenarios 1.8.9 can't play.

## Packs in `misc/`

What each one is for is in its README on `main`: [examples](https://github.com/mobends/MoBends/tree/main/misc/examples),
[dev-pack](https://github.com/mobends/MoBends/tree/main/misc/dev-pack), [legacy-pack](https://github.com/mobends/MoBends/tree/main/misc/legacy-pack). The examples and the Legacy pack
are here for the lab's tests. The Legacy pack players download is built and signed on `main`.

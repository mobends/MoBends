# Contributing to Mo' Bends for 1.8.9

[`main`'s CONTRIBUTING.md](https://github.com/mobends/MoBends/blob/main/CONTRIBUTING.md) has
what goes for every version: how pull requests are titled and described, and when they need a
changelog entry. This one has what's different on `forge-1.8.9`, a port of the 1.12.2 mod on `forge-1.12`.

## Project layout

| Part | What it contains | Depends on Minecraft? |
|---|---|---|
| `mobends-core` (a dependency) | The animation engine: Kumo, math, the animator format. Plain Java 8. Developed in `core/` on `main`, and used here as a pinned release (`core_version` in `gradle.properties`). | **No** |
| root (`src/`) | The Forge 1.8.9 mod: connects the core to the vanilla models, entity state and rendering; the entities, menus, networking and config. Bundles `mobends-core` into its jar. | Yes |
| `animation-lab/` | A standalone test harness (JDK 21, no Forge) that runs the animators through scripted scenarios and checks them against recorded traces. | No (it stubs the few Minecraft classes it needs) |

Rules of thumb:

- If code doesn't need Minecraft, it belongs in the core. Change it in `core/` on `main`, release it,
  and bump `core_version` here (see *Using a new `core`* below). Never copy engine code into this branch.
- Code the lab compiles (see `modIncludes` in `animation-lab/build.gradle.kts`) must not use newer
  Java than 8; the lab compiles it with `--release 8` to catch that.

## What 1.8.9 lacks

The mod and its animators were written for 1.12.2. What 1.8.9 doesn't have is backported in
`core/compat`, under the names the code and the animators use, so the assets are the same on every
branch (see *Shared assets* below):

- **Hands and equipment.** `EnumHand`, `EnumHandSide`, `EntityEquipmentSlot` and `ArmPose` are the later
  versions' enums; `Living` answers what 1.12.2 asks of any living entity. The off hand is always empty,
  every entity is right-handed, only players use items (so a skeleton never draws its bow, as in vanilla
  1.8.9), a sword blocks as a shield does, and nothing flies with an elytra.
- **Entity ids.** Type files and settings name entities as later versions do (`minecraft:zombie_villager`).
  `EntityIds` maps 1.8.9's names to them, and its variants too: a zombie villager is a zombie that is a
  villager, a wither skeleton a skeleton of type 1, and the horses are told apart by type.
- **Events and render state.** 1.8.9 posts ticks, input and config changes on FML's bus (`Events`
  registers a handler on both), and its render events don't carry partial ticks (`RenderPartialTicks`).
- **Model definitions.** `SharedAssets` reads what the shared model definitions name as 1.8.9 has it: the
  `mobends:elytra` layer is left out.
- **Gone.** The polar bear, the elytra, the tipped and spectral arrows, and GeckoLib (no 1.8.9 release).
  The polar bear's model ships as `main` has it, but no type file of the mod's names it.

The animation lab plays the scenarios 1.8.9 can; `LaterVersionsOnlyTest` names the ones it can't.

## Shared assets

`src/main/resources/assets/mobends/bends/` (animators, model definitions, types, extensions) and
`misc/legacy-pack/assets/` are `main`'s files, copied as they are from the commit
`shared_assets_ref` names in `gradle.properties`. **Never edit them on this branch**, not even to
make one fit 1.8.9: the next copy from `main` would undo it. CI checks they're unchanged
(`misc/shared-assets.sh check`, the *Shared assets* workflow).

When a shared asset doesn't fit 1.8.9 (it names a class, a layer, a component or an id 1.8.9 doesn't
have, or needs a key 1.8.9 can't read):

1. Make the mod read it as it is, in code: `core/compat/SharedAssets.java` for what model definitions
   name, `EntityIds` for entity ids, the other `core/compat` classes for the rest.
2. If code can't cover it, the format has to change on `main`: open an issue there that says what
   1.8.9 lacks and what the asset would need to say (e.g. a `@variants` entry or an `@when` that
   holds on later versions only). Note it in TODO.md until it ships, then copy the assets again.

To take newer assets from `main`, run `misc/shared-assets.sh copy <commit on main>`: it replaces the
copies (removing what `main` removed) and sets `shared_assets_ref`. Do the steps in TODO.md,
*Keeping up with `main`*, that come with them, then run the build and the lab, and check in the game
what changed.

Branch-only resources aren't shared: the language files (`assets/mobends/lang/`, 1.8.9's `en_US`
names), `pack.mcmeta` and the development pack (`misc/dev-pack`) are this branch's own.

## Branches

```
forge-1.8.9              Mo' Bends 2.X for Minecraft 1.8.9
 ├─ feature/<name>       short-lived, merged via pull request
 ├─ fix/<name>
```

- Branch off `forge-1.8.9`, open a pull request back into `forge-1.8.9`.
- `forge-1.8.9` was branched from `forge-1.12` and ported; a change made there is ported here by hand.
  Neither merges from `main` (which builds the modern Minecraft versions); they share only the
  released core with it.
- What `main` changes that this branch has to follow is listed in TODO.md, *Keeping up with `main`*.
  A pull request on `main` that changes `core`'s API, the asset format or a shared asset comes with a
  pull request here adding its steps there. Shared assets are copied, never edited (see *Shared
  assets*).

## Releasing the mod

Set `mod_version` in `gradle.properties` (e.g. `2.0.0`, or `2.0.0-alpha.1` for a prerelease)
and `ModStatics.VERSION`, give `CHANGELOG.md` a `## <version>` section, and push the tag
`v<version>-1.8.9`. That runs `.github/workflows/release.yml`, which:

1. builds the mod's jar, `MoBends_1.8.9-<version>.jar`;
2. attaches it to the tag's GitHub release, creating it (from the changelog section) if there isn't
   one;
3. uploads the jar to Modrinth and CurseForge as version `<version>+1.8.9`, with the changelog
   section as its changelog. A version with `alpha` in it is released as an alpha, with `beta`, `rc`
   or `pre` as a beta, otherwise as a release.

The uploads need the secrets `MODRINTH_TOKEN` and `CURSEFORGE_TOKEN`, and the variables
`MODRINTH_PROJECT_ID` and `CURSEFORGE_PROJECT_ID`, the same ones `main`'s release uses
([what each is](https://github.com/mobends/MoBends/blob/main/CONTRIBUTING.md#releasing-the-mod)).
The secrets may also go in the `release` environment, which can be made to wait for a reviewer's
approval. If a release fails partway, re-run the failed jobs rather than pushing the tag again.

## Using a new `core`

The core is released from `main` (see CONTRIBUTING.md there) to GitHub Packages as
`goblinbob.mobends:mobends-core:<version>`. To build this branch with a new release, set `core_version`
in `gradle.properties`. The mod and the animation lab both use it.

## A token for GitHub Packages

Reading from GitHub Packages needs a GitHub token, even for public packages. In CI the built-in
`GITHUB_TOKEN` does (the workflows ask for `packages: read`). Locally, create a personal access token
(classic) with the `read:packages` scope and put it in `~/.gradle/gradle.properties`, outside the
repository:

```properties
gpr.user=<your GitHub username>
gpr.key=<the token>
```

Without it, Gradle warns about the missing token and fails to download `mobends-core`.

# Contributing to Mo' Bends

Thanks for helping out! This document explains how the repository is organised and how releases are
made.

The version line is about what players and pack authors get: **2.X** is Mo' Bends with the
reworked animation system (Kumo animators, entity types, extensions, model definitions), 1.X the
mod before it. `main` builds Mo' Bends 2.X for the modern Minecraft versions and loaders (see
[TODO.md](TODO.md) for the targets). Mo' Bends for Minecraft 1.12.2 (Forge) lives on the
`forge-1.12` branch, and Mo' Bends for Minecraft 1.8.9 (Forge) on the `forge-1.8.9` branch.

## Project layout

| Part | What it contains | Depends on Minecraft? |
|---|---|---|
| `core/` | The animation engine: Kumo, math, the animator format. Plain Java 8, shared with `forge-1.12` and `forge-1.8.9`. | **No** |
| `src/` | The mod for every modern Minecraft version and loader, as one source tree (see *One source tree* below). Compiled together with `core/` into each jar. | Yes |
| `animation-lab/` | A standalone test harness (JDK 21, no Minecraft) that compiles the mod's animation code from `src/` and `core/`, runs the animators through scripted scenarios and checks them against recorded traces. | No (it has stand-ins for the few 1.21.1 classes that code touches) |

Rules of thumb:

- If code doesn't need Minecraft, it belongs in `core/`. It must stay free of any `net.minecraft`
  import, so every Minecraft version (1.12.2 and 1.8.9 included) can share it, and it must compile
  as Java 8 (`core/` is built with `--release 8`).
- The lab compiles part of `src/` (see `modIncludes` in `animation-lab/build.gradle.kts`) against
  stand-ins for the Minecraft classes it touches (`animation-lab/src/mcstub/java`), and shims for the
  mod's classes it needs but doesn't compile (`animation-lab/src/mod/java`). Code there that starts
  using another Minecraft class or member needs it added to the stand-ins: the lab's build says which.

## One source tree

Every Minecraft version and loader is built from `src/` by [Stonecutter](https://stonecutter.kikugie.dev/).
Each combination is a *version node*, `versions/<minecraft>-<loader>` (generated, not committed), built
by `build.<loader>.gradle.kts`; their versions and dependencies are in `stonecutter.properties.toml`.
Code that differs between them is fenced with comments, which Stonecutter comments in and out:

```java
//? if >=1.21.2 {
applyPose(renderState);
//?} else {
/*applyPose(entity);*/
//?}
```

- `src/` always holds the code of one node, the *active* one (`stonecutter active` in
  `stonecutter.gradle.kts`). The IDE only compiles that one; `./gradlew build` builds them all.
- Switch the active node with the Stonecutter IntelliJ plugin or the `Set active project to <node>`
  Gradle tasks, never by editing the files by hand.
- **Only commit with the default node active** (`vcsVersion` in `settings.gradle.kts`, now
  `1.21.1-fabric`). Switching rewrites the fenced comments in your working copy; switch back
  (`./gradlew "Reset active project"`) before committing, or the diff fills up with comment noise.
  CI rejects it otherwise.
- Where vanilla's API differs between versions, prefer one small helper that fences it once over
  fences at every call: `core.client.VanillaDraw` (vertices, colours, poses; a colour is one ARGB
  `int` everywhere, as 1.21 has it), `core.util.Ids` (resource locations), `core.util.Draw` (the
  GUI's drawing) and `core.client.gui.Screens` (the screen shown). Write a condition with
  braces (`//? if >=1.21 {` … `//?}`), even around one line.
- A fix is made once, in one pull request, for every version. Adding a Minecraft version means adding
  a node in `settings.gradle.kts` (and its properties), **not** creating a branch.

### Loader code

Most of the mod talks to vanilla Minecraft only (mostly through Mixins), the same on every loader.
What does need a loader lives in its own package:

| Package | What |
|---|---|
| `goblinbob.mobends` and the rest | Loader-independent. **Must not use a loader API** (`net.fabricmc`, `net.neoforged`, `net.minecraftforge`). |
| `goblinbob.mobends.platform` | `Platform`: what the loader-independent code needs from the loader. |
| `goblinbob.mobends.fabric` | Fabric's entrypoint and `Platform`. Every file is fenced whole in `//? if fabric {`. |
| `goblinbob.mobends.neoforge` | NeoForge's entrypoint and `Platform`. Every file is fenced whole in `//? if neoforge {`. |
| `goblinbob.mobends.forge` | Forge's (1.20.1) entrypoint and `Platform`. Every file is fenced whole in `//? if forge {`. |

When the loader-independent code needs something from the loader, add it to `Platform` and implement
it in every loader package. Hooks into the game are vanilla Mixins (`goblinbob.mobends.mixin`,
`mobends.mixins.json`) wherever they can be, so they're written once for every loader. They're listed
in `MoBendsMixins` (the config's plugin), not in the JSON, so each Minecraft version lists its own.

On 26.x an entity is drawn from its render state, after its renderer ran: the state carries what Mo'
Bends bends it by (`BentRenderState`), and its models are drawn bent as they're drawn
(`ModelFeatureRendererMixin`), a layer's in the frame it submitted them in.

Fabric Loader alone doesn't put mods' assets in the resource manager (NeoForge does), nor sends a
mod's payloads, so the Fabric jar bundles Fabric API's resource loader and networking modules and
their base module, jar-in-jar (`build.fabric.gradle.kts`). Players don't need to install Fabric API;
nothing else from it is used. Mod Menu's API is compiled against (not bundled), for its Config button
(`fabric.MoBendsModMenu`, the `modmenu` entrypoint); without Mod Menu it's never loaded.

Forge 1.20.1 (`build.forge.gradle.kts`, ModDevGradle's legacy plugin) runs on SRG names, so its jar
is remapped and the mixins get a refmap, written as they compile. It ships an older Mixin without
MixinExtras, so the jar bundles MixinExtras, jar-in-jar; that Mixin also injects into a constructor
only at its end (`@At("TAIL")`), so wrap a call in a constructor with `@WrapOperation` instead. A mixin
into another mod's method (GeckoLib's) needs `remap = false` on Forge, fenced with `//? if forge {`.
Forge 1.20.1 also loads a mod's resources only with a `pack.mcmeta`, which only its jar gets.

CI (`.github/scripts/check-sources.sh`) checks that no other package uses a loader API, and that
`src/` is committed with the default node active. Run it before pushing if you like.

### Other mods

Other mods are optional. GeckoLib is a compile-only dependency; its mixins (`mixin.geckolib`) have
their own config, `mobends.geckolib.mixins.json`, which applies them only when GeckoLib is installed.
Nothing outside that package touches GeckoLib's classes but `standard.compat.geckolib.GeoArmorBones`
(26.x), which only those mixins load.

## Building and running

Gradle runs on JDK 25 and builds 26.3 with it too, 1.21.1 with JDK 21, 1.20.1 with JDK 17. You don't need to install any: Gradle
downloads them (`gradle/gradle-daemon-jvm.properties`, and the toolchains of the build scripts).
`mise.toml` names the JDK that starts Gradle for those who use [mise](https://mise.jdx.dev). Other branches name
theirs too (JDK 8 on `forge-1.12`), so switching branches or worktrees switches the JDK. Put personal overrides in
`mise.local.toml`, which is ignored.

| Command | What |
|---|---|
| `./gradlew build` | Builds every node, and tests `core/`. Jars in `versions/<node>/build/libs/`. |
| `./gradlew buildAndCollect` | The same, then copies every jar into `build/libs/<version>/`. |
| `./gradlew :1.21.1-fabric:runClient` | Runs a node's client (`runServer` for its server). Every node shares the `run/` directory. |
| `./gradlew :1.21.1-fabric:runClient -Pgeckolib` | The same, with GeckoLib (optional for Mo' Bends) installed; on 26.3, with Fantasy Armor too, GeckoLib armour to try on. |
| `./gradlew :26.3-fabric:runClient -PbetterCombat` | The same, with Better Combat, Fabric API, Cloth Config and Player Animation Library. Walk and attack to test the built-in PAL player extension. |
| `./gradlew :core:test` | Tests the core. |
| `cd animation-lab && ./gradlew test` | Runs the animation lab (see its README). |

### Checking a change

- Before pushing: `.github/scripts/check-sources.sh`, `.github/scripts/check-docs.py` and `./gradlew build`. If `core/`, the animators
  or the animation code in `src/` change, the animation lab too.
- **Geometry and transforms can be checked without the game.** A standalone program run against the
  built classes and the real vanilla meshes, comparing the bent parts with vanilla's at rest (every
  vertex and UV) and the layers' frames with the drawn parts, catches most mistakes before the game
  does.
- **Then check it in the game.** `./gradlew :1.21.1-fabric:runClient --args="--quickPlaySingleplayer 'New World'"`
  starts the client straight into a world. On NeoForge, `--args` breaks the dev launcher: run
  `:1.21.1-neoforge:runClient` plain and pick the world. Only one client can hold a world: close
  earlier test clients first (a `session.lock` error in the log means one is still open).
- To compare a mob with vanilla, use a resource pack with an extension whose only layer is a
  `core:vanilla` node, on every other second (`"@when"` on `entityTicksExisted`): it switches the mob
  back and forth in place.
- **Done with a [TODO.md](TODO.md) item? Remove it, don't tick it off.** TODO.md lists only what's
  left; what's done is in the git history. If it was the last item of a list, remove the list's
  heading item too, and update any text that says what's left.

## Branches

```
main                     Mo' Bends 2.X for the modern Minecraft versions × loaders
 ├─ feature/<name>       short-lived, merged via pull request
 ├─ fix/<name>
forge-1.12               Mo' Bends 2.X for Minecraft 1.12.2
forge-1.8.9              Mo' Bends 2.X for Minecraft 1.8.9
```

- Branch off `main`, open a pull request back into `main`. For 1.12.2, branch off `forge-1.12`
  instead, and for 1.8.9 off `forge-1.8.9`; each one's CONTRIBUTING.md describes how its version is
  built and released.
- Title a pull request `<type>: <summary>` (`feat`, `fix`, `docs`, …). If it targets a legacy version's
  branch, add the version from the branch name as the scope:
  - a feature targeting `main`: `feat: Foo bar`
  - a fix targeting `main`: `fix: Foo bar`
  - a feature targeting `forge-1.12`: `feat(1.12): Foo bar`
  - a fix targeting `forge-1.8.9`: `fix(1.8.9): Foo bar`
- CI builds every node and runs the `core/` tests and the animation lab. All of them must pass.
- Nothing goes straight to `main`: every change is a pull request. Keep its description stupidly
  simple and clear: a sentence of what it does, a short *What changed* list, *Not yet*, *Tested*. No
  implementation detail. Say plainly what was and wasn't checked in the game, and on which loader.
- **Every pull request comes with its entry in [CHANGELOG.md](CHANGELOG.md)**, under `## Unreleased`
  at the top (add the section if the last release took it), in *Added*, *Changed*, *Fixed*,
  *Removed* or *Not yet*, in that order. Write it for players and pack authors: what they'll see,
  not how it was done. If the PR changes or finishes something an entry there already mentions,
  update that entry instead of adding another. Only a change nobody using the mod can see (a
  refactor, the build, CI, the docs, the lab) goes without one.
- **A pull request that changes the asset format or a setting changes [docs/guide/](docs/guide/) too**:
  it's the format's spec, and what mobends.com shows as its docs. There is no other copy to update.
- `forge-1.12` and `forge-1.8.9` don't merge from `main`. They share the engine by depending on a
  published, pinned release of `core` (see [TODO.md](TODO.md)): an engine fix is made in `core/` on
  `main`, released, and the dependency bumped on each of them.
- A pull request here that changes something `forge-1.12` or `forge-1.8.9` has to follow comes with a
  pull request into each branch that needs it, adding the steps to that branch's TODO.md, *Keeping up
  with `main`*, under this PR's number: a change to `core`'s API (and the release it waits for), to
  the asset format (a new definition or animator key), to an asset the branch ships too, or to the
  lab's goldens of a scenario the branch has too. Say what to change there and how to check it, not
  how it was done here. A change a version doesn't need (a loader, a Mixin, a mob it doesn't have)
  needs nothing on its branch.
- Write the steps for the version they're for. 1.8.9 lacks more than 1.12.2 does: no off hand, no
  left-handed entities, no elytra, no shield (a sword blocks instead), only players use items, no
  stray, husk or polar bear, and the wither skeleton and the zombie villager are a skeleton and a
  zombie of another type rather than classes of their own. `forge-1.8.9` backports what its code and
  animators name in `core/compat`, so the assets stay the same, but a step that names a class, a
  command (`/summon`) or a lab scenario 1.8.9 doesn't have says what to do there instead (see *What
  1.8.9 lacks* in its CONTRIBUTING.md).
- `1.X/forge-1.12` holds the 1.X line (up to 1.2.2) and is no longer developed.

## Versioning and releases

| What | Version line | Tag | Released from |
|---|---|---|---|
| The mod for the modern versions | 2.X | `v2.x.y` | `main` |
| The mod for 1.12.2 | 2.X | `v2.x.y-1.12.2` | `forge-1.12` |
| The mod for 1.8.9 | 2.X | `v2.x.y-1.8.9` | `forge-1.8.9` |
| The engine library | follows the mod | `core-2.x.y` | `main` |

- The mod's version is `mod.version` in `stonecutter.properties.toml`. Jars are named
  `mobends-<version>+<minecraft>-<loader>.jar`, e.g. `mobends-2.0.0+1.21.1-neoforge.jar`.
- A modern release ships every node at once (see *Releasing the mod* below).
- `core` gets a new release when its API changes, or when another branch needs a change from it.

### Releasing the mod

Set `mod.version` in `stonecutter.properties.toml` (e.g. `2.0.0`, or `2.0.0-alpha.2` for a
prerelease), rename `CHANGELOG.md`'s `## Unreleased` section to `## <version>` (the pull requests
since the last release have filled it in), merge that into `main`, and push the tag
`v<version>` on `main` (e.g. `git tag v2.0.0 && git push origin v2.0.0`). That runs
`.github/workflows/release.yml`, which:

1. checks the tag matches `mod.version` and is on `main`, and stops otherwise;
2. builds every node (`./gradlew buildAndCollect`), and Mo' Bends' signed resource packs: Legacy
   Mo' Bends (`misc/legacy-pack`) twice, `Legacy-Mo-Bends-<version>.zip` for 1.12.2 to 1.21.1 and
   `Legacy-Mo-Bends-26.x-<version>.zip` for 26.x (26.x refuses a `pack.mcmeta` that also says it
   supports 1.12.2's formats, so the build gives that one 26.x's range instead).
3. attaches every jar, `mobends-<version>+<minecraft>-<loader>.jar`, and the packs to the tag's GitHub
   release, creating it (from the changelog section) if there isn't one. A version with a `-` suffix
   is a prerelease;
4. uploads each jar to Modrinth and CurseForge as its own version, `<version>+<minecraft>-<loader>`,
   for its loader and the Minecraft releases in its `mod.mc_releases`, with the changelog section as
   its changelog. A version with `alpha` in it is released as an alpha, with any other `-` suffix as
   a beta, otherwise as a release;
5. uploads the Legacy pack to its own Modrinth and CurseForge projects: the one zip as `<version>`,
   for 1.12.2 and the nodes' Minecraft releases before 26, the other as `<version>+26.x`, for the
   26.x nodes'. **Also switched off for now** (TODO.md, *Legacy Mo' Bends pack*). Compat+ is empty and its
   build and release steps are commented out.

A new node needs no change to the workflow: give its Minecraft version a `mod.mc_releases` in
`stonecutter.properties.toml`.

The uploads use the same repository variables and secrets as the 1.12.2 and 1.8.9 releases (see
CONTRIBUTING.md on `forge-1.12` and `forge-1.8.9`), under *Settings → Secrets and variables → Actions*:

| Name | Kind | What |
|---|---|---|
| `MODRINTH_TOKEN` | secret | A Modrinth personal access token with *Create versions*, *Read projects* and *Read versions*. |
| `CURSEFORGE_TOKEN` | secret | A CurseForge API token (authors.curseforge.com, *API tokens*). |
| `MODRINTH_PROJECT_ID` | variable | The mod's Modrinth project id (or slug). |
| `CURSEFORGE_PROJECT_ID` | variable | The mod's CurseForge project id (a number). |
| `LEGACY_PACK_MODRINTH_PROJECT_ID` | variable | The Legacy Mo' Bends pack's Modrinth project id (or slug). |
| `LEGACY_PACK_CURSEFORGE_PROJECT_ID` | variable | The Legacy Mo' Bends pack's CurseForge project id (a number). |
| `MOBENDS_PACK_SIGNING_KEY` | secret | The private key that signs Mo' Bends' own resource packs (PKCS#8, base64; see docs/content.md). |

A version can't be uploaded to Modrinth or CurseForge twice. If a release fails partway, re-run the
failed jobs rather than pushing the tag again.

The packs are signed with `MOBENDS_PACK_SIGNING_KEY`. Locally, `./gradlew :core:legacyPack
:core:legacyPack26 -Ppack_signing_key=<file>` does the same into `build/packs/`. The private key is never committed. Keep
a copy in a password manager. A lost key means new packs need a mod release that ships a new public
key.

### Releasing `core`

Push a tag named `core-<version>` on `main` (e.g. `git tag core-2.0.0 && git push origin core-2.0.0`).
CI (`.github/workflows/publish-core.yml`) tests `core/` and publishes it to GitHub Packages as
`goblinbob.mobends:mobends-core:<version>`. A version can't be published twice, so bump it for every release.

Reading from GitHub Packages needs a GitHub token, even for public packages. In CI the built-in
`GITHUB_TOKEN` does; locally, use a personal access token with the `read:packages` scope.

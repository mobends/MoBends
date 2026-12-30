# Contributing to Mo' Bends for 1.12.2

[`main`'s CONTRIBUTING.md](https://github.com/mobends/MoBends/blob/main/CONTRIBUTING.md) has
what goes for every version: how pull requests are titled and described, and when they need a
changelog entry. This one has what's different on `forge-1.12`.

## Project layout

| Part | What it contains | Depends on Minecraft? |
|---|---|---|
| `mobends-core` (a dependency) | The animation engine: Kumo, math, the animator format. Plain Java 8. Developed in `core/` on `main`, and used here as a pinned release (`core_version` in `gradle.properties`). | **No** |
| root (`src/`) | The Forge 1.12.2 mod: connects the core to the vanilla models, entity state and rendering; the entities, menus, networking and config. Bundles `mobends-core` into its jar. | Yes |
| `animation-lab/` | A standalone test harness (JDK 21, no Forge) that runs the animators through scripted scenarios and checks them against recorded traces. | No (it stubs the few Minecraft classes it needs) |

Rules of thumb:

- If code doesn't need Minecraft, it belongs in the core. Change it in `core/` on `main`, release it,
  and bump `core_version` here (see *Using a new `core`* below). Never copy engine code into this branch.
- Code the lab compiles (see `modIncludes` in `animation-lab/build.gradle.kts`) must not use newer
  Java than 8; the lab compiles it with `--release 8` to catch that.

## Branches

```
forge-1.12               Mo' Bends 2.X for Minecraft 1.12.2
 ├─ feature/<name>       short-lived, merged via pull request
 ├─ fix/<name>
```

- Branch off `forge-1.12`, open a pull request back into `forge-1.12`.
- `forge-1.12` doesn't merge from `main` (which builds the modern Minecraft versions); it shares only
  the released core with it.
- What `main` changes that this branch has to follow is listed in TODO.md, *Keeping up with `main`*.
  A pull request on `main` that changes `core`'s API, the asset format or a shared asset comes with a
  pull request here adding its steps there.

## Releasing the mod

Set `mod_version` in `gradle.properties` (e.g. `2.0.0`, or `2.0.0-alpha.1` for a prerelease)
and `ModStatics.VERSION`, give `CHANGELOG.md` a `## <version>` section, and push the tag
`v<version>-1.12.2`. That runs `.github/workflows/release.yml`, which:

1. builds the mod's jar, `MoBends_1.12.2-<version>.jar`;
2. attaches it to the tag's GitHub release, creating it (from the changelog section) if there isn't
   one;
3. uploads the jar to Modrinth and CurseForge as version `<version>+1.12.2`, with the changelog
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

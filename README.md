# Mo' Bends for Minecraft 1.8.9

This is the `forge-1.8.9` branch: Mo' Bends 2.X for Minecraft 1.8.9 (Forge). What Mo' Bends is, the other
versions and the docs are on [`main`](https://github.com/mobends/MoBends). What's here is only what's different
for 1.8.9:

| | |
|---|---|
| [CONTRIBUTING.md](CONTRIBUTING.md) | How this branch is put together, what 1.8.9 lacks, the assets shared with `main`, releases |
| [docs/](docs/README.md) | What works differently than on `main` |
| [TODO.md](TODO.md) | What `main` has changed that this branch has to follow |
| [CHANGELOG.md](CHANGELOG.md) | What changed in the 1.8.9 releases |

## Local Development Setup
Gradle runs on JDK 17 or later; the mod is compiled for Java 8, and Gradle downloads a JDK 8 for that if it
can't find one. If you use [mise](https://mise.jdx.dev), `mise.toml` picks JDK 17 to run Gradle.

The animation engine is downloaded from GitHub Packages, which needs a GitHub token even to read:
see [CONTRIBUTING.md](CONTRIBUTING.md#a-token-for-github-packages).

Run the game with `./gradlew runClient`, or from IntelliJ IDEA with the run configurations
`./gradlew genIntellijRuns` makes. `./gradlew build` builds the mod (`build/libs/MoBends_1.8.9-<version>.jar` is
the one to install) and runs the tests.

On Apple Silicon, LWJGL 2's natives need an x86-64 JDK 8 (run under Rosetta):
`./gradlew runClient -Pclient_java_home=/Library/Java/JavaVirtualMachines/temurin-8.jdk/Contents/Home`.

### Playing under a fixed name
The development client picks a random name (`Player123`) on every launch. To test entity types that
select players by name (see `misc/examples/player-name-type`), pick one:
- Gradle: `./gradlew runClient -Pmc_username=BendyTester`.
- IntelliJ IDEA: add `--username BendyTester` to the *Program arguments* of the client run configuration.

### Troubleshooting
- Crashing on a NullPointerException inside FML.
    - Click "Download Sources" in the Gradle sidebar

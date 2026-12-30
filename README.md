# Mo' Bends for Minecraft 1.12.2

This is the `forge-1.12` branch: Mo' Bends 2.X for Minecraft 1.12.2 (Forge). What Mo' Bends is, the other
versions and the docs are on [`main`](https://github.com/mobends/MoBends). What's here is only what's different
for 1.12.2:

| | |
|---|---|
| [CONTRIBUTING.md](CONTRIBUTING.md) | How this branch is put together, and how it's released |
| [docs/](docs/README.md) | What works differently than on `main` |
| [TODO.md](TODO.md) | What `main` has changed that this branch has to follow |
| [CHANGELOG.md](CHANGELOG.md) | What changed in the 1.12.2 releases |

## Local Development Setup
Use JDK 8, e.g. [Eclipse Temurin](https://adoptium.net/temurin/releases?version=8&os=any&arch=any).
If you use [mise](https://mise.jdx.dev), `mise.toml` picks it for you (Azul Zulu, which has a build for Apple Silicon).

The animation engine is downloaded from GitHub Packages, which needs a GitHub token even to read:
see [CONTRIBUTING.md](CONTRIBUTING.md#a-token-for-github-packages).

Run the game with `./gradlew runClient` (or `./gradlew runServer`), or from IntelliJ IDEA with the run configurations
`./gradlew genIntellijRuns` makes. `./gradlew build` builds the mod (`build/libs/*-all.jar` is the one to install) and runs
the tests. On Apple Silicon, [run-arm64/](run-arm64/README.md) runs the client natively.

### Playing under a fixed name
The development client picks a random name (`Player123`) on every launch. To test entity types that
select players by name (see `misc/examples/player-name-type`), pick one:
- Gradle: `./gradlew runClient -Pmc_username=BendyTester` (also works with `run-arm64/runClient.sh -Pmc_username=BendyTester`).
- IntelliJ IDEA: add `--username BendyTester` to the *Program arguments* of the client run configuration.

### Running with GeckoLib
Mo' Bends poses armour made with GeckoLib when GeckoLib is installed, but the development client
runs without it. To test that, add `-Pwith_geckolib`: GeckoLib and its example items (the potato
armour among them, in the *GeckoLib Examples* creative tab) are then loaded too.
- Gradle: `./gradlew runClient -Pwith_geckolib` (also works with `run-arm64/runClient.sh -Pwith_geckolib`).
- IntelliJ IDEA (which takes the classpath from its Gradle sync): add `with_geckolib=true` to your
  own `~/.gradle/gradle.properties` and reload the Gradle project; `with_geckolib=false` turns it off again.

### Troubleshooting
- Crashing on a NullPointerException inside FML.
    - Click "Download Sources" in the Gradle sidebar

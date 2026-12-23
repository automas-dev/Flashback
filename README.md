<h1 align="center">Flashback</h1>

Copyright 2024 Moulberry. Do not reupload or redistribute.

Flashback is a Minecraft mod which allows you to record your Minecraft gameplay, play it back and create stunning cinematic shots

## How to install
1. Install Fabric (https://fabricmc.net/wiki/install)
2. Download Flashback from https://modrinth.com/mod/flashback/
3. Install Flashback's JAR into your mods folder (.minecraft/mods)
4. Run the game

## Support

If you need assistance installing or using the mod, feel free to join the [discord](https://discord.gg/flashbacktool) and ask for help in #support

## Contributing

Flashback currently does not accept outside contributions

## Development

### Requirements

- **JDK 25**: a full JDK, not just a JRE (e.g. `sudo apt install openjdk-25-jdk-headless` on Debian/Ubuntu)
- **make**: optional, the Makefile is a thin wrapper around the Gradle wrapper (`./gradlew`)
- An internet connection for the first build, which downloads Gradle, Minecraft and all dependencies

Gradle itself does not need to be installed: the included wrapper fetches the right version (see `gradle/wrapper/gradle-wrapper.properties`).

### Project dependencies

Versions are set in `gradle.properties` and `build.gradle`.

| Dependency | Purpose |
|---|---|
| Minecraft 26.4, Fabric Loader, Fabric API | Mod platform |
| Lattice | Config UI (bundled) |
| MixinConstraints, MixinSquared | Mixin utilities (bundled) |
| Apache Commons Math | Math utilities (bundled) |
| JavaCV / FFmpeg (bytedeco) | Video export (shaded); custom FFmpeg natives in `ffmpeg/` |
| ImGui (Java binding) | Editor UI (shaded); jars in `deps/` |
| Sodium, Iris, Distant Horizons, Bobby, Simple Voice Chat, Mod Menu, ScalableLux, Moonrise | Compile-only, for mod compatibility |
| DevAuth | Dev environment only: log in with a real Minecraft account in `runClient` |
| JUnit 5, fabric-loader-junit | Tests |
| JaCoCo | Test coverage |
| Spotless, Checkstyle | Formatting and linting |

### Common tasks

Run `make` with no arguments to list every target.

| Command | What it does |
|---|---|
| `make setup` | First-time setup: download dependencies and generate decompiled Minecraft sources for your IDE |
| `make build` | Compile, run tests and build the mod jar into `build/libs/` |
| `make jar` | Build the mod jar without running tests |
| `make test` | Run the test suite |
| `make test-one T='*SomeTest*'` | Run only tests matching a filter |
| `make coverage` | Run tests, write a coverage report and check coverage minimums |
| `make lint` | Check formatting (Spotless) and lint rules (Checkstyle) |
| `make format` | Fix formatting problems |
| `make run-client` | Launch Minecraft with the mod in a dev environment |
| `make clean` | Remove build outputs |

The dev client runs from `run/` (ignored by git), so worlds are saved in `run/saves/` and Flashback recordings in `run/flashback/replays/`. `make clean` does not touch this folder.

### Tests

Tests live in `src/test/java` and use JUnit 5. `fabric-loader-junit` starts Fabric Loader for the test run, so tests can use Minecraft and Flashback classes with mixins and access wideners applied. Tests that touch game content should bootstrap Minecraft first:

```java
@ExtendWith(MinecraftBootstrap.class)
class MyTest {
```

Tests run from `build/junit/`, so files Fabric Loader writes during the run stay out of the project root.

### CI and releases

GitHub Actions (`.github/workflows/ci.yml`) runs lint, tests and a build for every pull request. A push to `main` also creates a version tag. The job that publishes a GitHub release with the mod jar and its SHA-256 file is commented out for now.

The version comes from the latest `vX.Y.Z` tag and the commit message, and replaces `mod_version` from `gradle.properties` (which is only used for local builds):

| Commit message | Next version |
|---|---|
| `Release: 1.2` footer | `1.2.0`, or the next patch if `1.2` already exists |
| `feat: ...` | Minor |
| `feat!: ...`, `fix!: ...` or `BREAKING CHANGE:` | Major |
| Anything else | Patch |
| `Release: none` footer | No new version or tag |

### IDE

Open the project folder in IntelliJ IDEA as a Gradle project, and set the project SDK to JDK 25. Fabric Loom generates run configurations for the client.

## License

This project is licensed with a custom license, see [LICENSE.md](https://github.com/Moulberry/Flashback/blob/master/LICENSE.md)
The localization files (src/main/resources/assets/flashback/lang) are licensed separately under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

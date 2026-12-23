# Flashback

Fabric mod for Minecraft 26.4 that records gameplay and plays it back for cinematic editing. Java 25, Gradle (Fabric Loom).

## Commands

- `make build` - compile, test, build jar to `build/libs/`
- `make test` / `make test-one T='*Name*'` - run tests
- `make coverage` - run tests, write the JaCoCo report to `build/reports/jacoco/test/html/`, check coverage minimums (also part of `make build`)
- `make run-client` - launch dev client (runs from `run/`)

Requires a full JDK 25 (not a JRE).

## Layout

- `src/main/java/com/moulberry/flashback/` - `record/` recording, `playback/` replay, `editor/` ImGui editor UI, `exporting/` video export (FFmpeg), `keyframe/` camera keyframes, `mixin/` mixins, `compat/` other-mod compatibility
- Mixins are registered in `src/main/resources/flashback.mixins.json`; access widener is `flashback.accesswidener`
- `deps/` and `ffmpeg/` hold local jars (ImGui, FFmpeg natives); don't remove them

## Tests

JUnit 5 with `fabric-loader-junit`, in `src/test/java`. Tests that touch game content must call `SharedConstants.tryDetectVersion()` and `Bootstrap.bootStrap()` first.

Line coverage minimums are set per class in `coverageMinimums` in `build.gradle`; add a class there when you add tests for it.

# Contributing

Thanks for helping. Issues and pull requests are welcome.

## Building

Java 21 is required (Gradle runs the build with whatever `JAVA_HOME` points at).

```sh
./gradlew build                       # library jar, unit tests, javadoc
./gradlew -p example runClientUiTest  # the example mod's UI suite, built against these sources
```

`runClientUiTest` opens a real Minecraft window, so it needs a desktop session with OpenGL (see the README's
requirements). It exits on its own and `verifyClientUiTest` fails the build if any scenario failed.

## Changes

- Keep the library generic: nothing specific to one mod.
- Pure logic (filters, results, geometry, colors, the step engine) gets JUnit tests under `src/test`.
  Behavior that needs a client gets a scenario: in `UiTestSelfChecks` for the suite itself, or in the example.
- Public classes and methods get javadoc. Everything under `internal` may change without notice.
- Commits follow [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `docs:`, ...).
- Add a line to `CHANGELOG.md` under *Unreleased*.

## Minecraft versions

Each Minecraft line lives on its own branch and publishes its own artifact, `neouitest-<minecraft version>`:

| Branch | Minecraft | NeoForge |
|---|---|---|
| `main` | 1.21.1 | 21.1.x |

When a new line is added (26.x), `main` moves to it and the previous line continues on an `mc/<version>` branch
(for example `mc/1.21.1`). Fixes land on the newest line first and are cherry-picked back. The pure classes
(`UiRect`, `UiColor`, `UiTestImage`, the filter, results and step engine) carry over unchanged; the
Minecraft-facing ones (context, capture, tooltip recorder, input isolation, test world) are ported per line.

## Releasing

1. Set `mod_version` in `gradle.properties`, move the *Unreleased* notes in `CHANGELOG.md` under the version.
2. `./gradlew build` and `./gradlew -p example runClientUiTest` must pass.
3. Tag `v<version>` and create a GitHub Release with the notes, attaching
   `build/libs/neouitest-<minecraft>-<version>.jar`, `-sources.jar` and `-javadoc.jar`.
4. Check consumption from the release: `./gradlew -p example runClientUiTest -PneouitestSource=release`.

# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.2.0] - 2026-12-06

### Changed

- Languages are restored lazily instead of after every scenario. Each switch reloads every mod's resources, so a
  scenario now starts in the language of its first step when that step is `language(code)`, and in the initial
  language otherwise (the suite switches back first only if another language is still selected). Consecutive
  scenarios in the same language share one reload. At the end the suite selects the initial language again
  without a reload, since the client stops. Scenario outcomes and screenshots are unchanged; a scenario's
  `ticks` now include the switch back to the initial language when it needs one.

### Added

- `-PuitestGroupByLanguage` (`-Dneouitest.groupByLanguage=true`): opt-in stable grouping of the run order by the
  language each scenario starts in, initial language first, so the suite reloads once per language.
- `UiTestScenario#startLanguage()`.
- `languageReloads` in `uitest-results.json`: resource reloads the language switches took.
- Example scenarios `gizmo_screen_pt_br` (right after another pt_br scenario) and `initial_language` (no language
  step after them), and a `checkLanguageReloads` task asserting the reload count of an unfiltered run.

## [0.1.0] - 2026-12-05

First release, for Minecraft 1.21.1 / NeoForge 21.1 (artifact `dev.alejandrofelipe:neouitest-1.21.1:0.1.0`).

### Added

- Client suite armed by `-Dneouitest.enabled=true` (inert otherwise): creates a fresh superflat test world,
  runs the registered scenarios one client tick at a time, writes `uitest-results.json` and stops the client.
- Scenario API: `RegisterUiTestScenariosEvent` and `UiTestScenario.builder(id)` with tags, timeouts, actions,
  waits (ticks, conditions, screens, tooltips), block placement, items, block use, client screens, language
  switching, window resizing, screenshots and cleanup steps; the suite resets screen, language, window size and
  mouse after every scenario.
- `UiTestContext`: player and integrated server access (server task failures fail the scenario), menus and
  screens, simulated hover over coordinates or slots, the rendered tooltip (text and box), the last screenshot,
  and render target capture with alpha.
- `UiAssertions`: screen class, text boxes measured with the real font, rectangle containment and overlap,
  pixel color, alpha and region checks. `UiRect`, `UiColor`, `UiTestImage` and `RenderedTooltip` helpers.
- Id (`neouitest.only`) and tag (`neouitest.tags`, `!tag` excludes) filters.
- Screenshots in `uitest-screenshots/<namespace>/<path>[-<name>].png`, the previous run kept in
  `uitest-screenshots-previous`.
- OS mouse and keyboard input isolated while the suite runs; a progress bar and window title that never reach
  a capture; holding Shift, Ctrl or Alt pauses the scenarios.
- Self-check scenarios for input isolation and the progress display (tag `neouitest-self`).
- `gradle/neouitest.gradle` script plugin: `uitest` source set, library dependency from the GitHub Release,
  `clientUiTest` run and the `verifyClientUiTest` check.
- `example/` consumer mod whose `runClientUiTest` passes against the sources or the published release.

[Unreleased]: https://github.com/alejandrofelipe/neoforge-uitest/compare/v0.2.0...HEAD
[0.2.0]: https://github.com/alejandrofelipe/neoforge-uitest/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/alejandrofelipe/neoforge-uitest/releases/tag/v0.1.0

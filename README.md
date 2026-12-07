# neoforge-uitest

Automated **client-side UI tests** for NeoForge mods. Your scenarios open real screens and menus in a real
Minecraft client, hover slots and widgets, switch languages, resize the window, take screenshots, and assert on
what was actually rendered: text boxes measured with the real font, rectangles, tooltips and pixels. The client
runs the suite on its own, writes a JSON report and exits; a Gradle check fails the build on any failure.

- Minecraft **1.21.1**, NeoForge **21.1.x**, Java 21 (artifact `neouitest-1.21.1`).
- Client only, and completely inert unless the client is started with `-Dneouitest.enabled=true`.
- Keeps your scenarios and the library **out of your release jar**: they live in a `uitest` source set that only
  the UI test run loads.
- MIT licensed. No authentication needed to consume it.

```text
> gradlew runClientUiTest
uitest: [5/10] neouitest_example:gizmo_tooltip_pt_br
uitest: neouitest_example:gizmo_tooltip_pt_br ok (66 tick(s))
...
uitest: all 10 scenario(s) passed; screenshots in run/clientUiTest/uitest-screenshots
BUILD SUCCESSFUL
```

## Contents

- [Requirements](#requirements)
- [Quick start](#quick-start)
- [Gradle setup](#gradle-setup)
- [Writing scenarios](#writing-scenarios)
- [API](#api)
- [Filters](#filters)
- [Results](#results)
- [How a run works](#how-a-run-works)
- [Troubleshooting](#troubleshooting)
- [Limitations](#limitations)

## Requirements

- **A desktop session with OpenGL.** This is not headless: the suite renders a real 1280x720 window. Run it on
  an unlocked desktop (a locked Windows session or a minimized window renders nothing, and the suite times
  out), or on Linux CI under a virtual display such as `xvfb-run` with Mesa.
- You can keep working while it runs: the suite isolates OS mouse and keyboard input from the game, so moving
  the mouse over the window or typing into it changes nothing. Holding **Shift, Ctrl or Alt** over the window
  pauses the scenarios until released (those keys are read from the live keyboard state).
- Java 21 and NeoGradle 7.1 (userdev), as for any 1.21.1 mod.

## Quick start

1. Copy [`gradle/neouitest.gradle`](gradle/neouitest.gradle) into your project (or apply it from a tag URL, see
   below) and apply it **after** the NeoGradle plugin in `build.gradle`:

   ```groovy
   plugins {
       id 'net.neoforged.gradle.userdev' version '7.1.38'
   }
   // ... your usual setup ...
   apply from: 'gradle/neouitest.gradle'
   ```

2. Write a scenario in `src/uitest/java`:

   ```java
   @EventBusSubscriber(modid = "mymod", value = Dist.CLIENT)
   public final class MyUiTests {
     @SubscribeEvent
     static void register(RegisterUiTestScenariosEvent event) {
       BlockPos pos = new BlockPos(0, -60, 2); // in front of the player
       event.register(UiTestScenario.builder(ResourceLocation.fromNamespaceAndPath("mymod", "furnace"))
           .tags("gui")
           .placeBlock(pos, Blocks.FURNACE.defaultBlockState())
           .useBlock(pos)
           .waitForScreen(FurnaceScreen.class)
           .screenshot()
           .run("title fits", ctx -> {
             FurnaceScreen screen = ctx.screen(FurnaceScreen.class);
             UiAssertions.assertTextFits(ctx.font(), screen.getTitle(),
                 new UiRect(screen.getGuiLeft() + 8, screen.getGuiTop() + 6, screen.getXSize() - 16, 9));
           })
           .build());
     }
   }
   ```

3. Run it:

   ```sh
   ./gradlew runClientUiTest
   ```

   A client window opens, creates a fresh superflat world, runs the scenarios, writes
   `run/clientUiTest/uitest-results.json` plus screenshots, and closes. `verifyClientUiTest` then fails the
   build if anything failed, listing each failure.

The [`example/`](example) folder is a complete consumer mod with eight scenarios (ten with the library's self-checks); its
`runClientUiTest` is part of the release checklist (see [CONTRIBUTING](CONTRIBUTING.md)).

## Gradle setup

### The script plugin

[`gradle/neouitest.gradle`](gradle/neouitest.gradle) does the whole setup. Apply it after the NeoGradle userdev
plugin, from a copy in your repository (recommended: works offline and is reviewed with your code) or straight
from a tag:

```groovy
ext.neouitestVersion = '0.2.0' // optional; defaults to the release the script ships with
apply from: 'https://raw.githubusercontent.com/alejandrofelipe/neoforge-uitest/v0.2.0/gradle/neouitest.gradle'
```

It adds:

| What | Details |
|---|---|
| `uitest` source set | `src/uitest/java` and `src/uitest/resources`; compiles against `main` and its dependencies. |
| Library dependency | `uitestImplementation "dev.alejandrofelipe:neouitest-1.21.1:<version>"` from the GitHub Release. |
| `clientUiTest` run | Task `runClientUiTest`: client, 1280x720, `-Dneouitest.enabled=true`, work dir `run/clientUiTest`, mod sources `main` + `uitest`. |
| `verifyClientUiTest` | Runs after `runClientUiTest`; fails unless that run wrote `uitest-results.json` with every scenario `ok`. |

Your `jar` task is untouched: it packs `main` only, so scenarios and the library never ship. The example
proves it with a `checkReleaseJar` task wired into `check`.

### Manual setup (what the script does)

If you prefer to write it yourself:

```groovy
repositories {
    ivy {
        name = 'neoforge-uitest releases'
        url = 'https://github.com/alejandrofelipe/neoforge-uitest/releases/download'
        patternLayout { artifact 'v[revision]/[module]-[revision](-[classifier]).[ext]' }
        metadataSources { artifact() }
        content { includeGroup 'dev.alejandrofelipe' }
    }
}

sourceSets {
    uitest {
        compileClasspath += sourceSets.main.output
        runtimeClasspath += sourceSets.main.output
    }
}
configurations {
    uitestImplementation.extendsFrom(configurations.implementation)
    uitestCompileOnly.extendsFrom(configurations.compileOnly)
    uitestRuntimeOnly.extendsFrom(configurations.runtimeOnly)
}
dependencies {
    uitestImplementation 'dev.alejandrofelipe:neouitest-1.21.1:0.2.0'
}

runs {
    clientUiTest {
        runType 'client'
        workingDirectory project.layout.projectDirectory.dir('run').dir('clientUiTest')
        systemProperty 'neouitest.enabled', 'true'
        arguments.addAll '--width', '1280', '--height', '720'
        modSource project.sourceSets.main
        modSource project.sourceSets.uitest
    }
}
```

plus a check task reading `run/clientUiTest/uitest-results.json` (copy `verifyClientUiTest` from the script).

### Why a source set and not `main`

The scenarios are grouped with your mod in the run (`main` and `uitest` form one mod, so `@EventBusSubscriber`
classes in `uitest` are found), but only the `clientUiTest` run includes `uitest`. Your regular `client` run,
`runData`, game tests and the release jar never see the library or the scenarios. Mod code the scenarios need
(screens, menus, registries) is simply on their classpath through `main`. If a scenario needs a test-only hook
in your mod, prefer reading public state from the screen over adding test code to `main`.

### Coordinates

| | |
|---|---|
| Repository | ivy, `https://github.com/alejandrofelipe/neoforge-uitest/releases/download`, pattern `v[revision]/[module]-[revision](-[classifier]).[ext]` |
| Artifact | `dev.alejandrofelipe:neouitest-1.21.1:0.2.0` (sources: classifier `sources`, javadoc: `javadoc`) |

The release jars are plain files on the GitHub Release, so no token, account or third-party repository is
needed.

## Writing scenarios

A scenario is an id, tags, and a list of **steps**. The suite ticks the current step once per client tick until
it is done; steps that finish immediately (actions) run back to back in the same tick. That matters for
screenshots: the checks you add right after `screenshot()` run in the same tick and see exactly the captured
frame, both through `ctx.screenshot()` and in the live render target.

```java
UiTestScenario.builder(ResourceLocation.fromNamespaceAndPath("mymod", "gizmo_tooltip_pt_br"))
    .tags("tooltip", "i18n")
    .language("pt_br")                                    // reload resources, wait for it
    .giveItem(new ItemStack(MyItems.GIZMO.get()))         // server side, waits until the client has it
    .openScreen(() -> new InventoryScreen(Minecraft.getInstance().player))
    .waitForScreen(InventoryScreen.class)
    .run("hover the gizmo", ctx -> ctx.hoverSlot(findGizmoSlot(ctx)))
    .waitForTooltip("Engenhoca")                           // a rendered tooltip with that text
    .screenshot()                                         // uitest-screenshots/mymod/gizmo_tooltip_pt_br.png
    .run("tooltip is translated and inside the window", ctx -> {
      RenderedTooltip tooltip = ctx.tooltip().orElseThrow();
      UiAssertions.check(tooltip.lines().get(0).equals("Engenhoca"), "first line: " + tooltip.lines());
      UiAssertions.assertInside(tooltip.bounds(), ctx.screenBounds(), "tooltip");
    })
    .build();
```

Rules of thumb:

- **Server changes are asynchronous.** `ctx.placeBlock`, `ctx.giveItem`, `ctx.openMenu` and `ctx.runOnServer`
  schedule work on the integrated server. The builder's `placeBlock`, `giveItem` and `waitForScreen` wait for the
  result; with raw context calls, follow them with a `waitUntil`. Exceptions thrown by server work fail the
  scenario.
- **Wait for conditions, not time**, when you can: `waitForScreen`, `waitForTooltip`, `waitUntil(description,
  predicate)`. Use `waitTicks` only for things you cannot observe (animations settling).
- **The mouse starts centered.** Every scenario begins with the game's mouse at the window center, where vanilla
  leaves it, so a slot or widget under it shows its hover state. Move it with `ctx.hover(...)` when that matters.
- **Fail with a message.** Throw from a step (the `UiAssertions` checks throw `UiTestFailure` with what they
  measured); the message lands in the results as `step '<description>': <message>`.
- **Clean up what the suite does not.** After every scenario, pass or fail, the suite runs your `cleanup(...)`
  actions, then closes any screen, restores the window size, and centers the mouse. The world is shared by all
  scenarios of a run, so use separate positions per scenario or clear what you built.
- **Languages switch lazily.** A language switch reloads every mod's resources (about 3 s each), so the suite
  only switches when the language actually changes. A scenario whose first step is `language(code)` starts in
  that language; any other scenario starts in the language the client started with (the suite switches back
  before it if an earlier scenario left another one selected). Consecutive scenarios in the same language share
  one reload, so register them next to each other, or pass `-PuitestGroupByLanguage` to have the suite group
  them (see [Filters](#filters)). The count lands in the results as `languageReloads`.
- **The world** is a fresh superflat world created at every run (no world to commit): the player stands at
  `(0.5, -60, 0.5)` facing south (+Z), ground surface `y = -61`, survival, peaceful, cheats on, noon, no
  daylight or weather cycle, no mob spawning.

## API

All public types are in `dev.alejandrofelipe.neouitest` (javadoc in the `-javadoc.jar`); `...internal` is not API.

### Registration

```java
@SubscribeEvent // a mod bus event: @EventBusSubscriber(modid = ..., value = Dist.CLIENT) routes it there
static void register(RegisterUiTestScenariosEvent event) {
  event.register(scenario);            // or event.registerAll(list)
}
```

Fired once on every mod bus, on the client thread, in the test world right before the suite starts, and only
when the suite is enabled.

### `UiTestScenario.Builder`

| Method | Step |
|---|---|
| `tags(String...)` | tags for `-PuitestTags` (`[a-z0-9_.-]+`) |
| `timeoutTicks(int)` | budget for the main steps (default 1200 = 60 s) |
| `run(String description, Consumer<UiTestContext>)` / `run(Consumer)` | an action |
| `waitTicks(int)` | wait a number of client ticks |
| `waitUntil(String description, Predicate<UiTestContext>)` / `(description, timeoutTicks, predicate)` | wait for a condition (default timeout 200 ticks) |
| `waitForScreen(Class<? extends Screen>)` | wait until a screen of that class is open |
| `waitForTooltip()` / `waitForTooltip(String fragment)` | wait until a frame rendered a (matching) tooltip |
| `placeBlock(BlockPos, BlockState)` | set a block on the server, wait until the client sees it |
| `giveItem(ItemStack)` | give the player an item, wait until the client inventory has it |
| `useBlock(BlockPos)` | right-click a block: opens its real menu |
| `openScreen(Supplier<? extends Screen>)` | open a client-only screen |
| `language(String code)` | switch language (`pt_br`, ...) and wait for the resource reload (none if already selected); as the first step, the language the scenario starts in |
| `resizeWindow(int width, int height)` | resize the window and wait for it |
| `screenshot()` / `screenshot(String name)` | capture the next frame without the progress bar to `uitest-screenshots/<ns>/<path>[-<name>].png` |
| `cleanup(String description, Consumer<UiTestContext>)` | an action that always runs after the main steps |
| `build()` | the scenario |

### `UiTestContext`

```java
Minecraft mc();  ResourceLocation scenarioId();
LocalPlayer player();  MinecraftServer server();  ServerLevel serverLevel();  ServerPlayer serverPlayer();
void runOnServer(Runnable work);  void sendCommand(String command);
void placeBlock(BlockPos pos, BlockState state);  void giveItem(ItemStack stack);  void clearInventory();
void lookAt(BlockPos pos);

Screen screen();  <T extends Screen> T screen(Class<T> type);   // the latter asserts and casts
void openScreen(Screen screen);  void closeScreen();  void useBlock(BlockPos pos);  void openMenu(MenuProvider provider);

Font font();  int guiWidth();  int guiHeight();  UiRect screenBounds();
void hover(double guiX, double guiY);  void hoverSlot(Slot slot);  UiRect slotBounds(Slot slot);  void centerMouse();
Optional<RenderedTooltip> tooltip();  List<RenderedTooltip> tooltips();   // as rendered in the last frame

UiTestImage screenshot();  Path screenshotFile();                       // the last screenshot step's capture
UiTestImage capture(RenderTarget target);                               // any render target, now, alpha kept
String language();
```

`hover` moves the game's mouse (not the OS cursor): screens see it on their next render, which is how slot
highlights and tooltips appear. `RenderedTooltip` has `lines()` (plain text per line), `bounds()` (the drawn
box, border included), `textArea()`, `stack()` and `contains(String)`.

### `UiAssertions`

```java
<T extends Screen> T assertScreen(Screen actual, Class<T> expected);

UiRect textBox(Font font, FormattedText text, int x, int y);
UiRect wrappedTextBox(Font font, FormattedText text, int x, int y, int maxWidth);
void assertTextFits(Font font, FormattedText text, UiRect box);         // one line: width and line height
void assertWrappedTextFits(Font font, FormattedText text, UiRect box);  // wrapped at box width: height
void assertTextFits(Font font, String text, UiRect box);

void assertInside(UiRect inner, UiRect outer, String what);
void assertNoOverlap(UiRect a, UiRect b, String what);
void assertOverlaps(UiRect a, UiRect b, String what);

void assertPixel(UiTestImage image, int guiX, int guiY, int expectedArgb, int tolerance);
void assertAlpha(UiTestImage image, int guiX, int guiY, int min, int max);
void assertRegion(UiTestImage image, UiRect region, IntPredicate test, double minFraction, String what);
void assertNoPixel(UiTestImage image, UiRect region, IntPredicate test, String what);
void check(boolean condition, String message);
```

### Helpers

- `UiRect(x, y, width, height)`: GUI-coordinate rectangle with exclusive right/bottom edges; `intersects`,
  `intersection`, `contains`, `inflate`, `offset`, `fromCorners`, `centerX/Y`.
- `UiTestImage`: ARGB pixels (top row first) plus the GUI scale; `pixel(x, y)` in framebuffer pixels,
  `guiPixel`/`guiAlpha` in GUI coordinates, `count`, `fraction`, `average` over GUI regions.
- `UiColor`: `alpha/red/green/blue`, `argb`, `rgbNear`, `near(color, tolerance)`, `hue(min, max, minSaturation,
  minBrightness)` pixel tests, `hex`.

About alpha: screenshots of the window are written as opaque PNGs (like vanilla's); the in-memory image keeps
the render target's raw alpha. The main render target's alpha is whatever blending left there, so alpha checks
are most useful on a render target of your own, read with `ctx.capture(target)` (see the example's
`render_target_alpha` scenario).

## Filters

| Gradle property | System property | Effect |
|---|---|---|
| `-PuitestOnly=furnace,book_` | `neouitest.only` | keep scenarios whose full id (`ns:path`) contains one of the substrings |
| `-PuitestTags=gui,tooltip` | `neouitest.tags` | keep scenarios having one of the tags |
| `-PuitestTags=!slow` | `neouitest.tags` | drop scenarios having the tag (combine: `gui,!slow`) |
| | `neouitest.suiteTimeoutSeconds` | whole-suite timeout, default 900 |
| `-PuitestGroupByLanguage` | `neouitest.groupByLanguage=true` | run order grouped by the language each scenario starts in: the initial language first, then the others in order of first appearance, registration order kept within each group |

Grouping is off by default because it changes the run order; turn it on when your scenarios do not depend on
each other's order. Registering each screen in English and then in Portuguese costs two reloads per
Portuguese scenario in registration order and a single reload grouped.

Both filters apply together. The library's own self-checks carry the tag `neouitest-self`; skip them with
`-PuitestTags=!neouitest-self`. A filter matching nothing makes the run fail (an empty run proves nothing).

```sh
./gradlew runClientUiTest -PuitestOnly=tooltip
./gradlew runClientUiTest "-PuitestTags=screen,!layout"
```

## Results

Everything lands in the run's working directory, `run/clientUiTest/`:

```text
run/clientUiTest/
  uitest-results.json
  uitest-screenshots/
    neouitest/progress_hidden.png
    mymod/furnace.png
    mymod/gizmo_screen-button_tooltip.png
  uitest-screenshots-previous/      <- the run before, for comparison
  logs/latest.log
```

```json
{
  "format": 1,
  "minecraft": "1.21.1",
  "startedAt": "2026-12-05T12:00:00Z",
  "finishedAt": "2026-12-05T12:01:10Z",
  "filter": { "only": "", "tags": "" },
  "total": 2,
  "passed": 1,
  "failed": 1,
  "languageReloads": 0,
  "scenarios": [
    { "id": "mymod:furnace", "tags": ["gui"], "status": "ok", "ticks": 31,
      "screenshots": ["uitest-screenshots/mymod/furnace.png"] },
    { "id": "mymod:gizmo_screen", "tags": ["screen"], "status": "fail",
      "message": "step 'layout': title: [96,85 142x9] is not inside [96,85 120x94]", "ticks": 12, "screenshots": [] }
  ]
}
```

Problems of the suite itself (a startup error, the suite timeout, duplicate ids, nothing to run) appear as
failed entries with the id `neouitest:suite`. `languageReloads` counts the resource reloads language switches
took (since 0.2.0). The log has one line per scenario (`uitest: [n/N] id`, then `ok`
or `FAILED: message`).

## How a run works

1. `-Dneouitest.enabled=true` makes the library register a client tick listener at client setup; without it the
   mod does nothing at all.
2. The suite isolates OS input, closes the first-launch accessibility screen if shown, deletes the previous
   test world and creates a fresh superflat one from the title screen.
3. In the world it sets noon and clear weather, puts the player at the start position, waits 3 seconds, then
   fires `RegisterUiTestScenariosEvent`, adds its self-checks, applies the filters and rotates the screenshot
   directories.
4. Each scenario runs its steps (after switching back to the initial language when it does not pick its own),
   then its cleanup and the suite's reset. A progress bar on the left edge and the
   window title (`uitest n/N - id`) show where it is; the bar is hidden for every capture.
5. It selects the initial language again (no reload: the client is stopping), writes `uitest-results.json`,
   restores OS input and stops the client. Gradle's `verifyClientUiTest` reads
   the report.

A full run of the example (10 scenarios, 2 language reloads) takes about 10 seconds in the game and under a minute from a warm Gradle
build to the result (game start and world creation included). The very first build of a project also sets up
Minecraft through NeoGradle, which takes several minutes once.

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `verifyClientUiTest`: no `uitest-results.json` | The client crashed or never reached the suite. Read `run/clientUiTest/logs/latest.log` (and `crash-reports/`). |
| `neouitest:suite`: suite timeout | The window was minimized, the session locked, or the GPU unavailable, so no frames rendered; or the scenarios are slow (raise `-Dneouitest.suiteTimeoutSeconds`). The message says if a held modifier key paused the run. |
| `neouitest:suite`: no scenario to run | Your listener did not run: check `@EventBusSubscriber(modid = ..., value = Dist.CLIENT)` (older 21.1 builds whose FML does not yet infer the bus from `IModBusEvent` also need `bus = EventBusSubscriber.Bus.MOD`), and that the run includes the `uitest` source set. Or the filters matched nothing. |
| A step times out `waiting until X is open` | The menu did not open: wrong position, the block is not there yet (use the builder's `placeBlock`, which waits), or the chunk is not loaded (stay near spawn). |
| Tooltip waits time out | The mouse is not over the element: compute coordinates from the screen (`getGuiLeft()`, widget `getX()`), and note `hover` uses GUI coordinates. A carried item hides slot tooltips. |
| Pixel checks fail by a few units | Blending and GUI scale: use a tolerance, sample away from edges and text, or prefer `assertRegion` with a fraction. |
| The run pauses | Shift, Ctrl or Alt is held over the window (logged once per hold). |
| `step '...': ... IllegalStateException: no screenshot taken yet` | `ctx.screenshot()` before any `screenshot()` step in that scenario. |

## Limitations

- Needs a GPU and a visible window (see [Requirements](#requirements)); there is no headless mode.
- Singleplayer only (the integrated server); multiplayer and dedicated servers are out of scope.
- One shared world per run; scenarios are not isolated from each other's world changes.
- Screenshots are not compared against baselines; write explicit checks (pixels, regions, rectangles), and use
  `uitest-screenshots-previous/` to eyeball changes.
- Text measurement uses `Font#width` and `Font#split`, which is what vanilla widgets use; custom text renderers
  must be measured with their own logic.
- Minecraft 1.21.1 only for now; a 26.x line will be a separate artifact (`neouitest-26.x`, see CONTRIBUTING).

## License

[MIT](LICENSE). Parts are derived from the UI test harness of the NeoForge port of SlimeKnights' Mantle
(MIT, Copyright (c) 2022 SlimeKnights); see the LICENSE for both notices.

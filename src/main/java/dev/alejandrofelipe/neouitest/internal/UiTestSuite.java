/*
 * SPDX-License-Identifier: MIT
 * Derived from the uitest harness of the NeoForge port of SlimeKnights' Mantle (MIT, Copyright (c) 2022 SlimeKnights).
 */
package dev.alejandrofelipe.neouitest.internal;

import com.mojang.logging.LogUtils;
import dev.alejandrofelipe.neouitest.RegisterUiTestScenariosEvent;
import dev.alejandrofelipe.neouitest.UiTest;
import dev.alejandrofelipe.neouitest.UiTestContext;
import dev.alejandrofelipe.neouitest.UiTestScenario;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModLoader;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Client-tick state machine driving the suite: gets into a fresh test world, collects the scenarios
 * ({@link RegisterUiTestScenariosEvent} plus the self-checks), filters them, runs each one's steps, writes
 * {@code uitest-results.json} and stops the client. Armed only with {@code -Dneouitest.enabled=true}.
 */
public final class UiTestSuite {
  private static final Logger LOG = LogUtils.getLogger();

  private enum Phase { WAIT_WORLD, WARMUP, RUNNING, FINISH }

  /** Ticks in the world before the first scenario (chunk loading, the player settling at the start position) */
  static final int WORLD_WARMUP_TICKS = 60;
  /** Where the player stands when the suite starts */
  static final double START_X = 0.5, START_Y = -60, START_Z = 0.5;

  private final Minecraft mc;
  private final TestWorld world = new TestWorld();
  private final String only = System.getProperty(UiTest.ONLY, "");
  private final String tags = System.getProperty(UiTest.TAGS, "");
  private final int suiteTimeoutTicks = Integer.getInteger(UiTest.SUITE_TIMEOUT, UiTest.DEFAULT_SUITE_TIMEOUT_SECONDS) * 20;
  private final boolean groupByLanguage = Boolean.getBoolean(UiTest.GROUP_BY_LANGUAGE);
  private final UiTestResults results;
  private Phase phase = Phase.WAIT_WORLD;
  private boolean finished = false;
  private int suiteTicks = 0;
  private int warmupTicks = 0;
  /** Ticks of the current modifier key hold, and of all holds, see {@link #trackModifier} */
  private int heldTicks = 0;
  private int modifierTicks = 0;
  private List<UiTestScenario> scenarios = List.of();
  private int index = 0;
  private Path screenshotDir;
  private String initialLanguage;
  private int initialWidth, initialHeight;
  private ScenarioRun run;
  private ScenarioSession session;
  private UiTestContext ctx;

  private UiTestSuite(Minecraft mc) {
    this.mc = mc;
    this.results = new UiTestResults(SharedConstants.getCurrentVersion().getName(), Instant.now(), only, tags);
  }

  /** Arms the suite; called once from client setup when it is enabled. */
  public static void init() {
    Minecraft mc = Minecraft.getInstance();
    UiTestSuite suite = new UiTestSuite(mc);
    NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, suite::onClientTick);
    // OS mouse and keyboard input can't reach the game while the suite runs, restored in finish()
    UiTestInput.isolate(mc);
    UiTestProgress.init();
    TooltipRecorder.init();
    LOG.info("uitest: suite armed (only='{}', tags='{}', suite timeout {} s); scenarios are collected in the test world",
      suite.only, suite.tags, suite.suiteTimeoutTicks / 20);
  }

  private void onClientTick(ClientTickEvent.Post event) {
    if (finished) {
      return; // the client is stopping; ignore the catch-up ticks the dying frame still delivers
    }
    // keep captures clean: drop toasts (the movement tutorial, advancements) and chat feedback (the scenarios' commands) every tick,
    // not only before a capture, since a toast rendered on the previous frame would still be in the render target
    if (mc.level != null) {
      mc.getToasts().clear();
      if (mc.gui != null) {
        mc.gui.getChat().clearMessages(false);
      }
    }
    suiteTicks++;
    if (phase != Phase.FINISH && suiteTicks > suiteTimeoutTicks) {
      if (phase == Phase.RUNNING && run != null) {
        record(scenarios.get(index), false, "interrupted by the suite timeout");
      }
      results.addSuiteFailure(suiteTimeoutMessage(suiteTimeoutTicks / 20, modifierTicks));
      phase = Phase.FINISH;
    }
    try {
      switch (phase) {
        case WAIT_WORLD -> {
          if (world.tick(mc)) {
            prepareWorld();
            warmupTicks = 0;
            phase = Phase.WARMUP;
          }
        }
        case WARMUP -> {
          if (mc.level == null || mc.player == null) {
            phase = Phase.WAIT_WORLD;
          } else if (++warmupTicks >= WORLD_WARMUP_TICKS && mc.screen == null) {
            start();
          }
        }
        case RUNNING -> runTick();
        case FINISH -> finish();
      }
    } catch (Throwable t) {
      LOG.error("uitest: the suite failed in phase {}", phase, t);
      results.addSuiteFailure("suite error in phase " + phase + ": " + ScenarioRun.describe(t));
      phase = Phase.FINISH;
    }
  }

  /** Noon, clear weather, the player at the start position facing south */
  private void prepareWorld() {
    mc.getTutorial().setStep(TutorialSteps.NONE);
    var server = mc.getSingleplayerServer();
    var uuid = mc.player.getUUID();
    if (server != null) {
      server.execute(() -> {
        ServerLevel level = server.overworld();
        level.setDayTime(6000);
        level.setWeatherParameters(6000, 0, false, false);
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        if (player != null) {
          player.teleportTo(level, START_X, START_Y, START_Z, 0, 0);
        }
      });
    }
  }

  private void start() {
    var window = mc.getWindow();
    initialLanguage = mc.getLanguageManager().getSelected();
    initialWidth = window.getScreenWidth();
    initialHeight = window.getScreenHeight();

    List<UiTestScenario> all = new ArrayList<>(UiTestSelfChecks.scenarios());
    ModLoader.postEvent(new RegisterUiTestScenariosEvent(all::add));
    Set<String> seen = new HashSet<>();
    List<UiTestScenario> unique = new ArrayList<>();
    for (UiTestScenario scenario : all) {
      if (seen.add(scenario.id().toString())) {
        unique.add(scenario);
      } else {
        results.addSuiteFailure("duplicate scenario id " + scenario.id() + "; only the first one registered runs");
      }
    }
    ScenarioFilter filter = ScenarioFilter.parse(only, tags);
    scenarios = unique.stream().filter(s -> filter.test(s.id().toString(), s.tags())).toList();
    if (!filter.isEmpty()) {
      LOG.info("uitest: filtered to {} of {} scenario(s) (only='{}', tags='{}')", scenarios.size(), unique.size(), only, tags);
    }
    if (groupByLanguage) {
      scenarios = groupByLanguage(scenarios, initialLanguage);
      LOG.info("uitest: scenarios grouped by the language they start in ({} first)", initialLanguage);
    }
    if (scenarios.isEmpty()) {
      results.addSuiteFailure("no scenario to run (" + unique.size() + " registered, only='" + only + "', tags='" + tags + "')");
    }
    screenshotDir = ScreenshotDirs.rotate(mc.gameDirectory.toPath());
    LOG.info("uitest: running {} scenario(s); screenshots in {}", scenarios.size(), screenshotDir);
    phase = Phase.RUNNING;
    index = 0;
    startScenario();
  }

  private void startScenario() {
    if (index >= scenarios.size()) {
      phase = Phase.FINISH;
      return;
    }
    UiTestScenario scenario = scenarios.get(index);
    LOG.info("uitest: [{}/{}] {}", index + 1, scenarios.size(), scenario.id());
    UiTestProgress.update(index, scenarios.size(), scenario.id().toString());
    UiTestProgress.setHidden(false);
    TooltipRecorder.clear();
    session = new ScenarioSession(scenario.id(), screenshotDir);
    ctx = new UiTestContext(mc, session);
    ctx.centerMouse();
    List<Step> steps = new ArrayList<>();
    if (scenario.startLanguage().isEmpty()) {
      // the language a previous scenario switched to stays until a scenario needs another one; this one runs in the initial
      // language (no reload when it is still selected)
      steps.add(Steps.language(initialLanguage));
    }
    steps.addAll(scenario.steps());
    List<Step> cleanup = new ArrayList<>(scenario.cleanup());
    cleanup.addAll(resetSteps());
    run = new ScenarioRun(steps, cleanup, scenario.timeoutTicks());
  }

  /**
   * Stable grouping by the language each scenario starts in: the initial language first, then the others in order of first
   * appearance, registration order kept within each group.
   *
   * @param scenarios       scenarios in registration order
   * @param initialLanguage the language the client started in
   * @return the scenarios in run order
   */
  static List<UiTestScenario> groupByLanguage(List<UiTestScenario> scenarios, String initialLanguage) {
    Map<String, List<UiTestScenario>> groups = new LinkedHashMap<>();
    groups.put(initialLanguage, new ArrayList<>());
    for (UiTestScenario scenario : scenarios) {
      groups.computeIfAbsent(scenario.startLanguage().orElse(initialLanguage), k -> new ArrayList<>()).add(scenario);
    }
    return groups.values().stream().flatMap(List::stream).toList();
  }

  /** What the suite restores after every scenario (the language is restored lazily, see {@link #startScenario}) */
  private List<Step> resetSteps() {
    return List.of(
      Steps.action("close the screen", UiTestContext::closeScreen),
      Steps.resizeWindow(initialWidth, initialHeight),
      Steps.action("center the mouse", c -> {
        c.centerMouse();
        UiTestProgress.setHidden(false);
      }));
  }

  private void runTick() {
    // Shift, Ctrl and Alt are polled from the GLFW key state (Screen#hasShiftDown...), out of reach of the input isolation: while one
    // is held over the window the scenario clock stops, so no step runs with it (the suite timeout still runs)
    boolean held = Screen.hasShiftDown() || Screen.hasControlDown() || Screen.hasAltDown();
    trackModifier(held);
    if (held) {
      UiTestProgress.setHidden(false);
      return;
    }
    Throwable serverFailure = session.takeServerFailure();
    if (serverFailure != null) {
      run.fail("server task: " + ScenarioRun.describe(serverFailure));
    }
    if (run.tick(ctx)) {
      record(scenarios.get(index), !run.failed(), run.message());
      index++;
      startScenario();
    }
  }

  private void record(UiTestScenario scenario, boolean ok, String message) {
    if (ok) {
      LOG.info("uitest: {} ok ({} tick(s))", scenario.id(), run.ticks());
    } else {
      LOG.error("uitest: {} FAILED: {}", scenario.id(), message);
    }
    results.add(new UiTestResults.Entry(scenario.id().toString(), scenario.tags(), ok, message, run.ticks(), session.screenshots()));
  }

  /** Logs a modifier key hold once when it starts and once when it ends, and counts the held ticks for the suite timeout */
  private void trackModifier(boolean held) {
    if (held) {
      if (heldTicks == 0) {
        LOG.warn("uitest: Shift, Ctrl or Alt is held over the window; {} waits until it is released", scenarios.get(index).id());
      }
      heldTicks++;
      modifierTicks++;
    } else if (heldTicks > 0) {
      LOG.info("uitest: modifier key released after {} tick(s)", heldTicks);
      heldTicks = 0;
    }
  }

  /**
   * @param seconds       the suite timeout
   * @param modifierTicks ticks a modifier key held the scenarios back
   * @return the suite entry's message for a suite timeout
   */
  static String suiteTimeoutMessage(int seconds, int modifierTicks) {
    return "suite timeout after " + seconds + " s"
      + (modifierTicks > 0 ? " (Shift, Ctrl or Alt was held over the window for " + modifierTicks + " tick(s), pausing the scenarios)" : "");
  }

  private void finish() {
    Path file = mc.gameDirectory.toPath().resolve(UiTestResults.FILE);
    // the last scenarios may have left another language selected: select the initial one again, without a resource reload
    // since the client stops right away
    if (initialLanguage != null && !initialLanguage.equals(mc.getLanguageManager().getSelected())) {
      Steps.selectLanguage(mc, initialLanguage);
    }
    results.setLanguageReloads(Steps.languageReloads());
    LOG.info("uitest: {} resource reload(s) for language switches", Steps.languageReloads());
    try {
      results.write(file, Instant.now());
      long failed = results.entries().stream().filter(e -> !e.ok()).count();
      LOG.info("uitest: done, {} passed, {} failed; results in {}", results.entries().size() - failed, failed, file);
    } catch (Exception e) {
      LOG.error("uitest: failed to write the results to {}", file, e);
    }
    // every way out of the suite (done, timeouts, errors) ends here
    UiTestInput.restore(mc);
    UiTestProgress.stop(mc);
    finished = true;
    mc.stop();
  }
}

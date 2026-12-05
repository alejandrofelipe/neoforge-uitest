package dev.alejandrofelipe.neouitest.internal;

import dev.alejandrofelipe.neouitest.UiTestContext;
import dev.alejandrofelipe.neouitest.UiTestFailure;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The step engine, with steps that do not touch the context (null here). */
class ScenarioRunTest {
  private final List<String> log = new ArrayList<>();

  private Step action(String name) {
    return action(name, ctx -> {});
  }

  private Step action(String name, Consumer<UiTestContext> body) {
    return Steps.action(name, ctx -> {
      log.add(name);
      body.accept(ctx);
    });
  }

  /** Ticks until done, at most {@code max} ticks; returns the ticks taken */
  private static int runToEnd(ScenarioRun run, int max) {
    for (int i = 1; i <= max; i++) {
      if (run.tick(null)) {
        return i;
      }
    }
    throw new AssertionError("run not done after " + max + " ticks");
  }

  @Test
  void actionsChainWithinOneTickAndWaitsSplitTicks() {
    ScenarioRun run = new ScenarioRun(List.of(action("a"), action("b"), Steps.waitTicks(3), action("c")), List.of(action("cleanup")), 100);
    assertFalse(run.tick(null));
    assertEquals(List.of("a", "b"), log);
    assertFalse(run.tick(null));
    assertFalse(run.tick(null));
    assertTrue(run.tick(null), "wait 3 ends on the 4th tick, then c and the cleanup chain");
    assertEquals(List.of("a", "b", "c", "cleanup"), log);
    assertFalse(run.failed());
    assertEquals("", run.message());
    assertEquals(4, run.ticks());
  }

  @Test
  void aFailingStepSkipsTheRestButRunsTheCleanup() {
    ScenarioRun run = new ScenarioRun(
      List.of(action("a"), action("boom", ctx -> { throw new UiTestFailure("pixel is red"); }), action("never")),
      List.of(action("cleanup")), 100);
    assertEquals(1, runToEnd(run, 10));
    assertEquals(List.of("a", "boom", "cleanup"), log);
    assertTrue(run.failed());
    assertEquals("step 'boom': pixel is red", run.message());
  }

  @Test
  void otherThrowablesKeepTheirClassName() {
    ScenarioRun run = new ScenarioRun(List.of(action("npe", ctx -> { throw new IllegalStateException("no screen"); })), List.of(), 100);
    runToEnd(run, 10);
    assertEquals("step 'npe': java.lang.IllegalStateException: no screen", run.message());
  }

  @Test
  void waitUntilTimesOutWithItsDescription() {
    ScenarioRun run = new ScenarioRun(List.of(Steps.waitUntil("the furnace opens", 5, ctx -> false)), List.of(action("cleanup")), 100);
    int ticks = runToEnd(run, 20);
    assertEquals(6, ticks);
    assertTrue(run.message().contains("waiting until the furnace opens"), run.message());
    assertEquals(List.of("cleanup"), log);
  }

  @Test
  void theScenarioTimeoutNamesTheStep() {
    ScenarioRun run = new ScenarioRun(List.of(Steps.waitUntil("forever", 0, ctx -> false)), List.of(action("cleanup")), 10);
    assertEquals(10, runToEnd(run, 50));
    assertEquals("timeout after 10 tick(s) in step 'wait until forever'", run.message());
    assertEquals(List.of("cleanup"), log);
  }

  @Test
  void cleanupFailuresAreRecordedAndTheRestStillRuns() {
    ScenarioRun run = new ScenarioRun(List.of(action("a")),
      List.of(action("c1", ctx -> { throw new UiTestFailure("restore failed"); }), action("c2")), 100);
    runToEnd(run, 10);
    assertEquals(List.of("a", "c1", "c2"), log);
    assertTrue(run.failed());
    assertEquals("cleanup 'c1': restore failed", run.message());
  }

  @Test
  void bothFailuresAreReported() {
    ScenarioRun run = new ScenarioRun(List.of(action("a", ctx -> { throw new UiTestFailure("main"); })),
      List.of(action("c", ctx -> { throw new UiTestFailure("cleanup"); })), 100);
    runToEnd(run, 10);
    assertEquals("step 'a': main; cleanup 'c': cleanup", run.message());
  }

  @Test
  void aStuckCleanupIsAbandoned() {
    ScenarioRun run = new ScenarioRun(List.of(action("a")), List.of(Steps.waitUntil("never", 0, ctx -> false)), 100);
    // the cleanup starts within the first tick, so it is abandoned on the tick after its budget
    assertEquals(ScenarioRun.CLEANUP_TIMEOUT_TICKS + 1, runToEnd(run, ScenarioRun.CLEANUP_TIMEOUT_TICKS + 5));
    assertTrue(run.message().startsWith("cleanup timeout"), run.message());
  }

  @Test
  void externalFailureMovesToTheCleanup() {
    ScenarioRun run = new ScenarioRun(List.of(Steps.waitTicks(50), action("never")), List.of(action("cleanup")), 100);
    assertFalse(run.tick(null));
    run.fail("server task: boom");
    assertTrue(run.tick(null));
    assertEquals(List.of("cleanup"), log);
    assertEquals("server task: boom", run.message());
  }

  @Test
  void doneRunsStayDone() {
    ScenarioRun run = new ScenarioRun(List.of(action("a")), List.of(), 100);
    assertTrue(run.tick(null));
    assertTrue(run.isDone());
    assertTrue(run.tick(null));
    assertEquals(List.of("a"), log);
  }
}

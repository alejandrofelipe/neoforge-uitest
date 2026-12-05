// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import dev.alejandrofelipe.neouitest.UiTestContext;
import dev.alejandrofelipe.neouitest.UiTestFailure;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Runs the steps of one scenario: the main steps until one fails or the scenario times out, then always the cleanup steps
 * (the scenario's own, then the suite's resets). A failing cleanup step is recorded and skipped, the rest still run.
 */
public final class ScenarioRun {
  /** Ticks the cleanup steps may take in all before they are abandoned. */
  static final int CLEANUP_TIMEOUT_TICKS = 20 * 20;

  private enum Stage { MAIN, CLEANUP, DONE }

  private final Deque<Step> main;
  private final Deque<Step> cleanup;
  private final int timeoutTicks;
  private Stage stage = Stage.MAIN;
  private int stepTicks = 0;
  private int ticks = 0;
  private int cleanupTicks = 0;
  private String failure = null;
  private final StringBuilder cleanupFailures = new StringBuilder();

  /**
   * @param main         the main steps
   * @param cleanup      the steps that always run afterwards
   * @param timeoutTicks ticks the main steps may take
   */
  public ScenarioRun(List<Step> main, List<Step> cleanup, int timeoutTicks) {
    this.main = new ArrayDeque<>(main);
    this.cleanup = new ArrayDeque<>(cleanup);
    this.timeoutTicks = timeoutTicks;
  }

  /**
   * Advances by one client tick.
   *
   * @param ctx the scenario's context
   * @return whether the run is done
   */
  public boolean tick(UiTestContext ctx) {
    if (stage == Stage.DONE) {
      return true;
    }
    if (stage == Stage.MAIN) {
      ticks++;
    } else {
      cleanupTicks++;
    }
    while (true) {
      Deque<Step> queue = stage == Stage.MAIN ? main : cleanup;
      Step step = queue.peek();
      if (step == null) {
        if (stage == Stage.MAIN) {
          enterCleanup();
          continue;
        }
        stage = Stage.DONE;
        return true;
      }
      boolean done;
      try {
        done = step.tick(ctx, stepTicks);
      } catch (Throwable t) {
        queue.poll();
        stepTicks = 0;
        if (stage == Stage.MAIN) {
          failure = "step '" + step.description() + "': " + describe(t);
          enterCleanup();
        } else {
          appendCleanupFailure("cleanup '" + step.description() + "': " + describe(t));
        }
        continue;
      }
      if (done) {
        queue.poll();
        stepTicks = 0;
        continue;
      }
      stepTicks++;
      if (stage == Stage.MAIN && ticks >= timeoutTicks) {
        failure = "timeout after " + ticks + " tick(s) in step '" + step.description() + "'";
        enterCleanup();
        continue;
      } else if (stage == Stage.CLEANUP && cleanupTicks >= CLEANUP_TIMEOUT_TICKS) {
        appendCleanupFailure("cleanup timeout in step '" + step.description() + "'");
        stage = Stage.DONE;
        return true;
      }
      return false;
    }
  }

  /**
   * Fails the run from outside its steps (a server task threw): during the main steps it moves on to the cleanup, later the
   * message is only recorded.
   *
   * @param message what went wrong
   */
  public void fail(String message) {
    if (stage == Stage.MAIN) {
      failure = message;
      enterCleanup();
    } else if (stage == Stage.CLEANUP) {
      appendCleanupFailure(message);
    }
  }

  private void enterCleanup() {
    stage = Stage.CLEANUP;
    stepTicks = 0;
  }

  private void appendCleanupFailure(String message) {
    if (!cleanupFailures.isEmpty()) {
      cleanupFailures.append("; ");
    }
    cleanupFailures.append(message);
  }

  /** @return whether the run is done */
  public boolean isDone() {
    return stage == Stage.DONE;
  }

  /** @return whether a main step, the timeout or a cleanup step failed */
  public boolean failed() {
    return failure != null || !cleanupFailures.isEmpty();
  }

  /** @return the failure message, empty when it passed */
  public String message() {
    if (failure == null) {
      return cleanupFailures.toString();
    }
    return cleanupFailures.isEmpty() ? failure : failure + "; " + cleanupFailures;
  }

  /** @return ticks the main steps took */
  public int ticks() {
    return ticks;
  }

  /**
   * @param t a throwable
   * @return its message, prefixed with the class name unless it is a {@link UiTestFailure}
   */
  static String describe(Throwable t) {
    if (t instanceof UiTestFailure) {
      return t.getMessage();
    }
    return t.getMessage() == null ? t.getClass().getName() : t.getClass().getName() + ": " + t.getMessage();
  }
}

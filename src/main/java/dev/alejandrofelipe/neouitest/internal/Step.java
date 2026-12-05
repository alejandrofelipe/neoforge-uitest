// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import dev.alejandrofelipe.neouitest.UiTestContext;

/**
 * One step of a scenario, ticked once per client tick until it reports done. Steps that finish right away chain within the
 * same tick, so the steps after a screenshot still see the captured frame in the render target.
 */
public interface Step {
  /** @return a short description, used in timeout and failure messages */
  String description();

  /**
   * @param ctx   the scenario's context
   * @param ticks client ticks since this step started, 0 on the first call
   * @return whether the step is done
   * @throws Exception to fail the scenario
   */
  boolean tick(UiTestContext ctx, int ticks) throws Exception;
}

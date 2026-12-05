// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

/**
 * Thrown by {@link UiAssertions} when a check fails. Any throwable from a step fails the scenario; this one only makes the
 * intent explicit and keeps the message free of an exception class name in the results.
 */
public class UiTestFailure extends AssertionError {
  /**
   * @param message what went wrong, written to the results
   */
  public UiTestFailure(String message) {
    super(message);
  }
}

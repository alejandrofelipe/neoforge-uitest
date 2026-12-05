package dev.alejandrofelipe.neouitest.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure helpers of the suite (the suite itself runs in a client: see example/ and runClientUiTest). */
class UiTestSuiteTest {
  @Test
  void suiteTimeoutNamesTheModifierHold() {
    assertEquals("suite timeout after 900 s", UiTestSuite.suiteTimeoutMessage(900, 0));
    String held = UiTestSuite.suiteTimeoutMessage(60, 4321);
    assertTrue(held.startsWith("suite timeout after 60 s"), held);
    assertTrue(held.contains("Shift, Ctrl or Alt") && held.contains("4321 tick(s)"), held);
  }
}

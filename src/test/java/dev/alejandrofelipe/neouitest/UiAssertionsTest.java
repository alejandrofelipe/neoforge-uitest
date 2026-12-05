package dev.alejandrofelipe.neouitest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rectangle and pixel checks (text checks need a real font, they run in the client: see example/). */
class UiAssertionsTest {
  @Test
  void inside() {
    UiRect outer = new UiRect(0, 0, 100, 100);
    assertDoesNotThrow(() -> UiAssertions.assertInside(new UiRect(10, 10, 90, 90), outer, "box"));
    UiTestFailure failure = assertThrows(UiTestFailure.class, () -> UiAssertions.assertInside(new UiRect(10, 10, 91, 10), outer, "box"));
    assertTrue(failure.getMessage().startsWith("box: "), failure.getMessage());
  }

  @Test
  void overlap() {
    UiRect a = new UiRect(0, 0, 10, 10);
    assertDoesNotThrow(() -> UiAssertions.assertNoOverlap(a, new UiRect(10, 0, 10, 10), "neighbors"));
    UiTestFailure failure = assertThrows(UiTestFailure.class, () -> UiAssertions.assertNoOverlap(a, new UiRect(8, 8, 10, 10), "neighbors"));
    assertTrue(failure.getMessage().contains("[8,8 2x2]"), failure.getMessage());
    assertDoesNotThrow(() -> UiAssertions.assertOverlaps(a, new UiRect(8, 8, 10, 10), "hover"));
    assertThrows(UiTestFailure.class, () -> UiAssertions.assertOverlaps(a, new UiRect(10, 10, 1, 1), "hover"));
  }

  @Test
  void pixelsAndAlpha() {
    UiTestImage image = new UiTestImage(2, 1, new int[] {0x40102030, 0xFFFFFFFF}, 1);
    assertDoesNotThrow(() -> UiAssertions.assertPixel(image, 0, 0, 0xFF112131, 1));
    UiTestFailure failure = assertThrows(UiTestFailure.class, () -> UiAssertions.assertPixel(image, 1, 0, 0xFF000000, 10));
    assertTrue(failure.getMessage().contains("#FFFFFFFF"), failure.getMessage());
    assertDoesNotThrow(() -> UiAssertions.assertAlpha(image, 0, 0, 0x30, 0x50));
    assertThrows(UiTestFailure.class, () -> UiAssertions.assertAlpha(image, 0, 0, 0x80, 0xFF));
  }

  @Test
  void regions() {
    UiTestImage image = new UiTestImage(4, 1, new int[] {0xFFFF0000, 0xFFFF0000, 0xFFFF0000, 0xFF0000FF}, 1);
    UiRect all = new UiRect(0, 0, 4, 1);
    assertDoesNotThrow(() -> UiAssertions.assertRegion(image, all, UiColor.near(0xFFFF0000, 0), 0.75, "red"));
    assertThrows(UiTestFailure.class, () -> UiAssertions.assertRegion(image, all, UiColor.near(0xFFFF0000, 0), 0.8, "red"));
    assertDoesNotThrow(() -> UiAssertions.assertNoPixel(image, new UiRect(0, 0, 3, 1), UiColor.near(0xFF0000FF, 0), "no blue"));
    assertThrows(UiTestFailure.class, () -> UiAssertions.assertNoPixel(image, all, UiColor.near(0xFF0000FF, 0), "no blue"));
  }

  @Test
  void check() {
    assertDoesNotThrow(() -> UiAssertions.check(true, "never"));
    assertThrows(UiTestFailure.class, () -> UiAssertions.check(false, "always"));
  }
}

package dev.alejandrofelipe.neouitest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiRectTest {
  @Test
  void edgesAreExclusive() {
    UiRect a = new UiRect(0, 0, 10, 10);
    assertEquals(10, a.right());
    assertEquals(10, a.bottom());
    assertTrue(a.contains(9.99, 9.99));
    assertFalse(a.contains(10, 5));
    assertFalse(a.contains(5, 10));
  }

  @Test
  void touchingRectanglesDoNotIntersect() {
    UiRect a = new UiRect(0, 0, 10, 10);
    assertFalse(a.intersects(new UiRect(10, 0, 5, 5)));
    assertFalse(a.intersects(new UiRect(0, 10, 5, 5)));
    assertTrue(a.intersects(new UiRect(9, 9, 5, 5)));
  }

  @Test
  void emptyRectanglesNeverIntersect() {
    assertFalse(new UiRect(2, 2, 0, 5).intersects(new UiRect(0, 0, 10, 10)));
    assertFalse(new UiRect(0, 0, 10, 10).intersects(new UiRect(2, 2, 5, 0)));
  }

  @Test
  void intersectionIsTheSharedArea() {
    assertEquals(new UiRect(5, 6, 5, 4), new UiRect(0, 0, 10, 10).intersection(new UiRect(5, 6, 20, 20)));
    assertTrue(new UiRect(0, 0, 10, 10).intersection(new UiRect(20, 20, 5, 5)).isEmpty());
  }

  @Test
  void containsAllowsCoincidentEdges() {
    UiRect outer = new UiRect(0, 0, 100, 50);
    assertTrue(outer.contains(outer));
    assertTrue(outer.contains(new UiRect(90, 40, 10, 10)));
    assertFalse(outer.contains(new UiRect(91, 40, 10, 10)));
    assertFalse(outer.contains(new UiRect(-1, 0, 10, 10)));
  }

  @Test
  void fromCornersNormalizes() {
    assertEquals(new UiRect(2, 3, 8, 7), UiRect.fromCorners(10, 10, 2, 3));
  }

  @Test
  void inflateAndOffset() {
    assertEquals(new UiRect(-4, -4, 18, 18), new UiRect(0, 0, 10, 10).inflate(4));
    assertEquals(new UiRect(5, 5, 0, 0), new UiRect(0, 0, 10, 10).inflate(-5));
    assertEquals(new UiRect(3, 3, 0, 0), new UiRect(0, 0, 4, 4).inflate(-3));
    assertEquals(new UiRect(13, 7, 4, 4), new UiRect(10, 10, 4, 4).offset(3, -3));
  }

  @Test
  void centers() {
    assertEquals(5.0, new UiRect(0, 0, 10, 4).centerX());
    assertEquals(3.0, new UiRect(0, 1, 10, 4).centerY());
  }

  @Test
  void negativeSizeIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> new UiRect(0, 0, -1, 5));
  }
}

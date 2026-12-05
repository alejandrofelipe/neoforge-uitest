package dev.alejandrofelipe.neouitest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenderedTooltipTest {
  private static final UiRect BOX = new UiRect(0, 0, 10, 10);

  @Test
  void containsIgnoresWrapping() {
    // widget tooltips wrap at 170 GUI px: the phrase spans two lines
    RenderedTooltip tooltip = new RenderedTooltip(List.of("Aligns the gizmo with the world", "grid"), BOX, BOX, null);
    assertTrue(tooltip.contains("world grid"));
    assertTrue(tooltip.contains("Aligns"));
    assertFalse(tooltip.contains("worldgrid"));
    assertEquals("Aligns the gizmo with the world\ngrid", tooltip.text());
  }

  @Test
  void linesAreCopied() {
    var lines = new java.util.ArrayList<>(List.of("a"));
    RenderedTooltip tooltip = new RenderedTooltip(lines, BOX, BOX, null);
    lines.add("b");
    assertEquals(List.of("a"), tooltip.lines());
  }
}

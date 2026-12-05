package dev.alejandrofelipe.neouitest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiColorTest {
  @Test
  void channels() {
    int c = 0x80FF2010;
    assertEquals(0x80, UiColor.alpha(c));
    assertEquals(0xFF, UiColor.red(c));
    assertEquals(0x20, UiColor.green(c));
    assertEquals(0x10, UiColor.blue(c));
    assertEquals(c, UiColor.argb(0x80, 0xFF, 0x20, 0x10));
  }

  @Test
  void abgrSwapsRedAndBlue() {
    // NativeImage#getPixelRGBA returns 0xAABBGGRR
    assertEquals(0xFF3060A0, UiColor.fromAbgr(0xFFA06030));
    assertEquals(0x00000000, UiColor.fromAbgr(0x00000000));
    assertEquals(0x7F112233, UiColor.fromAbgr(0x7F332211));
  }

  @Test
  void rgbNearIgnoresAlpha() {
    assertTrue(UiColor.rgbNear(0x00102030, 0xFF102030, 0));
    assertTrue(UiColor.rgbNear(0xFF142030, 0xFF102030, 4));
    assertFalse(UiColor.rgbNear(0xFF152030, 0xFF102030, 4));
    assertTrue(UiColor.near(0xFF102030, 2).test(0xFF112131));
  }

  @Test
  void hueRanges() {
    var green = UiColor.hue(90, 150, 0.5f, 100);
    assertTrue(green.test(0xFF20E020));
    assertFalse(green.test(0xFFE02020), "red");
    assertFalse(green.test(0xFF808080), "grey has no saturation");
    assertFalse(green.test(0xFF003000), "too dark");
    assertTrue(UiColor.hue(350, 360, 0.5f, 100).test(0xFFFF0010), "hue wraps to the top of the range");
  }

  @Test
  void hex() {
    assertEquals("#FF3060A0", UiColor.hex(0xFF3060A0));
    assertEquals("#00000001", UiColor.hex(1));
  }
}

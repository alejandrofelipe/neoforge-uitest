package dev.alejandrofelipe.neouitest;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UiTestImageTest {
  /** 8x4 pixels at GUI scale 2 (a 4x2 GUI): left half red, right half blue with half alpha */
  private static UiTestImage image() {
    int[] pixels = new int[8 * 4];
    for (int y = 0; y < 4; y++) {
      for (int x = 0; x < 8; x++) {
        pixels[y * 8 + x] = x < 4 ? 0xFFFF0000 : 0x800000FF;
      }
    }
    return new UiTestImage(8, 4, pixels, 2);
  }

  @Test
  void guiPixelsSampleTheCenterOfTheGuiPixel() {
    UiTestImage image = image();
    assertEquals(0xFFFF0000, image.guiPixel(0, 0));
    assertEquals(0xFFFF0000, image.guiPixel(1, 1));
    assertEquals(0x800000FF, image.guiPixel(2, 0));
    assertEquals(0x80, image.guiAlpha(3, 1));
    assertEquals(new UiRect(0, 0, 4, 2), image.guiBounds());
  }

  @Test
  void regionsMapToFramebufferPixels() {
    UiTestImage image = image();
    assertEquals(new UiRect(2, 0, 4, 4), image.toPixels(new UiRect(1, 0, 2, 2)));
    assertEquals(new UiRect(6, 2, 2, 2), image.toPixels(new UiRect(3, 1, 10, 10)), "clamped to the image");
  }

  @Test
  void countFractionAndAverage() {
    UiTestImage image = image();
    UiRect all = image.guiBounds();
    assertEquals(16, image.count(all, c -> UiColor.red(c) == 0xFF));
    assertEquals(0.5, image.fraction(all, c -> UiColor.blue(c) == 0xFF));
    assertEquals(UiColor.argb(0xBF, 0x7F, 0, 0x7F), image.average(all));
  }

  @Test
  void emptyRegionsAreRejected() {
    UiTestImage image = image();
    assertThrows(IllegalArgumentException.class, () -> image.count(new UiRect(10, 10, 5, 5), c -> true));
    assertThrows(IllegalArgumentException.class, () -> image.count(new UiRect(1, 1, 0, 1), c -> true));
  }

  @Test
  void pixelsAreCopied() {
    int[] pixels = new int[4];
    UiTestImage image = new UiTestImage(2, 2, pixels, 1);
    pixels[0] = 42;
    assertEquals(0, image.pixel(0, 0));
    int[] copy = image.pixels();
    copy[0] = 7;
    assertEquals(0, image.pixel(0, 0));
    assertEquals(4, Arrays.stream(image.pixels()).count());
  }

  @Test
  void badInputIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> new UiTestImage(2, 2, new int[3], 1));
    assertThrows(IllegalArgumentException.class, () -> new UiTestImage(2, 2, new int[4], 0));
    assertThrows(IndexOutOfBoundsException.class, () -> image().pixel(8, 0));
  }
}

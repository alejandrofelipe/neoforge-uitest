// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

import java.util.Arrays;
import java.util.function.IntPredicate;

/**
 * An immutable copy of a captured frame: {@code 0xAARRGGBB} pixels, top row first, plus the GUI scale it was rendered at, so
 * tests can sample it in GUI coordinates (the ones screens draw in) as well as in framebuffer pixels.
 * <p>
 * Alpha is the raw alpha of the captured render target. The main render target's alpha is whatever the frame's blending left
 * there (the PNG written for a screenshot is always opaque); alpha checks are most meaningful on a mod's own render target,
 * captured with {@link UiTestContext#capture(com.mojang.blaze3d.pipeline.RenderTarget)}.
 */
public final class UiTestImage {
  private final int width;
  private final int height;
  private final int[] pixels;
  private final double guiScale;

  /**
   * @param width    width in pixels
   * @param height   height in pixels
   * @param pixels   {@code width * height} ARGB pixels, top row first; copied
   * @param guiScale framebuffer pixels per GUI pixel
   */
  public UiTestImage(int width, int height, int[] pixels, double guiScale) {
    if (width <= 0 || height <= 0 || pixels.length != width * height) {
      throw new IllegalArgumentException("bad image " + width + "x" + height + " with " + pixels.length + " pixels");
    }
    if (!(guiScale > 0)) {
      throw new IllegalArgumentException("bad GUI scale " + guiScale);
    }
    this.width = width;
    this.height = height;
    this.pixels = pixels.clone();
    this.guiScale = guiScale;
  }

  /** @return width in pixels */
  public int width() {
    return width;
  }

  /** @return height in pixels */
  public int height() {
    return height;
  }

  /** @return framebuffer pixels per GUI pixel */
  public double guiScale() {
    return guiScale;
  }

  /** @return the whole image in GUI coordinates */
  public UiRect guiBounds() {
    return new UiRect(0, 0, (int) Math.floor(width / guiScale), (int) Math.floor(height / guiScale));
  }

  /**
   * @param x pixel column
   * @param y pixel row, 0 at the top
   * @return the ARGB pixel
   * @throws IndexOutOfBoundsException outside the image
   */
  public int pixel(int x, int y) {
    if (x < 0 || y < 0 || x >= width || y >= height) {
      throw new IndexOutOfBoundsException("pixel " + x + "," + y + " outside " + width + "x" + height);
    }
    return pixels[y * width + x];
  }

  /**
   * Samples the framebuffer pixel at the center of a GUI pixel.
   *
   * @param guiX GUI x
   * @param guiY GUI y
   * @return the ARGB pixel
   */
  public int guiPixel(int guiX, int guiY) {
    return pixel(toPixel(guiX + 0.5, width), toPixel(guiY + 0.5, height));
  }

  /**
   * @param guiX GUI x
   * @param guiY GUI y
   * @return the alpha of {@link #guiPixel}, 0-255
   */
  public int guiAlpha(int guiX, int guiY) {
    return UiColor.alpha(guiPixel(guiX, guiY));
  }

  /**
   * @param region a GUI rectangle
   * @return the framebuffer pixels it covers, clamped to the image
   */
  public UiRect toPixels(UiRect region) {
    int x0 = clamp((int) Math.round(region.x() * guiScale), width);
    int y0 = clamp((int) Math.round(region.y() * guiScale), height);
    int x1 = clamp((int) Math.round(region.right() * guiScale), width);
    int y1 = clamp((int) Math.round(region.bottom() * guiScale), height);
    return UiRect.fromCorners(x0, y0, Math.max(x0, x1), Math.max(y0, y1));
  }

  /**
   * Counts the pixels of a GUI region passing a test.
   *
   * @param region a GUI rectangle
   * @param test   the pixel test, on ARGB pixels
   * @return how many of its pixels pass
   * @throws IllegalArgumentException when the region covers no pixel, which would make a "none match" check pass trivially
   */
  public int count(UiRect region, IntPredicate test) {
    UiRect px = requirePixels(region);
    int matching = 0;
    for (int y = px.y(); y < px.bottom(); y++) {
      for (int x = px.x(); x < px.right(); x++) {
        if (test.test(pixels[y * width + x])) {
          matching++;
        }
      }
    }
    return matching;
  }

  /**
   * @param region a GUI rectangle
   * @param test   the pixel test, on ARGB pixels
   * @return the share of its pixels passing, 0-1
   */
  public double fraction(UiRect region, IntPredicate test) {
    UiRect px = requirePixels(region);
    return count(region, test) / (double) (px.width() * px.height());
  }

  /**
   * @param region a GUI rectangle
   * @return the average color of its pixels, alpha included
   */
  public int average(UiRect region) {
    UiRect px = requirePixels(region);
    long a = 0, r = 0, g = 0, b = 0;
    for (int y = px.y(); y < px.bottom(); y++) {
      for (int x = px.x(); x < px.right(); x++) {
        int c = pixels[y * width + x];
        a += UiColor.alpha(c);
        r += UiColor.red(c);
        g += UiColor.green(c);
        b += UiColor.blue(c);
      }
    }
    long n = (long) px.width() * px.height();
    return UiColor.argb((int) (a / n), (int) (r / n), (int) (g / n), (int) (b / n));
  }

  /** @return a copy of all pixels, top row first */
  public int[] pixels() {
    return pixels.clone();
  }

  private UiRect requirePixels(UiRect region) {
    UiRect px = toPixels(region);
    if (px.isEmpty()) {
      throw new IllegalArgumentException("GUI region " + region + " covers no pixel of a " + width + "x" + height + " frame");
    }
    return px;
  }

  private int toPixel(double gui, int size) {
    return clamp((int) Math.floor(gui * guiScale), size - 1);
  }

  private static int clamp(int value, int max) {
    return Math.max(0, Math.min(max, value));
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof UiTestImage other && width == other.width && height == other.height
      && guiScale == other.guiScale && Arrays.equals(pixels, other.pixels);
  }

  @Override
  public int hashCode() {
    return 31 * (31 * width + height) + Arrays.hashCode(pixels);
  }

  @Override
  public String toString() {
    return "UiTestImage[" + width + "x" + height + " @" + guiScale + "x]";
  }
}

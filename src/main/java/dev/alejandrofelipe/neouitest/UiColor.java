// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

import java.util.function.IntPredicate;

/**
 * Helpers for packed {@code 0xAARRGGBB} colors, the format {@link UiTestImage} returns pixels in.
 */
public final class UiColor {
  private UiColor() {}

  /** @param argb a color @return its alpha, 0-255 */
  public static int alpha(int argb) {
    return argb >>> 24;
  }

  /** @param argb a color @return its red channel, 0-255 */
  public static int red(int argb) {
    return (argb >> 16) & 0xFF;
  }

  /** @param argb a color @return its green channel, 0-255 */
  public static int green(int argb) {
    return (argb >> 8) & 0xFF;
  }

  /** @param argb a color @return its blue channel, 0-255 */
  public static int blue(int argb) {
    return argb & 0xFF;
  }

  /**
   * @param a alpha
   * @param r red
   * @param g green
   * @param b blue
   * @return the packed color
   */
  public static int argb(int a, int r, int g, int b) {
    return (a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | (b & 0xFF);
  }

  /**
   * Converts the {@code 0xAABBGGRR} layout of Minecraft's {@code NativeImage#getPixelRGBA} to {@code 0xAARRGGBB}.
   *
   * @param abgr a color in ABGR layout
   * @return the same color in ARGB layout
   */
  public static int fromAbgr(int abgr) {
    return (abgr & 0xFF00FF00) | (abgr & 0xFF) << 16 | (abgr >> 16) & 0xFF;
  }

  /**
   * Compares the red, green and blue channels, ignoring alpha.
   *
   * @param actual    a color
   * @param expected  the color it should be
   * @param tolerance largest difference allowed per channel
   * @return whether every color channel is within the tolerance
   */
  public static boolean rgbNear(int actual, int expected, int tolerance) {
    return Math.abs(red(actual) - red(expected)) <= tolerance
      && Math.abs(green(actual) - green(expected)) <= tolerance
      && Math.abs(blue(actual) - blue(expected)) <= tolerance;
  }

  /**
   * @param expected  the color to match
   * @param tolerance largest difference allowed per channel
   * @return a pixel test for {@link #rgbNear}
   */
  public static IntPredicate near(int expected, int tolerance) {
    return color -> rgbNear(color, expected, tolerance);
  }

  /**
   * A pixel test for a hue range that is bright and saturated enough, so greys and dark pixels fail.
   *
   * @param minHue        minimum hue in degrees, 0-360
   * @param maxHue        maximum hue in degrees, 0-360
   * @param minSaturation minimum saturation {@code (max - min) / max}, 0-1
   * @param minBrightness minimum value of the brightest channel, 0-255
   * @return the test
   */
  public static IntPredicate hue(float minHue, float maxHue, float minSaturation, int minBrightness) {
    return color -> {
      int r = red(color), g = green(color), b = blue(color);
      int max = Math.max(r, Math.max(g, b));
      int min = Math.min(r, Math.min(g, b));
      if (max < minBrightness || max == 0 || max - min < minSaturation * max) {
        return false;
      }
      float hue = hueOf(r, g, b, max, min);
      return hue >= minHue && hue <= maxHue;
    };
  }

  private static float hueOf(int r, int g, int b, int max, int min) {
    float delta = max - min;
    if (delta == 0) {
      return 0;
    }
    float hue;
    if (max == r) {
      hue = (g - b) / delta;
    } else if (max == g) {
      hue = 2 + (b - r) / delta;
    } else {
      hue = 4 + (r - g) / delta;
    }
    hue *= 60;
    return hue < 0 ? hue + 360 : hue;
  }

  /**
   * @param argb a color
   * @return {@code #AARRGGBB}
   */
  public static String hex(int argb) {
    return String.format("#%08X", argb);
  }
}

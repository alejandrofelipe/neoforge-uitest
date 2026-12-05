// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import org.jetbrains.annotations.Nullable;

import java.util.function.IntPredicate;

/**
 * Checks for UI scenarios. Each throws a {@link UiTestFailure} naming what was measured, which fails the scenario with that
 * message in {@code uitest-results.json}.
 * <p>
 * Text checks measure with a real {@link Font} (usually {@link UiTestContext#font()}), so they see the glyph widths of the
 * language and resource packs actually loaded.
 */
public final class UiAssertions {
  private UiAssertions() {}

  /* Screens */

  /**
   * @param actual   the open screen, may be null
   * @param expected the class it should be an instance of
   * @param <T>      the screen type
   * @return the screen, cast
   * @throws UiTestFailure when no screen or another kind of screen is open
   */
  public static <T extends Screen> T assertScreen(@Nullable Screen actual, Class<T> expected) {
    if (!expected.isInstance(actual)) {
      throw new UiTestFailure("expected an open " + expected.getSimpleName() + ", found "
                              + (actual == null ? "no screen" : actual.getClass().getName()));
    }
    return expected.cast(actual);
  }

  /* Text boxes, measured with the real font */

  /**
   * @param font the font to measure with
   * @param text the text
   * @param x    left edge of the drawn text
   * @param y    top edge of the drawn text
   * @return the box one line of {@code text} covers when drawn at {@code x, y}
   */
  public static UiRect textBox(Font font, FormattedText text, int x, int y) {
    return new UiRect(x, y, font.width(text), font.lineHeight);
  }

  /**
   * @param font     the font to measure with
   * @param text     the text
   * @param x        left edge of the drawn text
   * @param y        top edge of the drawn text
   * @param maxWidth wrap width, as {@code Font#split} wraps
   * @return the box the wrapped text covers
   */
  public static UiRect wrappedTextBox(Font font, FormattedText text, int x, int y, int maxWidth) {
    var lines = font.split(text, maxWidth);
    int width = 0;
    for (var line : lines) {
      width = Math.max(width, font.width(line));
    }
    return new UiRect(x, y, width, lines.size() * font.lineHeight);
  }

  /**
   * Checks one line of text fits a box: its width is at most the box width and the line height at most the box height.
   *
   * @param font the font to measure with
   * @param text the text
   * @param box  the space it is drawn in
   * @throws UiTestFailure when it overflows
   */
  public static void assertTextFits(Font font, FormattedText text, UiRect box) {
    int width = font.width(text);
    if (width > box.width() || font.lineHeight > box.height()) {
      throw new UiTestFailure("text '" + text.getString() + "' is " + width + "x" + font.lineHeight
                              + " GUI px, which overflows its " + box.width() + "x" + box.height() + " box " + box);
    }
  }

  /**
   * Checks text wrapped at the box width fits the box height.
   *
   * @param font the font to measure with
   * @param text the text
   * @param box  the space it is drawn in
   * @throws UiTestFailure when the wrapped lines are taller than the box
   */
  public static void assertWrappedTextFits(Font font, FormattedText text, UiRect box) {
    int lines = font.split(text, box.width()).size();
    int height = lines * font.lineHeight;
    if (height > box.height()) {
      throw new UiTestFailure("text '" + text.getString() + "' wraps to " + lines + " line(s), " + height
                              + " GUI px tall, which overflows its box " + box);
    }
  }

  /**
   * Shorthand for {@link #assertTextFits(Font, FormattedText, UiRect)} with a literal.
   *
   * @param font the font to measure with
   * @param text the text
   * @param box  the space it is drawn in
   */
  public static void assertTextFits(Font font, String text, UiRect box) {
    assertTextFits(font, Component.literal(text), box);
  }

  /* Rectangles */

  /**
   * @param inner what should be inside
   * @param outer the bounds
   * @param what  a short description for the failure message
   * @throws UiTestFailure when {@code inner} sticks out of {@code outer}
   */
  public static void assertInside(UiRect inner, UiRect outer, String what) {
    if (!outer.contains(inner)) {
      throw new UiTestFailure(what + ": " + inner + " is not inside " + outer);
    }
  }

  /**
   * @param a    a rectangle
   * @param b    another
   * @param what a short description for the failure message
   * @throws UiTestFailure when they share any area
   */
  public static void assertNoOverlap(UiRect a, UiRect b, String what) {
    if (a.intersects(b)) {
      throw new UiTestFailure(what + ": " + a + " and " + b + " overlap in " + a.intersection(b));
    }
  }

  /**
   * @param a    a rectangle
   * @param b    another
   * @param what a short description for the failure message
   * @throws UiTestFailure when they share no area
   */
  public static void assertOverlaps(UiRect a, UiRect b, String what) {
    if (!a.intersects(b)) {
      throw new UiTestFailure(what + ": " + a + " and " + b + " do not overlap");
    }
  }

  /* Pixels */

  /**
   * @param image     a captured frame
   * @param guiX      GUI x
   * @param guiY      GUI y
   * @param expected  expected ARGB color; alpha is ignored
   * @param tolerance largest difference allowed per color channel
   * @throws UiTestFailure when the sampled pixel is another color
   */
  public static void assertPixel(UiTestImage image, int guiX, int guiY, int expected, int tolerance) {
    int actual = image.guiPixel(guiX, guiY);
    if (!UiColor.rgbNear(actual, expected, tolerance)) {
      throw new UiTestFailure("pixel at GUI " + guiX + "," + guiY + " is " + UiColor.hex(actual) + ", expected "
                              + UiColor.hex(expected) + " +/-" + tolerance);
    }
  }

  /**
   * @param image a captured frame
   * @param guiX  GUI x
   * @param guiY  GUI y
   * @param min   smallest alpha allowed, 0-255
   * @param max   largest alpha allowed, 0-255
   * @throws UiTestFailure when the sampled alpha is outside the range
   */
  public static void assertAlpha(UiTestImage image, int guiX, int guiY, int min, int max) {
    int alpha = image.guiAlpha(guiX, guiY);
    if (alpha < min || alpha > max) {
      throw new UiTestFailure("alpha at GUI " + guiX + "," + guiY + " is " + alpha + ", expected " + min + ".." + max);
    }
  }

  /**
   * @param image       a captured frame
   * @param region      a GUI rectangle
   * @param test        the pixel test, on ARGB pixels
   * @param minFraction smallest share of the region's pixels that must pass, 0-1
   * @param what        a short description for the failure message
   * @throws UiTestFailure when fewer pixels pass
   */
  public static void assertRegion(UiTestImage image, UiRect region, IntPredicate test, double minFraction, String what) {
    double fraction = image.fraction(region, test);
    if (fraction < minFraction) {
      throw new UiTestFailure(what + ": " + Math.round(fraction * 1000) / 10.0 + "% of GUI region " + region
                              + " matches, expected at least " + Math.round(minFraction * 1000) / 10.0
                              + "% (average " + UiColor.hex(image.average(region)) + ")");
    }
  }

  /**
   * @param image  a captured frame
   * @param region a GUI rectangle
   * @param test   the pixel test, on ARGB pixels
   * @param what   a short description for the failure message
   * @throws UiTestFailure when any pixel passes
   */
  public static void assertNoPixel(UiTestImage image, UiRect region, IntPredicate test, String what) {
    int count = image.count(region, test);
    if (count > 0) {
      throw new UiTestFailure(what + ": " + count + " pixel(s) of GUI region " + region + " match, expected none");
    }
  }

  /**
   * @param condition what must hold
   * @param message   the failure message
   * @throws UiTestFailure when the condition is false
   */
  public static void check(boolean condition, String message) {
    if (!condition) {
      throw new UiTestFailure(message);
    }
  }
}

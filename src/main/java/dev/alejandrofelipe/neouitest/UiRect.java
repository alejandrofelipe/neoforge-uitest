// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

/**
 * An axis-aligned rectangle in GUI coordinates (the scaled coordinates screens draw in), {@code x}/{@code y} being the
 * top left corner. The right and bottom edges are exclusive, so two rectangles that only touch do not intersect.
 *
 * @param x      left edge
 * @param y      top edge
 * @param width  width, never negative
 * @param height height, never negative
 */
public record UiRect(int x, int y, int width, int height) {
  /**
   * @throws IllegalArgumentException on a negative size
   */
  public UiRect {
    if (width < 0 || height < 0) {
      throw new IllegalArgumentException("negative size " + width + "x" + height);
    }
  }

  /**
   * @param x0 left edge
   * @param y0 top edge
   * @param x1 right edge, exclusive
   * @param y1 bottom edge, exclusive
   * @return the rectangle spanning the two corners
   */
  public static UiRect fromCorners(int x0, int y0, int x1, int y1) {
    return new UiRect(Math.min(x0, x1), Math.min(y0, y1), Math.abs(x1 - x0), Math.abs(y1 - y0));
  }

  /** @return the right edge, exclusive */
  public int right() {
    return x + width;
  }

  /** @return the bottom edge, exclusive */
  public int bottom() {
    return y + height;
  }

  /** @return whether the rectangle has no area */
  public boolean isEmpty() {
    return width == 0 || height == 0;
  }

  /**
   * @param other another rectangle
   * @return whether the two rectangles share some area (touching edges do not count)
   */
  public boolean intersects(UiRect other) {
    return !isEmpty() && !other.isEmpty()
      && x < other.right() && other.x < right()
      && y < other.bottom() && other.y < bottom();
  }

  /**
   * @param other another rectangle
   * @return the shared area, empty (at this rectangle's origin) when they do not intersect
   */
  public UiRect intersection(UiRect other) {
    if (!intersects(other)) {
      return new UiRect(x, y, 0, 0);
    }
    return fromCorners(Math.max(x, other.x), Math.max(y, other.y), Math.min(right(), other.right()), Math.min(bottom(), other.bottom()));
  }

  /**
   * @param other another rectangle
   * @return whether {@code other} lies entirely within this rectangle (edges may coincide)
   */
  public boolean contains(UiRect other) {
    return other.x >= x && other.y >= y && other.right() <= right() && other.bottom() <= bottom();
  }

  /**
   * @param px x coordinate
   * @param py y coordinate
   * @return whether the point lies inside (right and bottom edges excluded)
   */
  public boolean contains(double px, double py) {
    return px >= x && px < right() && py >= y && py < bottom();
  }

  /**
   * @param amount pixels to grow on every side, negative to shrink
   * @return the grown rectangle, clamped to an empty one when shrunk past its size
   */
  public UiRect inflate(int amount) {
    return new UiRect(x - amount, y - amount, Math.max(0, width + 2 * amount), Math.max(0, height + 2 * amount));
  }

  /**
   * @param dx horizontal offset
   * @param dy vertical offset
   * @return the moved rectangle
   */
  public UiRect offset(int dx, int dy) {
    return new UiRect(x + dx, y + dy, width, height);
  }

  /** @return the horizontal center */
  public double centerX() {
    return x + width / 2.0;
  }

  /** @return the vertical center */
  public double centerY() {
    return y + height / 2.0;
  }

  @Override
  public String toString() {
    return "[" + x + "," + y + " " + width + "x" + height + "]";
  }
}

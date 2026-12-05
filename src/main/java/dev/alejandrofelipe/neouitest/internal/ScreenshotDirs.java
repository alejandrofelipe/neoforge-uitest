// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Screenshot directory layout: {@code <game dir>/uitest-screenshots/<namespace>/<path>[-<name>].png}, the previous run's
 * directory kept as {@code uitest-screenshots-previous}.
 */
public final class ScreenshotDirs {
  /** Directory name, under the game directory. */
  public static final String DIR = "uitest-screenshots";
  /** The previous run's directory name. */
  public static final String PREVIOUS = DIR + "-previous";

  private ScreenshotDirs() {}

  /**
   * Moves last run's screenshots to {@link #PREVIOUS}, dropping the ones before, and creates an empty directory.
   *
   * @param gameDir the game directory
   * @return the fresh screenshot directory
   */
  public static Path rotate(Path gameDir) {
    Path current = gameDir.resolve(DIR);
    Path previous = gameDir.resolve(PREVIOUS);
    try {
      deleteRecursively(previous);
      if (Files.exists(current)) {
        Files.move(current, previous);
      }
      return Files.createDirectories(current);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot rotate " + current, e);
    }
  }

  /**
   * @param namespace scenario id namespace
   * @param path      scenario id path; slashes become subdirectories
   * @param name      screenshot name, empty for the scenario's main screenshot
   * @return the PNG path relative to the screenshot directory
   */
  public static String fileName(String namespace, String path, String name) {
    if (!name.isEmpty() && !name.matches("[a-z0-9_.-]+")) {
      throw new IllegalArgumentException("screenshot name '" + name + "' must match [a-z0-9_.-]+");
    }
    return namespace + "/" + path + (name.isEmpty() ? "" : "-" + name) + ".png";
  }

  /**
   * @param dir a directory, may be missing
   * @throws IOException on failure
   */
  static void deleteRecursively(Path dir) throws IOException {
    if (!Files.exists(dir)) {
      return;
    }
    try (Stream<Path> walk = Files.walk(dir)) {
      for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(p);
      }
    }
  }
}

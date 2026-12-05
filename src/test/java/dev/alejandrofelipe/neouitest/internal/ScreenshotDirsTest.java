package dev.alejandrofelipe.neouitest.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScreenshotDirsTest {
  @TempDir
  Path game;

  @Test
  void firstRunCreatesAnEmptyDirectory() {
    Path dir = ScreenshotDirs.rotate(game);
    assertEquals(game.resolve("uitest-screenshots"), dir);
    assertTrue(Files.isDirectory(dir));
    assertFalse(Files.exists(game.resolve("uitest-screenshots-previous")));
  }

  @Test
  void theLastRunMovesToPreviousAndTheOneBeforeIsDropped() throws IOException {
    Path dir = ScreenshotDirs.rotate(game);
    Files.createDirectories(dir.resolve("mymod"));
    Files.writeString(dir.resolve("mymod/first.png"), "1");
    dir = ScreenshotDirs.rotate(game);
    Files.createDirectories(dir.resolve("mymod"));
    Files.writeString(dir.resolve("mymod/second.png"), "2");
    dir = ScreenshotDirs.rotate(game);

    Path previous = game.resolve("uitest-screenshots-previous");
    assertTrue(Files.exists(previous.resolve("mymod/second.png")));
    assertFalse(Files.exists(previous.resolve("mymod/first.png")));
    try (var files = Files.list(dir)) {
      assertEquals(0, files.count());
    }
  }

  @Test
  void fileNames() {
    assertEquals("mymod/furnace.png", ScreenshotDirs.fileName("mymod", "furnace", ""));
    assertEquals("mymod/gui/furnace-lit.png", ScreenshotDirs.fileName("mymod", "gui/furnace", "lit"));
    assertThrows(IllegalArgumentException.class, () -> ScreenshotDirs.fileName("mymod", "x", "Bad Name"));
  }
}

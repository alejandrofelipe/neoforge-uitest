// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import dev.alejandrofelipe.neouitest.UiTestImage;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Per-scenario state behind a {@link dev.alejandrofelipe.neouitest.UiTestContext}: where screenshots go and the last one taken. */
public final class ScenarioSession {
  private final ResourceLocation id;
  private final Path screenshotDir;
  private final List<String> screenshots = new ArrayList<>();
  @Nullable
  private UiTestImage lastScreenshot;
  @Nullable
  private Path lastScreenshotFile;

  /**
   * @param id            the scenario id
   * @param screenshotDir the run's screenshot directory
   */
  public ScenarioSession(ResourceLocation id, Path screenshotDir) {
    this.id = id;
    this.screenshotDir = screenshotDir;
  }

  /** @return the scenario id */
  public ResourceLocation id() {
    return id;
  }

  /**
   * @param name the screenshot name, empty for the scenario's main screenshot
   * @return the PNG file it is written to
   */
  public Path screenshotFile(String name) {
    return screenshotDir.resolve(ScreenshotDirs.fileName(id.getNamespace(), id.getPath(), name));
  }

  void recordScreenshot(Path file, UiTestImage image) {
    lastScreenshot = image;
    lastScreenshotFile = file;
    screenshots.add(screenshotDir.getParent().relativize(file).toString().replace('\\', '/'));
  }

  /** @return the last screenshot, if any */
  @Nullable
  public UiTestImage lastScreenshot() {
    return lastScreenshot;
  }

  /** @return the PNG of the last screenshot, if any */
  @Nullable
  public Path lastScreenshotFile() {
    return lastScreenshotFile;
  }

  private volatile Throwable serverFailure;

  /**
   * Records a throwable from work scheduled on the server thread; the suite fails the scenario with it on the next client tick.
   *
   * @param failure what the server task threw
   */
  public void serverFailed(Throwable failure) {
    if (serverFailure == null) {
      serverFailure = failure;
    }
  }

  /** @return the recorded server task failure, cleared, or null */
  @Nullable
  Throwable takeServerFailure() {
    Throwable failure = serverFailure;
    serverFailure = null;
    return failure;
  }

  /** @return the screenshots written so far, relative to the game directory */
  public List<String> screenshots() {
    return List.copyOf(screenshots);
  }
}

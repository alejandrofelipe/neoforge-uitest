// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import com.mojang.logging.LogUtils;
import dev.alejandrofelipe.neouitest.UiTestContext;
import dev.alejandrofelipe.neouitest.UiTestFailure;
import dev.alejandrofelipe.neouitest.UiTestImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.LanguageManager;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The step kinds behind {@link dev.alejandrofelipe.neouitest.UiTestScenario.Builder}. */
public final class Steps {
  private static final Logger LOG = LogUtils.getLogger();
  /** Ticks a screenshot waits for a frame rendered without the progress bar before it captures anyway (and fails) */
  static final int CLEAN_FRAME_TICKS = 40;
  /** Ticks a window resize may take before the scenario goes on with whatever size the OS allowed */
  static final int RESIZE_TICKS = 40;
  /** Resource reloads started by language steps, reported in the results; touched on the client thread only */
  private static int languageReloads = 0;

  private Steps() {}

  /**
   * @param description what it does
   * @param action      the action
   * @return a step running the action once
   */
  public static Step action(String description, Consumer<UiTestContext> action) {
    return new Step() {
      @Override
      public String description() {
        return description;
      }

      @Override
      public boolean tick(UiTestContext ctx, int ticks) {
        action.accept(ctx);
        return true;
      }
    };
  }

  /**
   * @param count client ticks to wait
   * @return a step waiting that long
   */
  public static Step waitTicks(int count) {
    if (count < 0) {
      throw new IllegalArgumentException("negative wait " + count);
    }
    return new Step() {
      @Override
      public String description() {
        return "wait " + count + " tick(s)";
      }

      @Override
      public boolean tick(UiTestContext ctx, int ticks) {
        return ticks >= count;
      }
    };
  }

  /**
   * @param description  what is awaited, for the timeout message
   * @param timeoutTicks ticks before it fails, 0 to rely on the scenario timeout
   * @param condition    the condition, tested once per tick
   * @return a step waiting until the condition holds
   */
  public static Step waitUntil(String description, int timeoutTicks, Predicate<UiTestContext> condition) {
    return new Step() {
      @Override
      public String description() {
        return "wait until " + description;
      }

      @Override
      public boolean tick(UiTestContext ctx, int ticks) {
        if (condition.test(ctx)) {
          return true;
        }
        if (timeoutTicks > 0 && ticks >= timeoutTicks) {
          throw new UiTestFailure("timed out after " + ticks + " tick(s) waiting until " + description);
        }
        return false;
      }
    };
  }

  /**
   * @param name screenshot name, empty for the scenario's main screenshot
   * @return a step capturing the next frame rendered without the progress bar
   */
  public static Step screenshot(String name) {
    ScreenshotDirs.fileName("x", "x", name); // validates the name when the scenario is built
    return new Step() {
      private long startFrame;

      @Override
      public String description() {
        return name.isEmpty() ? "screenshot" : "screenshot " + name;
      }

      @Override
      public boolean tick(UiTestContext ctx, int ticks) throws Exception {
        if (ticks == 0) {
          startFrame = UiTestProgress.frames();
        }
        UiTestProgress.setHidden(true); // again every tick: a held modifier key shows the bar meanwhile
        if (!UiTestProgress.cleanFrameSince(startFrame) && ticks < CLEAN_FRAME_TICKS) {
          return false;
        }
        UiTestProgress.checkCapture();
        ScenarioSession session = ctx.session();
        Path file = session.screenshotFile(name);
        UiTestImage image = Capture.read(ctx.mc(), ctx.mc().getMainRenderTarget(), file);
        session.recordScreenshot(file, image);
        UiTestProgress.setHidden(false);
        return true;
      }
    };
  }

  /**
   * @param code language code such as {@code pt_br}
   * @return a step switching the game language and waiting for the resource reload
   */
  public static Step language(String code) {
    return new Step() {
      private CompletableFuture<Void> reload;

      @Override
      public String description() {
        return "language " + code;
      }

      @Override
      public boolean tick(UiTestContext ctx, int ticks) {
        Minecraft mc = ctx.mc();
        if (ticks == 0) {
          reload = switchLanguage(mc, code);
        }
        if (reload == null) {
          return true;
        }
        if (reload.isCompletedExceptionally()) {
          throw new IllegalStateException("resource reload for language " + code + " failed");
        }
        return reload.isDone() && mc.getOverlay() == null;
      }
    };
  }

  /**
   * Selects a language and starts the resource reload, without saving the options file.
   *
   * @return the reload, or null when the language was already selected
   */
  static CompletableFuture<Void> switchLanguage(Minecraft mc, String code) {
    LanguageManager languages = mc.getLanguageManager();
    if (code.equals(languages.getSelected())) {
      return null;
    }
    if (languages.getLanguage(code) == null) {
      throw new UiTestFailure("unknown language '" + code + "'");
    }
    LOG.info("uitest: switching the language to {}", code);
    selectLanguage(mc, code);
    languageReloads++;
    return mc.reloadResourcePacks();
  }

  /** Selects a language without reloading resources (the client is stopping), so no later options save keeps the test's one. */
  static void selectLanguage(Minecraft mc, String code) {
    mc.getLanguageManager().setSelected(code);
    mc.options.languageCode = code;
  }

  /** @return resource reloads the language steps started so far */
  static int languageReloads() {
    return languageReloads;
  }

  /**
   * @param width  window width in screen pixels
   * @param height window height in screen pixels
   * @return a step resizing the window and waiting for the resize
   */
  public static Step resizeWindow(int width, int height) {
    return new Step() {
      @Override
      public String description() {
        return "resize window to " + width + "x" + height;
      }

      @Override
      public boolean tick(UiTestContext ctx, int ticks) {
        var window = ctx.mc().getWindow();
        if (window.getScreenWidth() == width && window.getScreenHeight() == height) {
          return true;
        }
        if (ticks == 0) {
          window.setWindowed(width, height);
        }
        if (ticks >= RESIZE_TICKS) {
          LOG.warn("uitest: asked for a {}x{} window, the OS gave {}x{}; going on", width, height, window.getScreenWidth(), window.getScreenHeight());
          return true;
        }
        return false;
      }
    };
  }
}

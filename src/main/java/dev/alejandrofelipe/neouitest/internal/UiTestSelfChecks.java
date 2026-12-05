/*
 * SPDX-License-Identifier: MIT
 * Derived from the uitest harness of the NeoForge port of SlimeKnights' Mantle (MIT, Copyright (c) 2022 SlimeKnights).
 */
package dev.alejandrofelipe.neouitest.internal;

import com.mojang.blaze3d.platform.NativeImage;
import dev.alejandrofelipe.neouitest.NeoUiTest;
import dev.alejandrofelipe.neouitest.UiColor;
import dev.alejandrofelipe.neouitest.UiRect;
import dev.alejandrofelipe.neouitest.UiTest;
import dev.alejandrofelipe.neouitest.UiTestContext;
import dev.alejandrofelipe.neouitest.UiTestFailure;
import dev.alejandrofelipe.neouitest.UiTestImage;
import dev.alejandrofelipe.neouitest.UiTestScenario;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCharModsCallback;
import org.lwjgl.glfw.GLFWCursorPosCallback;
import org.lwjgl.glfw.GLFWKeyCallback;
import org.lwjgl.glfw.GLFWMouseButtonCallback;
import org.lwjgl.glfw.GLFWScrollCallback;
import org.lwjgl.glfw.GLFWWindowFocusCallback;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Scenarios checking the suite itself, run before the mods' scenarios and tagged {@value UiTest#SELF_CHECK_TAG}. */
final class UiTestSelfChecks {
  private UiTestSelfChecks() {}

  static List<UiTestScenario> scenarios() {
    return List.of(inputIsolation(), progressHidden());
  }

  private static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath(NeoUiTest.MOD_ID, path);
  }

  /**
   * Feeds fake OS events through the GLFW callbacks installed on the window, the entry point of real OS input: a focus gain, cursor
   * moves, a left click, a scroll, the W and E keys and a typed character. While the suite isolates input ({@link UiTestInput}), none
   * of them may reach the game: the parked mouse stays put, no screen opens (E is the inventory key), the player neither moves (W) nor
   * turns, the hotbar slot is kept (scroll), and the cursor is not grabbed although {@code setScreen(null)} ran after the focus gain
   * (vanilla grabs it there when the window is active). The cleanup releases what was pressed and reports the real focus again.
   */
  private static UiTestScenario inputIsolation() {
    InputIsolation check = new InputIsolation();
    return UiTestScenario.builder(id("input_isolation"))
      .tags(UiTest.SELF_CHECK_TAG)
      .run("close any screen", ctx -> ctx.mc().setScreen(null))
      .waitTicks(20)
      .run("feed fake OS input", check::feed)
      .waitTicks(20)
      .run("check no OS input reached the game", check::verify)
      .cleanup("release the fake input", check::release)
      .build();
  }

  private static final class InputIsolation {
    private static final double PARK_X = 37, PARK_Y = 23;
    private double mouseX, mouseY;
    private float yRot, xRot;
    private Vec3 position = Vec3.ZERO;
    private int slot;
    private List<String> grabbedOnOpen = List.of();

    void feed(UiTestContext ctx) {
      Minecraft mc = ctx.mc();
      long window = mc.getWindow().getWindow();
      // vanilla grabs the cursor on setScreen(null) and on a click in the world, but only while the window is active
      focusCallback(window).invoke(window, true);
      mc.setScreen(null);
      // checked right away too: the E key below would open the inventory, which releases a grabbed cursor again
      grabbedOnOpen = cursorProblems(mc);
      ctx.hover(PARK_X, PARK_Y);
      mouseX = mc.mouseHandler.xpos();
      mouseY = mc.mouseHandler.ypos();
      LocalPlayer player = ctx.player();
      yRot = player.getYRot();
      xRot = player.getXRot();
      position = player.position();
      slot = player.getInventory().selected;

      GLFWCursorPosCallback move = cursorCallback(window);
      move.invoke(window, mouseX + 300, mouseY + 200);
      move.invoke(window, mouseX + 500, mouseY + 350);
      mouseButtonCallback(window).invoke(window, GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_PRESS, 0);
      scrollCallback(window).invoke(window, 0, -3);
      GLFWKeyCallback key = keyCallback(window);
      key.invoke(window, GLFW.GLFW_KEY_W, GLFW.glfwGetKeyScancode(GLFW.GLFW_KEY_W), GLFW.GLFW_PRESS, 0);
      key.invoke(window, GLFW.GLFW_KEY_E, GLFW.glfwGetKeyScancode(GLFW.GLFW_KEY_E), GLFW.GLFW_PRESS, 0);
      charModsCallback(window).invoke(window, 'e', 0);
    }

    void verify(UiTestContext ctx) {
      Minecraft mc = ctx.mc();
      LocalPlayer player = ctx.player();
      List<String> problems = new ArrayList<>();
      if (mc.screen != null) {
        problems.add("a screen opened: " + mc.screen.getClass().getSimpleName());
      }
      if (mc.mouseHandler.xpos() != mouseX || mc.mouseHandler.ypos() != mouseY) {
        problems.add("the mouse moved from " + mouseX + ", " + mouseY + " to " + mc.mouseHandler.xpos() + ", " + mc.mouseHandler.ypos());
      }
      if (player.getYRot() != yRot || player.getXRot() != xRot) {
        problems.add("the player turned from " + yRot + "/" + xRot + " to " + player.getYRot() + "/" + player.getXRot());
      }
      if (player.position().distanceTo(position) > 0.05) {
        problems.add("the player moved from " + position + " to " + player.position());
      }
      if (player.getInventory().selected != slot) {
        problems.add("the hotbar slot changed from " + slot + " to " + player.getInventory().selected);
      }
      if (mc.options.keyUp.isDown() || mc.options.keyAttack.isDown()) {
        problems.add("a key mapping is down (forward " + mc.options.keyUp.isDown() + ", attack " + mc.options.keyAttack.isDown() + ")");
      }
      grabbedOnOpen.forEach(problem -> problems.add(problem + " after setScreen(null) on an active window"));
      problems.addAll(cursorProblems(mc));
      if (!problems.isEmpty()) {
        throw new UiTestFailure("OS input reached the game: " + String.join("; ", problems));
      }
    }

    void release(UiTestContext ctx) {
      Minecraft mc = ctx.mc();
      long window = mc.getWindow().getWindow();
      mouseButtonCallback(window).invoke(window, GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_RELEASE, 0);
      GLFWKeyCallback key = keyCallback(window);
      key.invoke(window, GLFW.GLFW_KEY_W, GLFW.glfwGetKeyScancode(GLFW.GLFW_KEY_W), GLFW.GLFW_RELEASE, 0);
      key.invoke(window, GLFW.GLFW_KEY_E, GLFW.glfwGetKeyScancode(GLFW.GLFW_KEY_E), GLFW.GLFW_RELEASE, 0);
      focusCallback(window).invoke(window, GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE);
      mc.setScreen(null);
    }

    /** The cursor must stay free and visible: not grabbed by the mouse handler, normal GLFW cursor mode */
    private static List<String> cursorProblems(Minecraft mc) {
      List<String> problems = new ArrayList<>();
      if (mc.mouseHandler.isMouseGrabbed()) {
        problems.add("the mouse handler grabbed the cursor");
      }
      int mode = GLFW.glfwGetInputMode(mc.getWindow().getWindow(), GLFW.GLFW_CURSOR);
      if (mode != GLFW.GLFW_CURSOR_NORMAL) {
        problems.add("the cursor input mode is " + mode + ", not normal");
      }
      return problems;
    }
  }

  /** Opaque fill of the solid screen, ARGB */
  private static final int SOLID = 0xFF3060A0;
  /** Width in GUI pixels of the checked strip on the left edge, covering the bar and its label */
  private static final int STRIP = 48;
  /** Per channel tolerance when looking for the bar's fill color */
  private static final int FILL_TOLERANCE = 8;

  /**
   * The progress bar never reaches a capture: opens a screen filled with one color, then checks the left strip of the window where the
   * bar and its label are drawn. Control: a frame read before the screenshot step has the bar's fill color there. Checks: the
   * screenshot, the render target read right after it (what checks after a screenshot step see) and the written PNG have exactly the
   * screen color there. Also checks the progress title the suite last set on the window.
   */
  private static UiTestScenario progressHidden() {
    return UiTestScenario.builder(id("progress_hidden"))
      .tags(UiTest.SELF_CHECK_TAG)
      .openScreen(SolidScreen::new)
      .waitForScreen(SolidScreen.class)
      .waitTicks(5)
      .run("control: the progress bar is on the frames before the screenshot", ctx -> {
        UiTestImage frame = ctx.capture(ctx.mc().getMainRenderTarget());
        if (frame.count(strip(ctx), UiColor.near(UiTestProgress.FILL, FILL_TOLERANCE)) == 0) {
          throw new UiTestFailure("control: the uncaptured frame of the solid screen has no pixel of the progress bar fill "
                                  + UiColor.hex(UiTestProgress.FILL) + " in the left strip, so the capture check proves nothing");
        }
      })
      .screenshot()
      .run("the captured frame has no progress bar", ctx -> {
        List<String> problems = new ArrayList<>();
        checkClean(ctx, ctx.screenshot(), "the screenshot", problems);
        checkClean(ctx, ctx.capture(ctx.mc().getMainRenderTarget()), "the render target read after the screenshot", problems);
        Path png = Objects.requireNonNull(ctx.screenshotFile());
        checkClean(ctx, readPng(png, ctx.screenshot().guiScale()), "the PNG " + png.getFileName(), problems);
        String title = UiTestProgress.title();
        if (!title.startsWith("uitest ") || !title.endsWith(" - " + ctx.scenarioId())) {
          problems.add("the window title '" + title + "' does not show the progress 'uitest n/N - " + ctx.scenarioId() + "'");
        }
        if (!problems.isEmpty()) {
          throw new UiTestFailure(String.join("; ", problems));
        }
      })
      .build();
  }

  private static UiRect strip(UiTestContext ctx) {
    return new UiRect(0, 0, STRIP, ctx.guiHeight());
  }

  private static void checkClean(UiTestContext ctx, UiTestImage image, String what, List<String> problems) {
    int wrong = image.count(strip(ctx), color -> !UiColor.rgbNear(color, SOLID, 0));
    if (wrong > 0) {
      problems.add(wrong + " pixel(s) of the left strip of " + what + " are not the screen color " + UiColor.hex(SOLID)
                   + ": the progress display is on the captured frame");
    }
  }

  private static UiTestImage readPng(Path png, double guiScale) {
    try (InputStream stream = Files.newInputStream(png); NativeImage image = NativeImage.read(stream)) {
      int width = image.getWidth(), height = image.getHeight();
      int[] pixels = new int[width * height];
      for (int y = 0; y < height; y++) {
        for (int x = 0; x < width; x++) {
          pixels[y * width + x] = UiColor.fromAbgr(image.getPixelRGBA(x, y));
        }
      }
      return new UiTestImage(width, height, pixels, guiScale);
    } catch (IOException e) {
      throw new UiTestFailure("cannot read the screenshot " + png + ": " + e);
    }
  }

  /** Screen filling the whole window with {@link #SOLID} */
  private static final class SolidScreen extends Screen {
    private SolidScreen() {
      super(Component.empty());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      super.render(graphics, mouseX, mouseY, partialTick);
      graphics.fill(0, 0, this.width, this.height, SOLID);
    }
  }

  /* The callbacks currently installed on the window: GLFW only returns them when swapping, so swap in nothing and put them back */

  private static GLFWCursorPosCallback cursorCallback(long window) {
    GLFWCursorPosCallback callback = GLFW.glfwSetCursorPosCallback(window, null);
    GLFW.glfwSetCursorPosCallback(window, callback);
    return Objects.requireNonNull(callback, "no cursor position callback");
  }

  private static GLFWMouseButtonCallback mouseButtonCallback(long window) {
    GLFWMouseButtonCallback callback = GLFW.glfwSetMouseButtonCallback(window, null);
    GLFW.glfwSetMouseButtonCallback(window, callback);
    return Objects.requireNonNull(callback, "no mouse button callback");
  }

  private static GLFWScrollCallback scrollCallback(long window) {
    GLFWScrollCallback callback = GLFW.glfwSetScrollCallback(window, null);
    GLFW.glfwSetScrollCallback(window, callback);
    return Objects.requireNonNull(callback, "no scroll callback");
  }

  private static GLFWKeyCallback keyCallback(long window) {
    GLFWKeyCallback callback = GLFW.glfwSetKeyCallback(window, null);
    GLFW.glfwSetKeyCallback(window, callback);
    return Objects.requireNonNull(callback, "no key callback");
  }

  private static GLFWCharModsCallback charModsCallback(long window) {
    GLFWCharModsCallback callback = GLFW.glfwSetCharModsCallback(window, null);
    GLFW.glfwSetCharModsCallback(window, callback);
    return Objects.requireNonNull(callback, "no char mods callback");
  }

  private static GLFWWindowFocusCallback focusCallback(long window) {
    GLFWWindowFocusCallback callback = GLFW.glfwSetWindowFocusCallback(window, null);
    GLFW.glfwSetWindowFocusCallback(window, callback);
    return Objects.requireNonNull(callback, "no window focus callback");
  }
}

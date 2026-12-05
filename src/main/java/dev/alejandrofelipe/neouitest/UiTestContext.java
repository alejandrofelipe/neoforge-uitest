/*
 * SPDX-License-Identifier: MIT
 * Derived from the uitest harness of the NeoForge port of SlimeKnights' Mantle (MIT, Copyright (c) 2022 SlimeKnights).
 */
package dev.alejandrofelipe.neouitest;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Window;
import dev.alejandrofelipe.neouitest.internal.Capture;
import dev.alejandrofelipe.neouitest.internal.Reflect;
import dev.alejandrofelipe.neouitest.internal.ScenarioSession;
import dev.alejandrofelipe.neouitest.internal.TooltipRecorder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a scenario step gets to drive the client. Everything runs on the client thread, inside a client tick; server-side changes
 * ({@link #runOnServer}, {@link #placeBlock}, {@link #giveItem}, {@link #openMenu}) are scheduled on the integrated server and
 * show up on the client a few ticks later, so follow them with a wait step (the builder's {@code placeBlock}, {@code giveItem}
 * and {@code waitForScreen} do that for you).
 * <p>
 * The suite runs in a fresh superflat world: the player stands at {@code (0.5, -60, 0.5)} facing south (+Z), the ground surface is
 * {@code y = -61}, survival, peaceful, cheats on, noon with no daylight cycle.
 */
public final class UiTestContext {
  private static final Field MOUSE_X = Reflect.field(MouseHandler.class, "xpos");
  private static final Field MOUSE_Y = Reflect.field(MouseHandler.class, "ypos");

  private final Minecraft mc;
  private final ScenarioSession session;

  /**
   * Created by the suite for each scenario.
   *
   * @param mc      the client
   * @param session the scenario's state
   */
  @ApiStatus.Internal
  public UiTestContext(Minecraft mc, ScenarioSession session) {
    this.mc = mc;
    this.session = session;
  }

  /** @return the client */
  public Minecraft mc() {
    return mc;
  }

  /** @return the suite's per-scenario state */
  @ApiStatus.Internal
  public ScenarioSession session() {
    return session;
  }

  /** @return the id of the running scenario */
  public ResourceLocation scenarioId() {
    return session.id();
  }

  /* World and player */

  /** @return the client player */
  public LocalPlayer player() {
    return Objects.requireNonNull(mc.player, "uitest: no player");
  }

  /** @return the integrated server */
  public MinecraftServer server() {
    return Objects.requireNonNull(mc.getSingleplayerServer(), "uitest: no integrated server");
  }

  /** @return the integrated server's overworld; only touch it from {@link #runOnServer} work */
  public ServerLevel serverLevel() {
    return server().overworld();
  }

  /** @return the server-side player; only touch it from {@link #runOnServer} work */
  public ServerPlayer serverPlayer() {
    return Objects.requireNonNull(server().getPlayerList().getPlayer(player().getUUID()), "uitest: no server player");
  }

  /**
   * Schedules work on the server thread. If it throws, the scenario fails with that throwable on the next client tick (vanilla would
   * only log it).
   *
   * @param work what to run there
   */
  public void runOnServer(Runnable work) {
    server().execute(() -> {
      try {
        work.run();
      } catch (Throwable t) {
        session.serverFailed(t);
      }
    });
  }

  /**
   * Sends a chat command as the player (cheats are on); the leading slash is optional.
   *
   * @param command the command
   */
  public void sendCommand(String command) {
    player().connection.sendCommand(command.startsWith("/") ? command.substring(1) : command);
  }

  /**
   * Sets a block on the server (asynchronous).
   *
   * @param pos   where
   * @param state what
   */
  public void placeBlock(BlockPos pos, BlockState state) {
    runOnServer(() -> serverLevel().setBlockAndUpdate(pos, state));
  }

  /**
   * Adds a copy of the stack to the player's inventory on the server (asynchronous).
   *
   * @param stack what to give
   */
  public void giveItem(ItemStack stack) {
    ItemStack copy = stack.copy();
    runOnServer(() -> {
      ServerPlayer player = serverPlayer();
      player.getInventory().add(copy);
      player.inventoryMenu.broadcastChanges();
    });
  }

  /** Empties the player's inventory on the server (asynchronous). */
  public void clearInventory() {
    runOnServer(() -> {
      ServerPlayer player = serverPlayer();
      player.getInventory().clearContent();
      player.inventoryMenu.broadcastChanges();
    });
  }

  /**
   * Aims the camera at a block's center (for in-world captures).
   *
   * @param pos the block
   */
  public void lookAt(BlockPos pos) {
    player().lookAt(Anchor.EYES, Vec3.atCenterOf(pos));
  }

  /* Screens and menus */

  /** @return the open screen, or null */
  @Nullable
  public Screen screen() {
    return mc.screen;
  }

  /**
   * @param type the expected screen class
   * @param <T>  the screen type
   * @return the open screen, cast
   * @throws UiTestFailure when no screen or another kind is open
   */
  public <T extends Screen> T screen(Class<T> type) {
    return UiAssertions.assertScreen(mc.screen, type);
  }

  /**
   * Opens a client-only screen right away.
   *
   * @param screen the screen
   */
  public void openScreen(Screen screen) {
    mc.setScreen(screen);
  }

  /** Closes any open screen (the menu too, for a container screen). */
  public void closeScreen() {
    if (mc.screen != null) {
      if (mc.screen instanceof AbstractContainerScreen<?> && mc.player != null) {
        mc.player.closeContainer();
      } else {
        mc.setScreen(null);
      }
    }
  }

  /**
   * Uses a block as the player would (right click), which opens its real menu with real server data. Hits the top face at the
   * block center; not suitable for hit-position-sensitive interactions.
   *
   * @param pos the block
   */
  public void useBlock(BlockPos pos) {
    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    Objects.requireNonNull(mc.gameMode, "uitest: no game mode").useItemOn(player(), InteractionHand.MAIN_HAND, hit);
  }

  /**
   * Opens a menu for the player from the server (asynchronous), as a block entity would.
   *
   * @param provider creates the menu, called on the server thread
   */
  public void openMenu(MenuProvider provider) {
    runOnServer(() -> serverPlayer().openMenu(provider));
  }

  /* GUI geometry, mouse and tooltips */

  /** @return the font screens draw with */
  public Font font() {
    return mc.font;
  }

  /** @return the GUI width (scaled coordinates) */
  public int guiWidth() {
    return mc.getWindow().getGuiScaledWidth();
  }

  /** @return the GUI height (scaled coordinates) */
  public int guiHeight() {
    return mc.getWindow().getGuiScaledHeight();
  }

  /** @return the whole window in GUI coordinates */
  public UiRect screenBounds() {
    return new UiRect(0, 0, guiWidth(), guiHeight());
  }

  /**
   * Moves the game's mouse (OS input is isolated, the real cursor stays where it is); screens see it on their next render.
   *
   * @param guiX GUI x
   * @param guiY GUI y
   */
  public void hover(double guiX, double guiY) {
    Window window = mc.getWindow();
    setMouse(guiX * window.getScreenWidth() / window.getGuiScaledWidth(), guiY * window.getScreenHeight() / window.getGuiScaledHeight());
  }

  /**
   * Hovers the center of a slot of the open container screen.
   *
   * @param slot the slot
   */
  public void hoverSlot(Slot slot) {
    UiRect bounds = slotBounds(slot);
    hover(bounds.centerX(), bounds.centerY());
  }

  /**
   * @param slot a slot of the open container screen
   * @return its 16x16 item area in GUI coordinates
   */
  public UiRect slotBounds(Slot slot) {
    AbstractContainerScreen<?> screen = screen(AbstractContainerScreen.class);
    return new UiRect(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
  }

  /** Moves the game's mouse to the window center, where every scenario starts. */
  public void centerMouse() {
    Window window = mc.getWindow();
    setMouse(window.getScreenWidth() / 2.0, window.getScreenHeight() / 2.0);
  }

  private void setMouse(double x, double y) {
    try {
      MOUSE_X.setDouble(mc.mouseHandler, x);
      MOUSE_Y.setDouble(mc.mouseHandler, y);
    } catch (IllegalAccessException e) {
      throw new IllegalStateException("uitest: cannot move the mouse", e);
    }
  }

  /** @return the tooltip drawn last in the last rendered frame, if one was drawn */
  public Optional<RenderedTooltip> tooltip() {
    List<RenderedTooltip> tooltips = TooltipRecorder.lastFrame();
    return tooltips.isEmpty() ? Optional.empty() : Optional.of(tooltips.get(tooltips.size() - 1));
  }

  /** @return every tooltip drawn in the last rendered frame, in drawing order */
  public List<RenderedTooltip> tooltips() {
    return TooltipRecorder.lastFrame();
  }

  /* Captures */

  /**
   * @return the scenario's last screenshot (taken by a {@code screenshot} step), alpha kept
   * @throws IllegalStateException when the scenario took none yet
   */
  public UiTestImage screenshot() {
    UiTestImage image = session.lastScreenshot();
    if (image == null) {
      throw new IllegalStateException("uitest: no screenshot taken yet in " + session.id());
    }
    return image;
  }

  /** @return the PNG file of the last screenshot, or null when none was taken */
  @Nullable
  public Path screenshotFile() {
    return session.lastScreenshotFile();
  }

  /**
   * Reads a render target as it is right now, alpha kept, for checks on a mod's own render targets. For the window contents use a
   * {@code screenshot} step instead, which waits for a frame without the suite's progress bar.
   *
   * @param target the render target
   * @return its pixels, with the window's GUI scale
   */
  public UiTestImage capture(RenderTarget target) {
    try {
      return Capture.read(mc, target, null);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** @return the selected language code, e.g. {@code en_us} */
  public String language() {
    return mc.getLanguageManager().getSelected();
  }
}

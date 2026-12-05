package dev.alejandrofelipe.neouitestexample.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A centered panel with a title and a button: the kind of layout the example's UI tests check. */
public class GizmoScreen extends Screen {
  public static final int PANEL_WIDTH = 220;
  public static final int PANEL_HEIGHT = 110;
  public static final int PANEL_COLOR = 0xFF2B5D8C;
  public static final int PADDING = 8;

  private Button calibrate;

  public GizmoScreen() {
    super(Component.translatable("screen.neouitest_example.gizmo"));
  }

  public int left() {
    return (width - PANEL_WIDTH) / 2;
  }

  public int top() {
    return (height - PANEL_HEIGHT) / 2;
  }

  /** @return the top left corner of the title */
  public int titleX() {
    return left() + PADDING;
  }

  public int titleY() {
    return top() + PADDING;
  }

  public Button calibrateButton() {
    return calibrate;
  }

  @Override
  protected void init() {
    calibrate = addRenderableWidget(Button.builder(Component.translatable("screen.neouitest_example.gizmo.calibrate"), b -> {})
      .bounds(left() + PADDING, top() + PANEL_HEIGHT - PADDING - 20, 100, 20)
      .tooltip(Tooltip.create(Component.translatable("screen.neouitest_example.gizmo.calibrate.tooltip")))
      .build());
  }

  @Override
  public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.renderBackground(graphics, mouseX, mouseY, partialTick);
    graphics.fill(left(), top(), left() + PANEL_WIDTH, top() + PANEL_HEIGHT, PANEL_COLOR);
  }

  @Override
  public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.render(graphics, mouseX, mouseY, partialTick);
    graphics.drawString(font, title, titleX(), titleY(), 0xFFFFFFFF, false);
  }
}

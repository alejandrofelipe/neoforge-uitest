// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import dev.alejandrofelipe.neouitest.RenderedTooltip;
import dev.alejandrofelipe.neouitest.UiRect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector2ic;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Records the tooltips rendered in each frame from {@link RenderTooltipEvent.Pre} at the lowest priority, so the record reflects
 * what other listeners changed and canceled tooltips are left out. The box is laid out exactly as
 * {@code GuiGraphics#renderTooltipInternal} does it in 1.21.1: widest component, summed heights (minus 2 for a single line), placed
 * by the tooltip's own positioner, with the 4 px background border around.
 */
public final class TooltipRecorder {
  private static final Field TEXT = Reflect.field(ClientTextTooltip.class, "text");
  /** Background border around the component area, see {@code TooltipRenderUtil#renderTooltipBackground} */
  private static final int BORDER = 4;

  private static List<RenderedTooltip> thisFrame = new ArrayList<>();
  private static List<RenderedTooltip> lastFrame = List.of();
  private static boolean listening = false;

  private TooltipRecorder() {}

  static void init() {
    if (!listening) {
      listening = true;
      NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderTooltipEvent.Pre.class, TooltipRecorder::onTooltip);
      NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, event -> {
        lastFrame = List.copyOf(thisFrame);
        thisFrame = new ArrayList<>();
      });
    }
  }

  /** @return the tooltips of the last fully rendered frame, in drawing order */
  public static List<RenderedTooltip> lastFrame() {
    return lastFrame;
  }

  /** Forgets the last frame's tooltips, so a wait sees only tooltips rendered from now on */
  public static void clear() {
    lastFrame = List.of();
  }

  private static void onTooltip(RenderTooltipEvent.Pre event) {
    List<ClientTooltipComponent> components = event.getComponents();
    if (components.isEmpty()) {
      return;
    }
    Font font = event.getFont();
    int width = 0;
    int height = components.size() == 1 ? -2 : 0;
    List<String> lines = new ArrayList<>(components.size());
    for (ClientTooltipComponent component : components) {
      width = Math.max(width, component.getWidth(font));
      height += component.getHeight();
      lines.add(text(component));
    }
    Vector2ic pos = event.getTooltipPositioner().positionTooltip(event.getScreenWidth(), event.getScreenHeight(), event.getX(), event.getY(), width, height);
    UiRect area = new UiRect(pos.x(), pos.y(), width, Math.max(0, height));
    thisFrame.add(new RenderedTooltip(lines, area.inflate(BORDER), area, event.getItemStack().copy()));
  }

  private static String text(ClientTooltipComponent component) {
    if (component instanceof ClientTextTooltip) {
      try {
        FormattedCharSequence sequence = (FormattedCharSequence) TEXT.get(component);
        StringBuilder builder = new StringBuilder();
        sequence.accept((index, style, codePoint) -> {
          builder.appendCodePoint(codePoint);
          return true;
        });
        return builder.toString();
      } catch (IllegalAccessException e) {
        throw new IllegalStateException("uitest: cannot read a tooltip line", e);
      }
    }
    return "[" + component.getClass().getSimpleName() + "]";
  }
}

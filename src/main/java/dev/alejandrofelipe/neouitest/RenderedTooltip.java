// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * A tooltip as it was actually rendered in the last frame, recorded from NeoForge's {@code RenderTooltipEvent.Pre} after
 * every other listener had its say.
 *
 * @param lines    the text of each text line, formatting stripped; non-text components appear as {@code [ClassName]}
 * @param bounds   the drawn box in GUI coordinates, border included
 * @param textArea the area the components are drawn in, without the background padding
 * @param stack    the item the tooltip belongs to, {@link ItemStack#EMPTY} for plain text tooltips
 */
public record RenderedTooltip(List<String> lines, UiRect bounds, UiRect textArea, ItemStack stack) {
  /**
   * @param lines    see the record
   * @param bounds   see the record
   * @param textArea see the record
   * @param stack    see the record
   */
  public RenderedTooltip {
    lines = List.copyOf(lines);
  }

  /** @return all lines joined with {@code \n} */
  public String text() {
    return String.join("\n", lines);
  }

  /**
   * Looks for text regardless of how the tooltip wrapped it: the lines are joined with single spaces first (widget tooltips wrap
   * at 170 GUI px, so a phrase may span two lines).
   *
   * @param fragment text to look for
   * @return whether the joined lines contain it
   */
  public boolean contains(String fragment) {
    return String.join(" ", lines).contains(fragment);
  }
}

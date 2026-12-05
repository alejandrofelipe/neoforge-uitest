// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.alejandrofelipe.neouitest.UiColor;
import dev.alejandrofelipe.neouitest.UiTestImage;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads render targets back, like {@code Screenshot#takeScreenshot} but keeping the alpha channel. */
public final class Capture {
  private Capture() {}

  /**
   * Reads a render target as it is now.
   *
   * @param mc     the client
   * @param target the render target
   * @param png    where to write an opaque PNG of it, or null
   * @return the pixels, alpha kept
   * @throws IOException when the PNG cannot be written
   */
  public static UiTestImage read(Minecraft mc, RenderTarget target, Path png) throws IOException {
    RenderSystem.assertOnRenderThread();
    try (NativeImage image = new NativeImage(target.width, target.height, false)) {
      RenderSystem.bindTexture(target.getColorTextureId());
      image.downloadTexture(0, false);
      image.flipY();
      int width = image.getWidth(), height = image.getHeight();
      int[] pixels = new int[width * height];
      for (int y = 0; y < height; y++) {
        for (int x = 0; x < width; x++) {
          pixels[y * width + x] = UiColor.fromAbgr(image.getPixelRGBA(x, y));
        }
      }
      if (png != null) {
        // what a screenshot looks like: opaque, as vanilla writes them
        image.applyToAllPixels(color -> color | 0xFF000000);
        Files.createDirectories(png.getParent());
        image.writeToFile(png);
      }
      return new UiTestImage(width, height, pixels, mc.getWindow().getGuiScale());
    }
  }
}

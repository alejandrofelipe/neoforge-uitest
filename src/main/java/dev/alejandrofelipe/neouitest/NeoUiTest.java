// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

import dev.alejandrofelipe.neouitest.internal.UiTestSuite;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * The library's mod entry point. Client only, and inert unless the suite was requested with the JVM system property
 * {@code -Dneouitest.enabled=true} (see {@link UiTest#isEnabled()}): without it the mod registers nothing at all.
 */
@Mod(value = NeoUiTest.MOD_ID, dist = Dist.CLIENT)
public final class NeoUiTest {
  /** The library's mod id. */
  public static final String MOD_ID = "neouitest";

  /**
   * Called by NeoForge.
   *
   * @param modBus the library's mod event bus
   */
  public NeoUiTest(IEventBus modBus) {
    if (UiTest.isEnabled()) {
      modBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(UiTestSuite::init));
    }
  }
}

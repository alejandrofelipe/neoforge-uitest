// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

import java.util.function.Consumer;

/**
 * Fired on every mod's event bus once, on the client thread, right before the suite starts (in the test world, after all mods are
 * set up). Only fired when the suite is enabled, so listeners need no gate of their own.
 * <pre>
 * {@literal @}EventBusSubscriber(modid = "mymod", value = Dist.CLIENT)
 * public final class MyUiTests {
 *   {@literal @}SubscribeEvent
 *   static void register(RegisterUiTestScenariosEvent event) {
 *     event.register(UiTestScenario.builder(ResourceLocation.fromNamespaceAndPath("mymod", "furnace"))
 *         ...
 *         .build());
 *   }
 * }
 * </pre>
 * Scenarios run in registration order (mods in load order). Ids must be unique.
 */
public final class RegisterUiTestScenariosEvent extends Event implements IModBusEvent {
  private final Consumer<UiTestScenario> sink;

  /**
   * Created by the suite.
   *
   * @param sink receives every registered scenario
   */
  public RegisterUiTestScenariosEvent(Consumer<UiTestScenario> sink) {
    this.sink = sink;
  }

  /**
   * @param scenario a scenario to run
   */
  public void register(UiTestScenario scenario) {
    sink.accept(scenario);
  }

  /**
   * @param scenarios scenarios to run
   */
  public void registerAll(Iterable<UiTestScenario> scenarios) {
    scenarios.forEach(this::register);
  }
}

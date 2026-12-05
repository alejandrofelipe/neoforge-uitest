// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest.internal;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

/**
 * Gets the client into a fresh superflat test world: closes the first-launch accessibility screen, then from the title screen deletes
 * the previous test world and creates a new one, so every run starts from the same pristine state and no world needs to be
 * committed. The world: superflat (bedrock, 2 dirt, grass; ground surface at y = -61), seed 0, survival, peaceful, cheats on, no
 * daylight or weather cycle, no mob spawning, spawn radius 0.
 */
final class TestWorld {
  private static final Logger LOG = LogUtils.getLogger();
  /** Save folder name under {@code saves/} */
  static final String NAME = "neouitest";

  private boolean requested = false;
  private boolean onboardingSkipped = false;

  /**
   * Drives the startup screens towards the test world.
   *
   * @return whether the player is in the world with no screen open
   */
  boolean tick(Minecraft mc) {
    if (mc.getOverlay() != null) {
      return false; // resource loading
    }
    if (mc.screen instanceof AccessibilityOnboardingScreen onboarding) {
      // a fresh run dir (options.txt without onboardAccessibility:false) opens it before the title screen; Continue is onClose()
      if (!onboardingSkipped) {
        onboardingSkipped = true;
        LOG.info("uitest: skipping the first-launch accessibility onboarding screen");
      }
      onboarding.onClose();
      return false;
    }
    if (mc.level == null) {
      if (!requested && mc.screen instanceof TitleScreen) {
        requested = true;
        create(mc);
      }
      return false;
    }
    return mc.player != null && mc.screen == null;
  }

  private static void create(Minecraft mc) {
    Path dir = mc.getLevelSource().getBaseDir().resolve(NAME);
    try {
      ScreenshotDirs.deleteRecursively(dir);
    } catch (IOException e) {
      throw new UncheckedIOException("uitest: cannot delete the previous test world " + dir, e);
    }
    GameRules rules = new GameRules();
    rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
    rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
    rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
    rules.getRule(GameRules.RULE_DO_PATROL_SPAWNING).set(false, null);
    rules.getRule(GameRules.RULE_DO_TRADER_SPAWNING).set(false, null);
    rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);
    rules.getRule(GameRules.RULE_SPAWN_RADIUS).set(0, null);
    LevelSettings settings = new LevelSettings(NAME, GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
    WorldOptions options = new WorldOptions(0L, false, false);
    LOG.info("uitest: creating a fresh superflat test world in {}", dir);
    mc.createWorldOpenFlows().createFreshLevel(NAME, settings, options,
      registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
      new TitleScreen());
  }
}

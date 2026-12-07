// SPDX-License-Identifier: MIT
package dev.alejandrofelipe.neouitest;

import dev.alejandrofelipe.neouitest.internal.Step;
import dev.alejandrofelipe.neouitest.internal.Steps;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One automated UI test: an id, tags, and a script of steps the suite runs one client tick at a time. Build one with
 * {@link #builder(ResourceLocation)} and register it from a {@link RegisterUiTestScenariosEvent} listener.
 * <pre>{@code
 * UiTestScenario.builder(ResourceLocation.fromNamespaceAndPath("mymod", "furnace"))
 *     .tags("gui", "vanilla")
 *     .placeBlock(new BlockPos(2, -60, 2), Blocks.FURNACE.defaultBlockState())
 *     .useBlock(new BlockPos(2, -60, 2))
 *     .waitForScreen(FurnaceScreen.class)
 *     .screenshot()
 *     .run("title fits", ctx -> {
 *         FurnaceScreen screen = ctx.screen(FurnaceScreen.class);
 *         UiAssertions.assertTextFits(ctx.font(), screen.getTitle(), new UiRect(screen.getGuiLeft() + 8, screen.getGuiTop() + 6, 160, 9));
 *     })
 *     .build();
 * }</pre>
 * Steps that finish right away (actions) chain within the same tick, so checks placed right after {@link Builder#screenshot()}
 * see exactly the captured frame. The scenario fails on the first throwing step or when it runs longer than its timeout; the
 * cleanup steps run either way, followed by the suite's own reset: any screen closed, the window size restored, the mouse
 * centered. The language is restored lazily: a scenario starts in the initial language unless its first step is
 * {@link Builder#language(String)}, and the suite reloads resources only when the language actually changes.
 */
public final class UiTestScenario {
  /** Default scenario timeout: one minute of client ticks. */
  public static final int DEFAULT_TIMEOUT_TICKS = 20 * 60;
  /** Default wait for a screen, tooltip, placed block or given item: ten seconds of client ticks. */
  public static final int DEFAULT_WAIT_TICKS = 20 * 10;

  private final ResourceLocation id;
  private final Set<String> tags;
  private final int timeoutTicks;
  private final List<Step> steps;
  private final List<Step> cleanup;
  private final String startLanguage;

  private UiTestScenario(Builder builder) {
    this.id = builder.id;
    this.tags = Set.copyOf(builder.tags);
    this.timeoutTicks = builder.timeoutTicks;
    this.steps = List.copyOf(builder.steps);
    this.cleanup = List.copyOf(builder.cleanup);
    this.startLanguage = builder.startLanguage;
  }

  /**
   * @param id unique id; its namespace and path also name the screenshots ({@code <namespace>/<path>.png})
   * @return a builder
   */
  public static Builder builder(ResourceLocation id) {
    return new Builder(id);
  }

  /** @return the id */
  public ResourceLocation id() {
    return id;
  }

  /** @return the tags, for {@code -Dneouitest.tags} */
  public Set<String> tags() {
    return tags;
  }

  /** @return client ticks the main steps may take */
  public int timeoutTicks() {
    return timeoutTicks;
  }

  /**
   * @return the language of the scenario's first step when it is {@link Builder#language(String)}; empty when the scenario starts
   *     in the initial language
   */
  public Optional<String> startLanguage() {
    return Optional.ofNullable(startLanguage);
  }

  /** @return the main steps */
  @ApiStatus.Internal
  public List<Step> steps() {
    return steps;
  }

  /** @return the cleanup steps */
  @ApiStatus.Internal
  public List<Step> cleanup() {
    return cleanup;
  }

  @Override
  public String toString() {
    return "UiTestScenario[" + id + "]";
  }

  /** Builds a {@link UiTestScenario}; steps run in the order they are added. */
  public static final class Builder {
    private final ResourceLocation id;
    private final Set<String> tags = new LinkedHashSet<>();
    private int timeoutTicks = DEFAULT_TIMEOUT_TICKS;
    private final List<Step> steps = new ArrayList<>();
    private final List<Step> cleanup = new ArrayList<>();
    private String startLanguage;
    private boolean built = false;

    private Builder(ResourceLocation id) {
      this.id = Objects.requireNonNull(id, "id");
    }

    /**
     * @param tags tags to add ({@code [a-z0-9_.-]+})
     * @return this
     */
    public Builder tags(String... tags) {
      for (String tag : tags) {
        if (!tag.matches("[a-z0-9_.-]+")) {
          throw new IllegalArgumentException("tag '" + tag + "' must match [a-z0-9_.-]+");
        }
        this.tags.add(tag);
      }
      return this;
    }

    /**
     * @param ticks client ticks the main steps may take in all (default {@value UiTestScenario#DEFAULT_TIMEOUT_TICKS})
     * @return this
     */
    public Builder timeoutTicks(int ticks) {
      if (ticks <= 0) {
        throw new IllegalArgumentException("timeout must be positive, got " + ticks);
      }
      this.timeoutTicks = ticks;
      return this;
    }

    /**
     * Adds an action, run once.
     *
     * @param description what it does, for failure messages
     * @param action      the action; throw (for instance through {@link UiAssertions}) to fail the scenario
     * @return this
     */
    public Builder run(String description, Consumer<UiTestContext> action) {
      return add(Steps.action(description, action));
    }

    /**
     * Adds an action, run once.
     *
     * @param action the action
     * @return this
     */
    public Builder run(Consumer<UiTestContext> action) {
      return run("action #" + (steps.size() + 1), action);
    }

    /**
     * @param ticks client ticks to wait
     * @return this
     */
    public Builder waitTicks(int ticks) {
      return add(Steps.waitTicks(ticks));
    }

    /**
     * Waits until a condition holds, failing after {@value UiTestScenario#DEFAULT_WAIT_TICKS} ticks.
     *
     * @param description what is awaited, for the timeout message
     * @param condition   tested once per tick
     * @return this
     */
    public Builder waitUntil(String description, Predicate<UiTestContext> condition) {
      return waitUntil(description, DEFAULT_WAIT_TICKS, condition);
    }

    /**
     * @param description  what is awaited, for the timeout message
     * @param timeoutTicks ticks before it fails
     * @param condition    tested once per tick
     * @return this
     */
    public Builder waitUntil(String description, int timeoutTicks, Predicate<UiTestContext> condition) {
      return add(Steps.waitUntil(description, timeoutTicks, condition));
    }

    /**
     * Waits until a screen of the given class is open.
     *
     * @param type the screen class
     * @return this
     */
    public Builder waitForScreen(Class<? extends Screen> type) {
      return waitUntil(type.getSimpleName() + " is open", ctx -> type.isInstance(ctx.screen()));
    }

    /**
     * Waits until a frame rendered a tooltip.
     *
     * @return this
     */
    public Builder waitForTooltip() {
      return waitUntil("a tooltip is rendered", ctx -> ctx.tooltip().isPresent());
    }

    /**
     * Waits until a frame rendered a tooltip containing the text (see {@link RenderedTooltip#contains}).
     *
     * @param fragment text the tooltip contains
     * @return this
     */
    public Builder waitForTooltip(String fragment) {
      return waitUntil("a tooltip containing '" + fragment + "' is rendered", ctx -> ctx.tooltips().stream().anyMatch(t -> t.contains(fragment)));
    }

    /**
     * Sets a block on the server and waits until the client sees it.
     *
     * @param pos   where
     * @param state what
     * @return this
     */
    public Builder placeBlock(BlockPos pos, BlockState state) {
      run("place " + state + " at " + pos.toShortString(), ctx -> ctx.placeBlock(pos, state));
      return waitUntil(state.getBlock() + " is at " + pos.toShortString(),
        ctx -> ctx.mc().level != null && ctx.mc().level.getBlockState(pos).is(state.getBlock()));
    }

    /**
     * Gives the player a copy of the stack and waits until the client inventory holds it.
     *
     * @param stack what to give
     * @return this
     */
    public Builder giveItem(ItemStack stack) {
      ItemStack copy = stack.copy();
      int[] before = new int[1];
      run("give " + copy, ctx -> {
        before[0] = ctx.player().getInventory().countItem(copy.getItem());
        ctx.giveItem(copy);
      });
      return waitUntil(copy + " is in the inventory", ctx -> ctx.player().getInventory().countItem(copy.getItem()) >= before[0] + copy.getCount());
    }

    /**
     * Uses a block like a right click, which opens its real menu.
     *
     * @param pos the block
     * @return this
     */
    public Builder useBlock(BlockPos pos) {
      return run("use block at " + pos.toShortString(), ctx -> ctx.useBlock(pos));
    }

    /**
     * Opens a client-only screen, created when the step runs.
     *
     * @param screen creates the screen
     * @return this
     */
    public Builder openScreen(Supplier<? extends Screen> screen) {
      return run("open screen", ctx -> ctx.openScreen(screen.get()));
    }

    /**
     * Switches the game language and waits for the resource reload; nothing is reloaded when the language is already selected.
     * The language stays selected after the scenario: the next scenario that does not start with its own language step gets
     * the initial language back first, so consecutive scenarios in the same language share one reload.
     *
     * @param code a language code such as {@code pt_br}
     * @return this
     */
    public Builder language(String code) {
      if (steps.isEmpty() && startLanguage == null) {
        startLanguage = code;
      }
      return add(Steps.language(code));
    }

    /**
     * Resizes the window (screen pixels) and waits for it. The suite restores the size after the scenario.
     *
     * @param width  window width
     * @param height window height
     * @return this
     */
    public Builder resizeWindow(int width, int height) {
      return add(Steps.resizeWindow(width, height));
    }

    /**
     * Captures the next frame rendered without the suite's progress bar to {@code uitest-screenshots/<namespace>/<path>.png}.
     * Later steps read it through {@link UiTestContext#screenshot()}.
     *
     * @return this
     */
    public Builder screenshot() {
      return add(Steps.screenshot(""));
    }

    /**
     * Captures the next frame rendered without the suite's progress bar to
     * {@code uitest-screenshots/<namespace>/<path>-<name>.png}.
     *
     * @param name screenshot name ({@code [a-z0-9_.-]+})
     * @return this
     */
    public Builder screenshot(String name) {
      if (name.isEmpty()) {
        throw new IllegalArgumentException("empty screenshot name, use screenshot()");
      }
      return add(Steps.screenshot(name));
    }

    /**
     * Adds an action that runs after the main steps, whether they passed or failed (restore anything the scenario changed
     * besides what the suite resets itself).
     *
     * @param description what it does
     * @param action      the action
     * @return this
     */
    public Builder cleanup(String description, Consumer<UiTestContext> action) {
      cleanup.add(Steps.action(description, action));
      return this;
    }

    private Builder add(Step step) {
      if (built) {
        throw new IllegalStateException("scenario " + id + " is already built");
      }
      steps.add(step);
      return this;
    }

    /** @return the scenario */
    public UiTestScenario build() {
      if (steps.isEmpty()) {
        throw new IllegalStateException("scenario " + id + " has no steps");
      }
      built = true;
      return new UiTestScenario(this);
    }
  }
}

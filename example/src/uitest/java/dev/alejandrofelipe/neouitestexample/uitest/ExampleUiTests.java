package dev.alejandrofelipe.neouitestexample.uitest;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.alejandrofelipe.neouitest.RegisterUiTestScenariosEvent;
import dev.alejandrofelipe.neouitest.RenderedTooltip;
import dev.alejandrofelipe.neouitest.UiColor;
import dev.alejandrofelipe.neouitest.UiRect;
import dev.alejandrofelipe.neouitest.UiTestContext;
import dev.alejandrofelipe.neouitest.UiTestFailure;
import dev.alejandrofelipe.neouitest.UiTestImage;
import dev.alejandrofelipe.neouitest.UiTestScenario;
import dev.alejandrofelipe.neouitestexample.ExampleMod;
import dev.alejandrofelipe.neouitestexample.client.GizmoScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

import static dev.alejandrofelipe.neouitest.UiAssertions.assertAlpha;
import static dev.alejandrofelipe.neouitest.UiAssertions.assertInside;
import static dev.alejandrofelipe.neouitest.UiAssertions.assertNoOverlap;
import static dev.alejandrofelipe.neouitest.UiAssertions.assertPixel;
import static dev.alejandrofelipe.neouitest.UiAssertions.assertRegion;
import static dev.alejandrofelipe.neouitest.UiAssertions.assertTextFits;
import static dev.alejandrofelipe.neouitest.UiAssertions.check;
import static dev.alejandrofelipe.neouitest.UiAssertions.textBox;

/**
 * The example's UI tests. This class lives in the {@code uitest} source set: it compiles against the library, loads with the
 * example mod only in the {@code clientUiTest} run, and never reaches the mod's jar.
 */
@EventBusSubscriber(modid = ExampleMod.MOD_ID, value = Dist.CLIENT)
public final class ExampleUiTests {
  /** In front of the player, who starts at (0.5, -60, 0.5) facing south (+Z) */
  private static final BlockPos FURNACE = new BlockPos(0, -60, 2);

  private ExampleUiTests() {}

  private static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath(ExampleMod.MOD_ID, path);
  }

  @SubscribeEvent
  static void register(RegisterUiTestScenariosEvent event) {
    event.register(furnaceMenu());
    event.register(gizmoTooltip("gizmo_tooltip", "en_us", "Gizmo", "Hums quietly when calibrated"));
    event.register(gizmoTooltip("gizmo_tooltip_pt_br", "pt_br", "Engenhoca", "Zumbe baixinho quando calibrada"));
    // right after another pt_br scenario: the language stays, no second resource reload
    event.register(gizmoScreenPtBr());
    // no language step after pt_br scenarios: the suite switches back to the initial language first
    event.register(initialLanguage());
    event.register(gizmoScreen());
    event.register(gizmoScreenSmallWindow());
    event.register(renderTargetAlpha());
  }

  /** A block placed in the world, its real menu opened by using it, checked on the captured frame. */
  private static UiTestScenario furnaceMenu() {
    return UiTestScenario.builder(id("furnace_menu"))
      .tags("gui", "vanilla")
      .placeBlock(FURNACE, Blocks.FURNACE.defaultBlockState())
      .useBlock(FURNACE)
      .waitForScreen(FurnaceScreen.class)
      .screenshot()
      .run("the menu fits the window and its title fits the panel", ctx -> {
        FurnaceScreen screen = ctx.screen(FurnaceScreen.class);
        UiRect panel = new UiRect(screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize());
        assertInside(panel, ctx.screenBounds(), "furnace panel");
        assertTextFits(ctx.font(), screen.getTitle(), new UiRect(panel.x() + 8, panel.y() + 6, panel.width() - 16, ctx.font().lineHeight));
        // the light grey of vanilla container panels, just inside the top border
        assertRegion(ctx.screenshot(), new UiRect(panel.x() + 4, panel.y() + 4, panel.width() - 8, 1), UiColor.near(0xFFC6C6C6, 8), 0.5, "panel background");
      })
      .build();
  }

  /** Hover an item in a real inventory screen and read the tooltip that was rendered, in a given language. */
  private static UiTestScenario gizmoTooltip(String path, String language, String name, String line) {
    return UiTestScenario.builder(id(path))
      .tags("tooltip", "i18n")
      .language(language)
      .giveItem(new ItemStack(ExampleMod.GIZMO.get()))
      .openScreen(() -> new InventoryScreen(Minecraft.getInstance().player))
      .waitForScreen(InventoryScreen.class)
      .run("hover the gizmo", ctx -> ctx.hoverSlot(gizmoSlot(ctx)))
      .waitForTooltip(name)
      .screenshot()
      .run("the tooltip shows the translated text, inside the window, beside the slot", ctx -> {
        RenderedTooltip tooltip = ctx.tooltip().orElseThrow();
        check(tooltip.lines().get(0).equals(name), "first line is '" + tooltip.lines().get(0) + "', expected '" + name + "'");
        check(tooltip.contains(line), "no line '" + line + "' in " + tooltip.lines());
        check(tooltip.stack().is(ExampleMod.GIZMO.get()), "the tooltip belongs to " + tooltip.stack());
        assertInside(tooltip.bounds(), ctx.screenBounds(), "tooltip");
        assertNoOverlap(tooltip.bounds(), ctx.slotBounds(gizmoSlot(ctx)), "tooltip and hovered slot");
        // the tooltip's dark background is on the captured frame
        assertRegion(ctx.screenshot(), tooltip.bounds().inflate(-1), c -> UiColor.red(c) < 60 && UiColor.green(c) < 60 && UiColor.blue(c) < 60, 0.5, "tooltip background");
      })
      .build();
  }

  private static Slot gizmoSlot(UiTestContext ctx) {
    return ctx.screen(InventoryScreen.class).getMenu().slots.stream()
      .filter(slot -> slot.getItem().is(ExampleMod.GIZMO.get()))
      .findFirst()
      .orElseThrow(() -> new UiTestFailure("no gizmo in the inventory screen"));
  }

  /** A client-only screen opened by code: layout, text boxes with the real font, and pixels. */
  private static UiTestScenario gizmoScreen() {
    return UiTestScenario.builder(id("gizmo_screen"))
      .tags("screen", "pixels")
      .openScreen(GizmoScreen::new)
      .waitForScreen(GizmoScreen.class)
      .screenshot()
      .run("panel, title and button are laid out without overlap", ctx -> checkGizmoLayout(ctx, ctx.screen(GizmoScreen.class)))
      .run("hover the button", ctx -> {
        Button button = ctx.screen(GizmoScreen.class).calibrateButton();
        ctx.hover(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0);
      })
      .waitForTooltip("world grid")
      .screenshot("button_tooltip")
      .run("the button tooltip stays inside the window", ctx -> assertInside(ctx.tooltip().orElseThrow().bounds(), ctx.screenBounds(), "button tooltip"))
      .build();
  }

  /** The client-only screen in Portuguese, laid out with the longer translated title. */
  private static UiTestScenario gizmoScreenPtBr() {
    return UiTestScenario.builder(id("gizmo_screen_pt_br"))
      .tags("screen", "i18n")
      .language("pt_br")
      .openScreen(GizmoScreen::new)
      .waitForScreen(GizmoScreen.class)
      .screenshot()
      .run("the translated title and button fit", ctx -> {
        GizmoScreen screen = ctx.screen(GizmoScreen.class);
        check(screen.getTitle().getString().equals("Configurações da Engenhoca"), "title is '" + screen.getTitle().getString() + "'");
        checkGizmoLayout(ctx, screen);
      })
      .build();
  }

  /** A scenario without a language step runs in the language the client started with, whatever ran before it. */
  private static UiTestScenario initialLanguage() {
    return UiTestScenario.builder(id("initial_language"))
      .tags("i18n")
      .run("the client is back in English", ctx -> {
        String selected = ctx.mc().getLanguageManager().getSelected();
        check(selected.equals("en_us"), "selected language is " + selected);
        String name = I18n.get("item.neouitest_example.gizmo");
        check(name.equals("Gizmo"), "the gizmo is called '" + name + "'");
      })
      .build();
  }

  /** The same screen in a small window: the suite restores the window size afterwards. */
  private static UiTestScenario gizmoScreenSmallWindow() {
    return UiTestScenario.builder(id("gizmo_screen_small"))
      .tags("screen", "layout")
      .resizeWindow(640, 480)
      .openScreen(GizmoScreen::new)
      .waitForScreen(GizmoScreen.class)
      .waitTicks(2)
      .screenshot()
      .run("the layout still fits", ctx -> checkGizmoLayout(ctx, ctx.screen(GizmoScreen.class)))
      .build();
  }

  private static void checkGizmoLayout(UiTestContext ctx, GizmoScreen screen) {
    UiRect panel = new UiRect(screen.left(), screen.top(), GizmoScreen.PANEL_WIDTH, GizmoScreen.PANEL_HEIGHT);
    UiRect content = panel.inflate(-GizmoScreen.PADDING);
    UiRect title = textBox(ctx.font(), screen.getTitle(), screen.titleX(), screen.titleY());
    Button button = screen.calibrateButton();
    UiRect buttonBox = new UiRect(button.getX(), button.getY(), button.getWidth(), button.getHeight());
    assertInside(panel, ctx.screenBounds(), "panel");
    assertTextFits(ctx.font(), screen.getTitle(), new UiRect(content.x(), content.y(), content.width(), ctx.font().lineHeight));
    assertInside(title, content, "title");
    assertInside(buttonBox, content, "button");
    assertNoOverlap(title, buttonBox, "title and button");
    assertTextFits(ctx.font(), button.getMessage(), buttonBox.inflate(-4));
    // panel color between the title and the button, away from any text
    UiTestImage shot = ctx.screenshot();
    assertPixel(shot, panel.right() - 4, panel.y() + panel.height() / 2, GizmoScreen.PANEL_COLOR, 2);
    assertPixel(shot, panel.x() + 2, panel.bottom() - 2, GizmoScreen.PANEL_COLOR, 2);
  }

  /**
   * Alpha sampling on a render target of one's own: a 32x32 target cleared fully transparent, with an opaque red block cleared into
   * its bottom left quarter-strip (GL coordinates start at the bottom), read back with {@link UiTestContext#capture}.
   */
  private static UiTestScenario renderTargetAlpha() {
    return UiTestScenario.builder(id("render_target_alpha"))
      .tags("pixels")
      .run("draw and read an offscreen target", ctx -> {
        TextureTarget target = new TextureTarget(32, 32, false, Minecraft.ON_OSX);
        try {
          target.setClearColor(0, 0, 0, 0);
          target.clear(Minecraft.ON_OSX);
          RenderSystem.enableScissor(0, 0, 16, 8);
          target.setClearColor(1, 0, 0, 1);
          target.clear(Minecraft.ON_OSX);
          RenderSystem.disableScissor();
          UiTestImage image = ctx.capture(target);
          check(image.width() == 32 && image.height() == 32, "captured " + image);
          // bottom left in GL is the bottom left of the top-row-first image: rows 24..31, columns 0..15
          check(image.pixel(4, 28) == 0xFFFF0000, "inside the block: " + UiColor.hex(image.pixel(4, 28)));
          check(UiColor.alpha(image.pixel(4, 4)) == 0, "above the block: " + UiColor.hex(image.pixel(4, 4)));
          check(UiColor.alpha(image.pixel(20, 28)) == 0, "right of the block: " + UiColor.hex(image.pixel(20, 28)));
          // the same through the GUI-coordinate helpers (window GUI scale)
          int guiX = (int) (4 / image.guiScale()), guiY = (int) (28 / image.guiScale());
          assertAlpha(image, guiX, guiY, 255, 255);
        } finally {
          target.destroyBuffers();
          Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
      })
      .build();
  }
}

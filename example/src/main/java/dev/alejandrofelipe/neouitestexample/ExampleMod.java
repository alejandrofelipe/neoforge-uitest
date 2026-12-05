package dev.alejandrofelipe.neouitestexample;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** A tiny mod with something to test: an item with a translated tooltip, and a screen (see {@code client.GizmoScreen}). */
@Mod(ExampleMod.MOD_ID)
public final class ExampleMod {
  public static final String MOD_ID = "neouitest_example";

  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
  public static final DeferredItem<Item> GIZMO = ITEMS.register("gizmo", () -> new Item(new Item.Properties()) {
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(Component.translatable("item.neouitest_example.gizmo.tooltip"));
    }
  });

  public ExampleMod(IEventBus modBus) {
    ITEMS.register(modBus);
  }
}

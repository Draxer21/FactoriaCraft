package com.factorycraft;

import static com.factorycraft.FactoryCraft.ITEMS;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Uses for flint. The crusher grinds it into silica dust, which smelts into
 * glass and goes into the alloy smelter for tempered glass and industrial
 * quartz. Flint abrasive sharpens tools in the tool forge (a quarter of their
 * durability back, enchantments kept). Flint shot is cheap turret ammunition.
 */
public final class Flintwork {
    private Flintwork() {}

    static void init() {}

    /** Durability one abrasive gives back, as a share of the maximum. */
    static final float SHARPEN = 0.25F;

    public static final DeferredHolder<Item, Item> SILICA_DUST = ITEMS.registerItem("silica_dust", Item::new);
    public static final DeferredHolder<Item, Item> FLINT_ABRASIVE = ITEMS.registerItem("flint_abrasive", Item::new);
    public static final DeferredHolder<Item, Item> FLINT_SHOT = ITEMS.registerItem("flint_shot", Item::new);

    /** A worn tool the forge can sharpen. */
    static boolean sharpenable(ItemStack stack) {
        return stack.isDamageableItem() && stack.isDamaged() && stack.getCount() == 1;
    }

    /** The tool with a quarter of its durability back. */
    static ItemStack sharpened(ItemStack tool) {
        ItemStack out = tool.copy();
        int back = Math.max(1, Math.round(out.getMaxDamage() * SHARPEN));
        out.setDamageValue(Math.max(0, out.getDamageValue() - back));
        return out;
    }
}

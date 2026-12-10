package com.factorycraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;

/**
 * Fuel since Minecraft 26.3: an item is fuel when it has the cooking-fuel
 * component, and its burn time is worked out the way the vanilla furnace
 * does it (asked to a furnace that is never placed).
 */
final class FuelHelper {
    private FuelHelper() {}

    private static final class Probe extends FurnaceBlockEntity {
        Probe() {
            super(BlockPos.ZERO, Blocks.FURNACE.defaultBlockState());
        }

        int burn(ServerLevel level, ItemStack stack) {
            return getBurnDuration(level, stack);
        }
    }

    private static Probe probe;

    static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.COOKING_FUEL);
    }

    /** Burn time in ticks (on the client, 1 for any fuel: only the server burns). */
    static int burnDuration(Level level, ItemStack stack) {
        if (!isFuel(stack)) return 0;
        if (!(level instanceof ServerLevel server)) return 1;
        if (probe == null) probe = new Probe();
        return probe.burn(server, stack);
    }

    /** The component for a fuel item of our own. */
    static CookingFuel fuel(int ticks) {
        return new CookingFuel(new ResolvableInt.Constant(ticks), new ResolvableFloat.Constant(1.0F));
    }
}

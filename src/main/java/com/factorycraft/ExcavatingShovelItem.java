package com.factorycraft;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Excavating shovel: digs a 3x3 square of dirt, sand, gravel, snow, clay...
 * facing the player, like the hammer does with stone. Sneak to dig a single
 * block. Right-click still makes paths like a normal shovel.
 */
public final class ExcavatingShovelItem extends Item {
    public ExcavatingShovelItem(ToolMaterial material, float damage, float speed, Properties properties) {
        super(properties.shovel(material, damage, speed));
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner) {
        super.mineBlock(stack, level, state, pos, owner);
        HammerItem.mineArea(stack, level, state, pos, owner);
        return true;
    }

    /** Right-click: dirt and grass become a path, like a normal shovel. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        boolean flattenable = state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.MYCELIUM) || state.is(Blocks.PODZOL) || state.is(Blocks.ROOTED_DIRT);
        if (!flattenable || context.getClickedFace() == net.minecraft.core.Direction.DOWN || !level.getBlockState(pos.above()).isAir()) {
            return InteractionResult.PASS;
        }
        level.playSound(context.getPlayer(), pos, SoundEvents.SHOVEL_FLATTEN.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        if (!level.isClientSide()) {
            level.setBlock(pos, Blocks.DIRT_PATH.defaultBlockState(), 11);
            if (context.getPlayer() != null) context.getItemInHand().hurtAndBreak(1, context.getPlayer(), context.getHand());
        }
        return InteractionResult.SUCCESS;
    }
}

package com.factorycraft;

import static com.factorycraft.FactoryCraft.BLOCKS;
import static com.factorycraft.FactoryCraft.ITEMS;
import static com.factorycraft.FactoryCraft.MOD_ID;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Uses for granite, diorite and andesite. The crusher turns granite and
 * diorite into crushed stone (andesite into gravel); crushed stone is
 * aggregate for concrete and the mixer, and the ore washer finds traces in it
 * (quartz, tin and uranium in granite, as in real granite). Crushed diorite
 * and clay fire into porcelain insulators, an alternative to wool for cables.
 * Terrazzo and factory tiles are floor blocks.
 */
public final class Stonework {
    private Stonework() {}

    static void init() {}

    public static final DeferredHolder<Item, Item> CRUSHED_GRANITE = ITEMS.registerItem("crushed_granite", Item::new);
    public static final DeferredHolder<Item, Item> CRUSHED_DIORITE = ITEMS.registerItem("crushed_diorite", Item::new);
    public static final DeferredHolder<Item, Item> RAW_PORCELAIN = ITEMS.registerItem("raw_porcelain", Item::new);
    public static final DeferredHolder<Item, Item> PORCELAIN_INSULATOR = ITEMS.registerItem("porcelain_insulator", Item::new);

    public static final DeferredHolder<Block, Block> TERRAZZO = floor("terrazzo");
    public static final DeferredHolder<Item, Item> TERRAZZO_ITEM = blockItem("terrazzo", TERRAZZO);
    public static final DeferredHolder<Block, Block> FACTORY_TILES = floor("factory_tiles");
    public static final DeferredHolder<Item, Item> FACTORY_TILES_ITEM = blockItem("factory_tiles", FACTORY_TILES);

    private static DeferredHolder<Block, Block> floor(String id) {
        return BLOCKS.register(id, () -> new Block(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, id)))
                .strength(1.8F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    }

    private static DeferredHolder<Item, Item> blockItem(String id, DeferredHolder<Block, Block> block) {
        return ITEMS.registerItem(id, properties -> new BlockItem(block.value(), properties.useBlockDescriptionPrefix()));
    }
}

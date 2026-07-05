package com.shopmod.block;

import com.shopmod.ShopMod;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class ModBlocks {
    public static final RegistryKey<Block> WOODEN_AUCTION_TABLE_KEY = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(ShopMod.MOD_ID, "wooden_auction_table"));
    public static final Block WOODEN_AUCTION_TABLE = registerBlock("wooden_auction_table", WOODEN_AUCTION_TABLE_KEY,
            new AuctionBlock(AbstractBlock.Settings.create().registryKey(WOODEN_AUCTION_TABLE_KEY).nonOpaque().strength(2.5f).sounds(net.minecraft.sound.BlockSoundGroup.WOOD)));

    public static final RegistryKey<Block> IRON_AUCTION_TABLE_KEY = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(ShopMod.MOD_ID, "iron_auction_table"));
    public static final Block IRON_AUCTION_TABLE = registerBlock("iron_auction_table", IRON_AUCTION_TABLE_KEY,
            new AuctionBlock(AbstractBlock.Settings.create().registryKey(IRON_AUCTION_TABLE_KEY).nonOpaque().strength(3.5f).sounds(net.minecraft.sound.BlockSoundGroup.METAL)));

    public static final RegistryKey<Block> GOLDEN_AUCTION_TABLE_KEY = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(ShopMod.MOD_ID, "golden_auction_table"));
    public static final Block GOLDEN_AUCTION_TABLE = registerBlock("golden_auction_table", GOLDEN_AUCTION_TABLE_KEY,
            new AuctionBlock(AbstractBlock.Settings.create().registryKey(GOLDEN_AUCTION_TABLE_KEY).nonOpaque().strength(3.5f).sounds(net.minecraft.sound.BlockSoundGroup.METAL)));

    public static final RegistryKey<Block> DIAMOND_AUCTION_TABLE_KEY = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(ShopMod.MOD_ID, "diamond_auction_table"));
    public static final Block DIAMOND_AUCTION_TABLE = registerBlock("diamond_auction_table", DIAMOND_AUCTION_TABLE_KEY,
            new AuctionBlock(AbstractBlock.Settings.create().registryKey(DIAMOND_AUCTION_TABLE_KEY).nonOpaque().strength(4.0f).sounds(net.minecraft.sound.BlockSoundGroup.METAL)));

    public static final RegistryKey<Block> OBSIDIAN_AUCTION_TABLE_KEY = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(ShopMod.MOD_ID, "obsidian_auction_table"));
    public static final Block OBSIDIAN_AUCTION_TABLE = registerBlock("obsidian_auction_table", OBSIDIAN_AUCTION_TABLE_KEY,
            new AuctionBlock(AbstractBlock.Settings.create().registryKey(OBSIDIAN_AUCTION_TABLE_KEY).nonOpaque().strength(10.0f).sounds(net.minecraft.sound.BlockSoundGroup.STONE)));

    public static final RegistryKey<Block> NETHERITE_AUCTION_TABLE_KEY = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(ShopMod.MOD_ID, "netherite_auction_table"));
    public static final Block NETHERITE_AUCTION_TABLE = registerBlock("netherite_auction_table", NETHERITE_AUCTION_TABLE_KEY,
            new AuctionBlock(AbstractBlock.Settings.create().registryKey(NETHERITE_AUCTION_TABLE_KEY).nonOpaque().strength(15.0f).sounds(net.minecraft.sound.BlockSoundGroup.NETHERITE)));

    private static Block registerBlock(String name, RegistryKey<Block> key, Block block) {
        RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(ShopMod.MOD_ID, name));
        registerBlockItem(name, itemKey, block);
        return Registry.register(Registries.BLOCK, key, block);
    }

    private static Item registerBlockItem(String name, RegistryKey<Item> key, Block block) {
        return Registry.register(Registries.ITEM, key,
                new BlockItem(block, new Item.Settings().registryKey(key)));
    }

    public static void registerModBlocks() {
        ShopMod.LOGGER.info("Registering ModBlocks for " + ShopMod.MOD_ID);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(entries -> {
            entries.add(WOODEN_AUCTION_TABLE);
            entries.add(IRON_AUCTION_TABLE);
            entries.add(GOLDEN_AUCTION_TABLE);
            entries.add(DIAMOND_AUCTION_TABLE);
            entries.add(OBSIDIAN_AUCTION_TABLE);
            entries.add(NETHERITE_AUCTION_TABLE);
        });
    }
}

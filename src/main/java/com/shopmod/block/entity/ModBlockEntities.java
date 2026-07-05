package com.shopmod.block.entity;

import com.shopmod.ShopMod;
import com.shopmod.block.ModBlocks;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModBlockEntities {
    public static final BlockEntityType<AuctionBlockEntity> AUCTION_BLOCK_ENTITY =
            Registry.register(Registries.BLOCK_ENTITY_TYPE, Identifier.of(ShopMod.MOD_ID, "auction_block_entity"),
                    FabricBlockEntityTypeBuilder.create(AuctionBlockEntity::new,
                            ModBlocks.WOODEN_AUCTION_TABLE,
                            ModBlocks.IRON_AUCTION_TABLE,
                            ModBlocks.GOLDEN_AUCTION_TABLE,
                            ModBlocks.DIAMOND_AUCTION_TABLE,
                            ModBlocks.OBSIDIAN_AUCTION_TABLE,
                            ModBlocks.NETHERITE_AUCTION_TABLE).build());

    public static void registerBlockEntities() {
        ShopMod.LOGGER.info("Registering Block Entities for " + ShopMod.MOD_ID);
    }
}

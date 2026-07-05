package com.shopmod.client;

import com.shopmod.ShopMod;
import com.shopmod.block.ModBlocks;
import com.shopmod.block.screen.ModScreenHandlers;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.RenderLayer;

public class ShopModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ShopMod.LOGGER.info("Initializing Shop Mod Client");
        
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WOODEN_AUCTION_TABLE, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.IRON_AUCTION_TABLE, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.GOLDEN_AUCTION_TABLE, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.DIAMOND_AUCTION_TABLE, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.OBSIDIAN_AUCTION_TABLE, RenderLayer.getCutout());
        BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.NETHERITE_AUCTION_TABLE, RenderLayer.getCutout());
        
        HandledScreens.register(ModScreenHandlers.AUCTION_BLOCK_SCREEN_HANDLER, AuctionBlockScreen::new);
    }
}

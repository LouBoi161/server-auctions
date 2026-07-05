package com.shopmod.network;

import com.shopmod.ShopMod;
import com.shopmod.block.entity.AuctionBlockEntity;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.network.ServerPlayerEntity;

public class ModNetworking {

    public static void register() {
        ShopMod.LOGGER.info("Registering Networking for " + ShopMod.MOD_ID);

        // Register Payload
        PayloadTypeRegistry.playC2S().register(SetPricePayload.ID, SetPricePayload.CODEC);

        // Register Receiver
        ServerPlayNetworking.registerGlobalReceiver(SetPricePayload.ID, (payload, context) -> {
            context.player().server.execute(() -> {
                ServerPlayerEntity player = context.player();
                BlockEntity be = player.getWorld().getBlockEntity(payload.pos());
                
                if (be instanceof AuctionBlockEntity auctionBlock) {
                    // Check if player is owner
                    if (player.getUuid().equals(auctionBlock.getOwner())) {
                        if (payload.price() >= 0) {
                            auctionBlock.setPrice(payload.slot(), payload.price());
                        }
                    } else {
                        ShopMod.LOGGER.warn("Player {} tried to set price on auction block they don't own at {}", player.getName().getString(), payload.pos());
                    }
                }
            });
        });
    }
}

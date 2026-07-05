package com.shopmod.block.screen;

import com.shopmod.ShopMod;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;

public class ModScreenHandlers {
    public static final ScreenHandlerType<AuctionBlockScreenHandler> AUCTION_BLOCK_SCREEN_HANDLER =
            Registry.register(Registries.SCREEN_HANDLER, Identifier.of(ShopMod.MOD_ID, "auction_block"),
                    new ExtendedScreenHandlerType<>(AuctionBlockScreenHandler::new, AuctionBlockData.PACKET_CODEC));

    public static void registerAllScreenHandlers() {
        ShopMod.LOGGER.info("Registering Screen Handlers for " + ShopMod.MOD_ID);
    }
}

package com.shopmod;

import com.shopmod.block.ModBlocks;
import com.shopmod.block.entity.ModBlockEntities;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ShopMod implements ModInitializer {
    public static final String MOD_ID = "shopmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
		ShopMod.LOGGER.info("Initializing Shop Mod");
		
		// PriceConfig is loaded per-world when the server starts (see SERVER_STARTING below)
		
		ModBlocks.registerModBlocks();
		ModBlockEntities.registerBlockEntities();
		com.shopmod.block.screen.ModScreenHandlers.registerAllScreenHandlers();
		com.shopmod.network.ModNetworking.register();
		
		CommandRegister.register();

        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (blockEntity instanceof com.shopmod.block.entity.AuctionBlockEntity auctionBlockEntity) {
                if (auctionBlockEntity.getOwner() != null && !auctionBlockEntity.getOwner().equals(player.getUuid()) && !player.hasPermissionLevel(2)) {
                    player.sendMessage(Text.literal("§cYou can only break your own Auction Table!"), true);
                    return false;
                }
            }
            return true;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayerEntity deadPlayer) {
                double bounty = BountyManager.getBounty(deadPlayer.getUuid());
                if (bounty > 0) {
                    if (damageSource.getAttacker() instanceof ServerPlayerEntity killer) {
                        if (!killer.getUuid().equals(deadPlayer.getUuid())) {
                            EconomyManager.addBalance(killer.getUuid(), bounty);
                            BountyManager.setBounty(deadPlayer.getUuid(), 0.0);
                            deadPlayer.getServer().getPlayerManager().broadcast(
                                Text.literal("§6[Bounty] §a" + killer.getGameProfile().getName() + " §7claimed the bounty of §f$" + 
                                             String.format(java.util.Locale.US, "%.2f", bounty) + " §7on §c" + deadPlayer.getGameProfile().getName() + "§7!"),
                                false
                            );
                        }
                    }
                }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            AuctionManager.tick(server);
        });

        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            double offlineAmount = OfflineEarningsManager.claimEarnings(player.getUuid());
            if (offlineAmount > 0.0) {
                player.sendMessage(Text.literal(String.format(java.util.Locale.US, 
                    "§a§lWelcome back! §eYour Bazaar Tables / Auctions earned §f$%.2f §ewhile you were offline!", 
                    offlineAmount)), false);
            }
        });

        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            EconomyManager.load(server);
            StatsManager.load(server);
            PriceConfig.load(server);
            AuctionManager.load(server);
            BountyManager.load(server);
            PostboxManager.load(server);
            OfflineEarningsManager.load(server);
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            EconomyManager.save();
            StatsManager.save();
            AuctionManager.save(server);
            BountyManager.save();
            PostboxManager.save(server);
            OfflineEarningsManager.save();
        });
    }
}

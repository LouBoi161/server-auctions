package com.shopmod;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import java.util.UUID;

public class CommandRegister {

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            
            // /price
            dispatcher.register(CommandManager.literal("price")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    ItemStack handStack = player.getMainHandStack();
                    if (handStack.isEmpty()) {
                        player.sendMessage(Text.literal("§cYou must hold an item to check its price!"), false);
                        return 0;
                    }
                    
                    net.minecraft.item.Item item = handStack.getItem();
                    double singlePrice = PriceConfig.getPrice(item);
                    if (singlePrice <= 0.0) {
                        player.sendMessage(Text.literal("§cThis item cannot be sold!"), false);
                        return 0;
                    }
                    
                    double handPrice = singlePrice * handStack.getCount();
                    double stackPrice = singlePrice * handStack.getMaxCount();
                    
                    int totalInInventory = 0;
                    for (int i = 0; i < player.getInventory().size(); i++) {
                        ItemStack invStack = player.getInventory().getStack(i);
                        if (!invStack.isEmpty() && invStack.isOf(item)) {
                            totalInInventory += invStack.getCount();
                        }
                    }
                    double totalInventoryPrice = singlePrice * totalInInventory;
                    
                    // Find cheapest auction unit price
                    double cheapestAuctionUnit = -1.0;
                    for (AuctionManager.AuctionItem auction : AuctionManager.getAuctions()) {
                        if (auction.stack.isOf(item)) {
                            double unitPrice = auction.price / auction.stack.getCount();
                            if (cheapestAuctionUnit < 0 || unitPrice < cheapestAuctionUnit) {
                                cheapestAuctionUnit = unitPrice;
                            }
                        }
                    }
                    
                    String cheapestAuctionStr = cheapestAuctionUnit >= 0 
                        ? String.format("$%.2f", cheapestAuctionUnit) 
                        : "None";
                    
                    player.sendMessage(Text.literal("§e--- Price Info for " + handStack.getName().getString() + " ---"), false);
                    player.sendMessage(Text.literal(String.format("§aSingle item: §f$%.2f", singlePrice)), false);
                    player.sendMessage(Text.literal(String.format("§aIn hand (%d): §f$%.2f", handStack.getCount(), handPrice)), false);
                    player.sendMessage(Text.literal(String.format("§aFull stack (%d): §f$%.2f", handStack.getMaxCount(), stackPrice)), false);
                    player.sendMessage(Text.literal(String.format("§aAll in inventory (%d): §f$%.2f", totalInInventory, totalInventoryPrice)), false);
                    player.sendMessage(Text.literal("§aCheapest Auction (unit price): §f" + cheapestAuctionStr), false);
                    return 1;
                })
                .then(CommandManager.literal("set")
                    .requires(source -> source.hasPermissionLevel(2)) // Require OP level 2+
                    .then(CommandManager.argument("item", net.minecraft.command.argument.ItemStackArgumentType.itemStack(registryAccess))
                        .then(CommandManager.argument("price", DoubleArgumentType.doubleArg(0.0))
                            .executes(context -> {
                                net.minecraft.command.argument.ItemStackArgument itemArg = net.minecraft.command.argument.ItemStackArgumentType.getItemStackArgument(context, "item");
                                double price = DoubleArgumentType.getDouble(context, "price");
                                net.minecraft.item.Item item = itemArg.getItem();
                                
                                PriceConfig.setPrice(item, price);
                                
                                String itemName = item.getName().getString();
                                context.getSource().sendFeedback(() -> Text.literal("§aSet single item price of §e" + itemName + " §ato §f$" + price), true);
                                return 1;
                            })
                        )
                    )
                )
                .then(CommandManager.literal("notset")
                    .requires(source -> source.hasPermissionLevel(2)) // Require OP level 2+
                    .then(CommandManager.argument("price", DoubleArgumentType.doubleArg(0.0))
                        .executes(context -> {
                            double price = DoubleArgumentType.getDouble(context, "price");
                            PriceConfig.setDefaultFallbackPrice(price);
                            context.getSource().sendFeedback(() -> Text.literal("§aSet fallback price for items with no price set to §f$" + String.format(java.util.Locale.US, "%.2f", price)), true);
                            return 1;
                        })
                    )
                )
            );

            // /balance
            dispatcher.register(CommandManager.literal("balance")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    double balance = EconomyManager.getBalance(player.getUuid());
                    player.sendMessage(Text.literal("§aYour balance: §f$" + String.format(java.util.Locale.US, "%.2f", balance)), false);
                    return 1;
                })
                .then(CommandManager.literal("stats")
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        StatsManager.PlayerStats pStats = StatsManager.getStats(player.getUuid());
                        
                        player.sendMessage(Text.literal("§6--- Financial Stats ---"), false);
                        player.sendMessage(Text.literal("§eEarnings:"), false);
                        player.sendMessage(Text.literal(String.format(java.util.Locale.US, "  §aSell Box: §f$%.2f", pStats.earnedSell)), false);
                        player.sendMessage(Text.literal(String.format(java.util.Locale.US, "  §aAuctions: §f$%.2f", pStats.earnedAuction)), false);
                        player.sendMessage(Text.literal(String.format(java.util.Locale.US, "  §aAuction Blocks: §f$%.2f", pStats.earnedAuctionBlock)), false);
                        
                        player.sendMessage(Text.literal("§eExpenditures:"), false);
                        player.sendMessage(Text.literal(String.format(java.util.Locale.US, "  §cAuctions: §f$%.2f", pStats.spentAuction)), false);
                        player.sendMessage(Text.literal(String.format(java.util.Locale.US, "  §cAuction Blocks: §f$%.2f", pStats.spentAuctionBlock)), false);
                        return 1;
                    })
                )
                .then(CommandManager.literal("give")
                    .requires(source -> source.hasPermissionLevel(2)) // Require admin permissions (OP level 2+)
                    .then(CommandManager.argument("player", net.minecraft.command.argument.EntityArgumentType.player())
                        .then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0.01))
                            .executes(context -> {
                                ServerPlayerEntity targetPlayer = net.minecraft.command.argument.EntityArgumentType.getPlayer(context, "player");
                                double amount = DoubleArgumentType.getDouble(context, "amount");
                                EconomyManager.addBalance(targetPlayer.getUuid(), amount);
                                context.getSource().sendFeedback(() -> Text.literal("§aGave §f$" + String.format(java.util.Locale.US, "%.2f", amount) + " §ato player §f" + targetPlayer.getGameProfile().getName()), true);
                                targetPlayer.sendMessage(Text.literal("§aYou received §f$" + String.format(java.util.Locale.US, "%.2f", amount) + " §afrom an administrator!"), false);
                                return 1;
                            })
                        )
                    )
                )
                .then(CommandManager.literal("set")
                    .requires(source -> source.hasPermissionLevel(2)) // Require admin permissions (OP level 2+)
                    .then(CommandManager.argument("player", net.minecraft.command.argument.EntityArgumentType.player())
                        .then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0.0))
                            .executes(context -> {
                                ServerPlayerEntity targetPlayer = net.minecraft.command.argument.EntityArgumentType.getPlayer(context, "player");
                                double amount = DoubleArgumentType.getDouble(context, "amount");
                                EconomyManager.setBalance(targetPlayer.getUuid(), amount);
                                context.getSource().sendFeedback(() -> Text.literal("§aSet balance of §f" + targetPlayer.getGameProfile().getName() + " §ato §f$" + String.format(java.util.Locale.US, "%.2f", amount)), true);
                                targetPlayer.sendMessage(Text.literal("§aYour balance has been set to §f$" + String.format(java.util.Locale.US, "%.2f", amount) + " §aby an administrator!"), false);
                                return 1;
                            })
                        )
                    )
                )
                .then(CommandManager.literal("list")
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        net.minecraft.server.MinecraftServer server = context.getSource().getServer();
                        
                        // Get all balances and sort them descending
                        java.util.List<java.util.Map.Entry<java.util.UUID, Double>> sorted = new java.util.ArrayList<>(EconomyManager.getAllBalances().entrySet());
                        sorted.sort((e1, e2) -> Double.compare(e2.getValue(), e1.getValue()));
                        
                        player.sendMessage(Text.literal("§6--- Top 10 Balances ---"), false);
                        
                        int limit = Math.min(10, sorted.size());
                        for (int i = 0; i < limit; i++) {
                            java.util.Map.Entry<java.util.UUID, Double> entry = sorted.get(i);
                            java.util.UUID uuid = entry.getKey();
                            double bal = entry.getValue();
                            
                            String name = "Unknown";
                            ServerPlayerEntity onlinePlayer = server.getPlayerManager().getPlayer(uuid);
                            if (onlinePlayer != null) {
                                name = onlinePlayer.getGameProfile().getName();
                            } else {
                                java.util.Optional<com.mojang.authlib.GameProfile> cached = server.getUserCache().getByUuid(uuid);
                                if (cached.isPresent()) {
                                    name = cached.get().getName();
                                }
                            }
                            
                            player.sendMessage(Text.literal(String.format("§e%d. §a%s§7: §f$%.2f", (i + 1), name, bal)), false);
                        }
                        
                        // Find self rank
                        int selfRank = -1;
                        for (int i = 0; i < sorted.size(); i++) {
                            if (sorted.get(i).getKey().equals(player.getUuid())) {
                                selfRank = i + 1;
                                break;
                            }
                        }
                        
                        double selfBalance = EconomyManager.getBalance(player.getUuid());
                        if (selfRank == -1) {
                            player.sendMessage(Text.literal(String.format("§6Your rank§7: §eUnranked §7(§a%s§7: §f$%.2f§7)", player.getGameProfile().getName(), selfBalance)), false);
                        } else {
                            player.sendMessage(Text.literal(String.format("§6Your rank§7: §e#%d §7(§a%s§7: §f$%.2f§7)", selfRank, player.getGameProfile().getName(), selfBalance)), false);
                        }
                        
                        return 1;
                    })
                )
            );

            // /pay <player> <amount>
            dispatcher.register(CommandManager.literal("pay")
                .then(CommandManager.argument("player", net.minecraft.command.argument.EntityArgumentType.player())
                    .then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0.01))
                        .executes(context -> {
                            ServerPlayerEntity sender = context.getSource().getPlayerOrThrow();
                            ServerPlayerEntity receiver = net.minecraft.command.argument.EntityArgumentType.getPlayer(context, "player");
                            double amount = DoubleArgumentType.getDouble(context, "amount");

                            if (sender.getUuid().equals(receiver.getUuid())) {
                                sender.sendMessage(Text.literal("§cYou cannot pay yourself!"), false);
                                return 0;
                            }

                            if (!EconomyManager.hasBalance(sender.getUuid(), amount)) {
                                sender.sendMessage(Text.literal("§cYou do not have enough money!"), false);
                                return 0;
                            }

                            EconomyManager.removeBalance(sender.getUuid(), amount);
                            EconomyManager.addBalance(receiver.getUuid(), amount);

                            sender.sendMessage(Text.literal("§aYou paid §f$" + String.format(java.util.Locale.US, "%.2f", amount) + " §ato §f" + receiver.getGameProfile().getName() + "§a!"), false);
                            receiver.sendMessage(Text.literal("§aYou received §f$" + String.format(java.util.Locale.US, "%.2f", amount) + " §afrom §f" + sender.getGameProfile().getName() + "§a!"), false);
                            return 1;
                        })
                    )
                )
            );

            // /sell
            dispatcher.register(CommandManager.literal("sell")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    GuiManager.openSellMenu(player);
                    return 1;
                })
                .then(CommandManager.argument("price", DoubleArgumentType.doubleArg(0.1))
                    .then(CommandManager.argument("target", net.minecraft.command.argument.EntityArgumentType.player())
                        .executes(context -> {
                            ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                            double price = DoubleArgumentType.getDouble(context, "price");
                            ServerPlayerEntity targetPlayer = net.minecraft.command.argument.EntityArgumentType.getPlayer(context, "target");
                            ItemStack handItem = player.getMainHandStack();
                            
                            if (handItem.isEmpty()) {
                                player.sendMessage(Text.literal("§cYou must hold an item in your main hand to sell it!"), false);
                                return 0;
                            }

                            if (price <= 0) {
                                player.sendMessage(Text.literal("§cPrice must be greater than 0!"), false);
                                return 0;
                            }

                            if (player.getUuid().equals(targetPlayer.getUuid())) {
                                player.sendMessage(Text.literal("§cYou cannot list a private auction for yourself!"), false);
                                return 0;
                            }

                            // Add to auction manager (private, targetPlayer = targetPlayer.getUuid())
                            AuctionManager.addAuction(context.getSource().getServer(), player.getUuid(), handItem, price, targetPlayer.getUuid());
                            
                            // Remove item from hand
                            player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, ItemStack.EMPTY);
                            
                            player.sendMessage(Text.literal("§aSuccessfully listed item privately for §f" + targetPlayer.getGameProfile().getName() + " §afor §f$" + String.format(java.util.Locale.US, "%.2f", price)), false);
                            targetPlayer.sendMessage(Text.literal("§a" + player.getGameProfile().getName() + " §ahas listed an item privately for you on the auction house! Type §f/auction §ato buy it."), false);
                            return 1;
                        })
                    )
                )
            );

            // /auction
            dispatcher.register(CommandManager.literal("auction")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    GuiManager.openAuctionHouse(player, 0, "");
                    return 1;
                })
                .then(CommandManager.literal("sell")
                    .then(CommandManager.argument("price", DoubleArgumentType.doubleArg(0.1))
                        .executes(context -> {
                            ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                            double price = DoubleArgumentType.getDouble(context, "price");
                            ItemStack handItem = player.getMainHandStack();
                            
                            if (handItem.isEmpty()) {
                                player.sendMessage(Text.literal("§cYou must hold an item in your main hand to sell it!"), false);
                                return 0;
                            }

                            if (price <= 0) {
                                player.sendMessage(Text.literal("§cPrice must be greater than 0!"), false);
                                return 0;
                            }

                            // Add to auction manager (public, targetPlayer = null)
                            AuctionManager.addAuction(context.getSource().getServer(), player.getUuid(), handItem, price, null);
                            
                            // Remove item from hand
                            player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, ItemStack.EMPTY);
                            
                            player.sendMessage(Text.literal("§aSuccessfully listed item on the auction house for §f$" + String.format(java.util.Locale.US, "%.2f", price)), false);
                            return 1;
                        })
                    )
                )
                .then(CommandManager.literal("startbid")
                    .then(CommandManager.argument("startingPrice", DoubleArgumentType.doubleArg(0.01))
                        .executes(context -> {
                            ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                            double startingPrice = DoubleArgumentType.getDouble(context, "startingPrice");
                            ItemStack handItem = player.getMainHandStack();
                            
                            if (handItem.isEmpty()) {
                                player.sendMessage(Text.literal("§cYou must hold an item in your main hand to list it!"), false);
                                return 0;
                            }
                            
                            AuctionManager.addBiddingAuction(context.getSource().getServer(), player.getUuid(), handItem, startingPrice, 300);
                            player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, ItemStack.EMPTY);
                            
                            player.sendMessage(Text.literal("§aSuccessfully listed item for bidding starting at §f$" + String.format(java.util.Locale.US, "%.2f", startingPrice) + " §afor 5 minutes!"), false);
                            return 1;
                        })
                        .then(CommandManager.argument("durationSeconds", com.mojang.brigadier.arguments.IntegerArgumentType.integer(10))
                            .executes(context -> {
                                ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                                double startingPrice = DoubleArgumentType.getDouble(context, "startingPrice");
                                int duration = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "durationSeconds");
                                ItemStack handItem = player.getMainHandStack();
                                
                                if (handItem.isEmpty()) {
                                    player.sendMessage(Text.literal("§cYou must hold an item in your main hand to list it!"), false);
                                    return 0;
                                }
                                
                                AuctionManager.addBiddingAuction(context.getSource().getServer(), player.getUuid(), handItem, startingPrice, duration);
                                player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, ItemStack.EMPTY);
                                
                                player.sendMessage(Text.literal("§aSuccessfully listed item for bidding starting at §f$" + String.format(java.util.Locale.US, "%.2f", startingPrice) + " §afor " + duration + " seconds!"), false);
                                return 1;
                            })
                        )
                    )
                )
                .then(CommandManager.literal("claim")
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        GuiManager.openPostbox(player);
                        return 1;
                    })
                )
                .then(CommandManager.literal("claimall")
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        claimAllMail(player);
                        return 1;
                    })
                )
                .then(CommandManager.argument("query", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        String query = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "query");
                        GuiManager.openAuctionHouse(player, 0, query);
                        return 1;
                    })
                )
            );

            // /bid
            dispatcher.register(CommandManager.literal("bid")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    GuiManager.openBiddingHouse(player, 0);
                    return 1;
                })
                .then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0.01))
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        double amount = DoubleArgumentType.getDouble(context, "amount");
                        
                        UUID selectedAuctionId = AuctionManager.getSelectedBid(player.getUuid());
                        if (selectedAuctionId == null) {
                            player.sendMessage(Text.literal("§cYou haven't selected an auction to bid on! Open the bidding house (/bid) and click an item first."), false);
                            return 0;
                        }
                        
                        AuctionManager.AuctionItem auction = AuctionManager.getAuction(selectedAuctionId);
                        if (auction == null || !auction.isBidding) {
                            player.sendMessage(Text.literal("§cThis bidding auction is no longer active!"), false);
                            return 0;
                        }
                        
                        if (System.currentTimeMillis() >= auction.bidEndTime) {
                            player.sendMessage(Text.literal("§cThis bidding auction has already ended!"), false);
                            return 0;
                        }
                        
                        if (player.getUuid().equals(auction.seller)) {
                            player.sendMessage(Text.literal("§cYou cannot bid on your own auction!"), false);
                            return 0;
                        }
                        
                        double minBid = auction.highestBid > 0 ? auction.highestBid + 0.01 : auction.price;
                        if (amount < minBid) {
                            player.sendMessage(Text.literal("§cYour bid must be at least §f$" + String.format(java.util.Locale.US, "%.2f", minBid)), false);
                            return 0;
                        }
                        
                        if (!EconomyManager.hasBalance(player.getUuid(), amount)) {
                            player.sendMessage(Text.literal("§cYou do not have enough money!"), false);
                            return 0;
                        }
                        
                        // Deduct money from new bidder
                        EconomyManager.removeBalance(player.getUuid(), amount);
                        
                        // Refund the previous bidder
                        if (auction.highestBidder != null && auction.highestBid > 0) {
                            EconomyManager.addBalance(auction.highestBidder, auction.highestBid);
                            ServerPlayerEntity prevBidder = player.server.getPlayerManager().getPlayer(auction.highestBidder);
                            if (prevBidder != null) {
                                double nextBid = amount + 0.01;
                                net.minecraft.text.MutableText msg = Text.literal("§eYou have been outbid on §f" + auction.stack.getName().getString() + "§e! Refunded §f$" + String.format(java.util.Locale.US, "%.2f", auction.highestBid) + " ")
                                    .append(Text.literal("§a§l[REBID $" + String.format(java.util.Locale.US, "%.2f", nextBid) + "]")
                                        .styled(style -> style.withClickEvent(new net.minecraft.text.ClickEvent(net.minecraft.text.ClickEvent.Action.RUN_COMMAND, "/bid " + String.format(java.util.Locale.US, "%.2f", nextBid))))
                                    );
                                prevBidder.sendMessage(msg, false);
                            }
                        }
                        
                        // Update auction state
                        auction.highestBid = amount;
                        auction.highestBidder = player.getUuid();
                        
                        long timeLeftMs = auction.bidEndTime - System.currentTimeMillis();
                        if (timeLeftMs < 30000L) {
                            auction.bidEndTime += 30000L;
                            auction.warned10Sec = false;
                            auction.warned1Min = false;
                            player.sendMessage(Text.literal("§e[Sniper Protection] Auction extended by 30 seconds!"), false);
                            
                            ServerPlayerEntity sellerPlayer = player.server.getPlayerManager().getPlayer(auction.seller);
                            if (sellerPlayer != null) {
                                sellerPlayer.sendMessage(Text.literal("§e[Sniper Protection] Your auction for §f" + auction.stack.getName().getString() + " §ewas extended by 30 seconds!"), false);
                            }
                        }
                        
                        AuctionManager.save(player.server);
                        
                        player.sendMessage(Text.literal("§aSuccessfully placed bid of §f$" + String.format(java.util.Locale.US, "%.2f", amount) + " §aon §f" + auction.stack.getName().getString() + "§a!"), false);
                        
                        // Notify seller
                        ServerPlayerEntity sellerPlayer = player.server.getPlayerManager().getPlayer(auction.seller);
                        if (sellerPlayer != null) {
                            sellerPlayer.sendMessage(Text.literal("§aPlayer §f" + player.getGameProfile().getName() + " §abid §f$" + String.format(java.util.Locale.US, "%.2f", amount) + " §aon your auction!"), false);
                        }
                        
                        return 1;
                    })
                )
                .then(CommandManager.argument("query", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        String query = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "query");
                        GuiManager.openBiddingHouse(player, 0, query, false, "All");
                        return 1;
                    })
                )
            );

            // /postbox
            dispatcher.register(CommandManager.literal("postbox")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    GuiManager.openPostbox(player);
                    return 1;
                })
                .then(CommandManager.literal("claimall")
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        claimAllMail(player);
                        return 1;
                    })
                )
            );

            // /bounty
            dispatcher.register(CommandManager.literal("bounty")
                .then(CommandManager.literal("list")
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        net.minecraft.server.MinecraftServer server = context.getSource().getServer();
                        
                        java.util.List<java.util.Map.Entry<java.util.UUID, Double>> sorted = new java.util.ArrayList<>(BountyManager.getAllBounties().entrySet());
                        sorted.sort((e1, e2) -> Double.compare(e2.getValue(), e1.getValue()));
                        
                        player.sendMessage(Text.literal("§6--- Active Bounties ---"), false);
                        boolean hasBounties = false;
                        for (java.util.Map.Entry<java.util.UUID, Double> entry : sorted) {
                            java.util.UUID uuid = entry.getKey();
                            double amount = entry.getValue();
                            if (amount <= 0) continue;
                            hasBounties = true;
                            
                            String name = "Unknown";
                            ServerPlayerEntity onlinePlayer = server.getPlayerManager().getPlayer(uuid);
                            if (onlinePlayer != null) {
                                name = onlinePlayer.getGameProfile().getName();
                            } else {
                                java.util.Optional<com.mojang.authlib.GameProfile> cached = server.getUserCache().getByUuid(uuid);
                                if (cached.isPresent()) {
                                    name = cached.get().getName();
                                }
                            }
                            player.sendMessage(Text.literal(String.format("§e%s§7: §f$%.2f", name, amount)), false);
                        }
                        if (!hasBounties) {
                            player.sendMessage(Text.literal("§7No active bounties!"), false);
                        }
                        return 1;
                    })
                )
                .then(CommandManager.argument("player", net.minecraft.command.argument.EntityArgumentType.player())
                    .then(CommandManager.argument("amount", DoubleArgumentType.doubleArg(0.01))
                        .executes(context -> {
                            ServerPlayerEntity sender = context.getSource().getPlayerOrThrow();
                            ServerPlayerEntity target = net.minecraft.command.argument.EntityArgumentType.getPlayer(context, "player");
                            double amount = DoubleArgumentType.getDouble(context, "amount");
                            
                            if (sender.getUuid().equals(target.getUuid())) {
                                sender.sendMessage(Text.literal("§cYou cannot put a bounty on yourself!"), false);
                                return 0;
                            }
                            
                            if (!EconomyManager.hasBalance(sender.getUuid(), amount)) {
                                sender.sendMessage(Text.literal("§cYou do not have enough money!"), false);
                                return 0;
                            }
                            
                            EconomyManager.removeBalance(sender.getUuid(), amount);
                            BountyManager.addBounty(target.getUuid(), amount);
                            
                            sender.getServer().getPlayerManager().broadcast(
                                Text.literal("§6[Bounty] §a" + sender.getGameProfile().getName() + " §7placed a bounty of §f$" + 
                                             String.format(java.util.Locale.US, "%.2f", amount) + " §7on §c" + target.getGameProfile().getName() + "§7!"),
                                false
                            );
                            return 1;
                        })
                    )
                )
            );

            // /shop and /shop help
            dispatcher.register(CommandManager.literal("shop")
                .executes(context -> {
                    sendHelpMessage(context.getSource().getPlayerOrThrow());
                    return 1;
                })
                .then(CommandManager.literal("help")
                    .executes(context -> {
                        sendHelpMessage(context.getSource().getPlayerOrThrow());
                        return 1;
                    })
                )
            );
        });
    }

    private static void sendHelpMessage(ServerPlayerEntity player) {
        player.sendMessage(Text.literal("§6--- Shop Mod Help ---"), false);
        player.sendMessage(Text.literal("§e/shop help §7- Shows this help page"), false);
        player.sendMessage(Text.literal("§e/price §7- Shows price info of the item in hand"), false);
        if (player.hasPermissionLevel(2)) {
            player.sendMessage(Text.literal("§e/price set <item> <price> §7- Sets global item price (OP)"), false);
            player.sendMessage(Text.literal("§e/price notset <price> §7- Sets fallback price for items with no price set (OP)"), false);
        }
        player.sendMessage(Text.literal("§e/balance §7- Shows your balance"), false);
        player.sendMessage(Text.literal("§e/balance list §7- Shows top 10 players and your rank"), false);
        player.sendMessage(Text.literal("§e/balance stats §7- Shows your earning and spending stats"), false);
        if (player.hasPermissionLevel(2)) {
            player.sendMessage(Text.literal("§e/balance give <player> <amount> §7- Gives money to a player (OP)"), false);
        }
        player.sendMessage(Text.literal("§e/pay <player> <amount> §7- Sends money to a player"), false);
        player.sendMessage(Text.literal("§e/sell §7- Opens the shop/sell GUI"), false);
        player.sendMessage(Text.literal("§e/sell <price> <player> §7- Lists item in hand privately on auction house"), false);
        player.sendMessage(Text.literal("§e/auction §7- Opens the public auction house GUI"), false);
        player.sendMessage(Text.literal("§e/auction sell <price> §7- Lists item in hand on the auction house"), false);
        player.sendMessage(Text.literal("§e/auction startbid <price> [seconds] §7- Start a bidding auction"), false);
        player.sendMessage(Text.literal("§e/auction claim §7- Opens your postbox to claim expired/won items"), false);
        player.sendMessage(Text.literal("§e/auction claimall §7- Claims all items from your postbox"), false);
        player.sendMessage(Text.literal("§e/postbox §7- Opens your postbox"), false);
        player.sendMessage(Text.literal("§e/postbox claimall §7- Claims all items from your postbox"), false);
        player.sendMessage(Text.literal("§e/bid §7- Opens the bidding menu"), false);
        player.sendMessage(Text.literal("§e/bid <amount> §7- Place a bid on the selected item"), false);
        player.sendMessage(Text.literal("§e/bounty <player> <amount> §7- Place a bounty on a player"), false);
        player.sendMessage(Text.literal("§e/bounty list §7- List all active bounties"), false);
    }

    private static void claimAllMail(ServerPlayerEntity player) {
        java.util.List<ItemStack> mail = new java.util.ArrayList<>(PostboxManager.getMail(player.getUuid()));
        if (mail.isEmpty()) {
            player.sendMessage(Text.literal("§cYour postbox is empty!"), false);
            return;
        }

        for (ItemStack stack : mail) {
            player.getInventory().offerOrDrop(stack);
        }

        PostboxManager.clearMail(player.server, player.getUuid());
        player.sendMessage(Text.literal("§aSuccessfully claimed all §f" + mail.size() + " §aitems from your /postbox!"), false);
        player.playSoundToPlayer(net.minecraft.sound.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, net.minecraft.sound.SoundCategory.PLAYERS, 1.0f, 1.0f);
    }
}

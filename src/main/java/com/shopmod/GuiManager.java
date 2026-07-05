package com.shopmod;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

import java.util.List;

public class GuiManager {

    public static void openSellMenu(ServerPlayerEntity player) {
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, playerInventory, playerEntity) -> {
            SimpleInventory inventory = new SimpleInventory(27);
            return new GenericContainerScreenHandler(ScreenHandlerType.GENERIC_9X3, syncId, playerInventory, inventory, 3) {
                @Override
                public void onClosed(PlayerEntity playerEntity) {
                    super.onClosed(playerEntity);
                    if (playerEntity.getWorld().isClient) return;

                    double totalEarned = 0.0;
                    for (int i = 0; i < inventory.size(); i++) {
                        ItemStack stack = inventory.getStack(i);
                        if (!stack.isEmpty()) {
                            double price = PriceConfig.getPrice(stack.getItem());
                            if (price > 0) {
                                totalEarned += price * stack.getCount();
                                inventory.setStack(i, ItemStack.EMPTY);
                            } else {
                                // Give back item if not sellable
                                playerEntity.getInventory().offerOrDrop(stack);
                                inventory.setStack(i, ItemStack.EMPTY);
                            }
                        }
                    }

                    if (totalEarned > 0) {
                        EconomyManager.addBalance(playerEntity.getUuid(), totalEarned);
                        StatsManager.addEarnedSell(playerEntity.getUuid(), totalEarned);
                        playerEntity.sendMessage(Text.literal("§aYou sold items for §f$" + String.format(java.util.Locale.US, "%.2f", totalEarned) + "§a!"), false);
                        playerEntity.playSoundToPlayer(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1.0f, 1.0f);
                    }
                }
            };
        }, Text.literal("Sell Box")));
    }

    private static final String[] CATEGORIES = {"All", "Weapons & Armor", "Tools", "Blocks", "Food", "Misc"};

    public static void openAuctionHouse(ServerPlayerEntity player) {
        openAuctionHouse(player, 0, "", false, "All");
    }

    public static void openAuctionHouse(ServerPlayerEntity player, int page, String searchQuery) {
        openAuctionHouse(player, page, searchQuery, false, "All");
    }

    public static void openAuctionHouse(ServerPlayerEntity player, int page, String searchQuery, boolean ownOnly) {
        openAuctionHouse(player, page, searchQuery, ownOnly, "All");
    }

    public static void openAuctionHouse(ServerPlayerEntity player, int page, String searchQuery, boolean ownOnly, String category) {
        net.minecraft.server.MinecraftServer server = player.server;
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, playerInventory, playerEntity) -> {
            SimpleInventory inventory = new SimpleInventory(54);
            List<AuctionManager.AuctionItem> visibleAuctions = new java.util.ArrayList<>();
            
            String queryLower = searchQuery.toLowerCase().trim();
            for (AuctionManager.AuctionItem auction : AuctionManager.getAuctions()) {
                if (auction.isBidding) continue; // Skip bidding items in main auction house
                
                boolean isSeller = auction.seller.equals(player.getUuid());
                boolean isTarget = auction.targetPlayer == null || auction.targetPlayer.equals(player.getUuid());
                
                if (ownOnly && !isSeller) {
                    continue;
                }
                
                if (!category.equals("All") && !getItemCategory(auction.stack).equals(category)) {
                    continue;
                }
                
                if (isSeller || isTarget) {
                    if (queryLower.isEmpty()) {
                        visibleAuctions.add(auction);
                    } else {
                        String itemName = auction.stack.getName().getString().toLowerCase();
                        String itemKey = net.minecraft.registry.Registries.ITEM.getId(auction.stack.getItem()).toString().toLowerCase();
                        if (itemName.contains(queryLower) || itemKey.contains(queryLower)) {
                            visibleAuctions.add(auction);
                        }
                    }
                }
            }

            int totalPages = (visibleAuctions.size() + 44) / 45;
            if (totalPages == 0) totalPages = 1;
            int finalPage = Math.max(0, Math.min(page, totalPages - 1));
            
            int startIndex = finalPage * 45;
            int endIndex = Math.min(startIndex + 45, visibleAuctions.size());
            
            for (int i = startIndex; i < endIndex; i++) {
                int slotIndex = i - startIndex;
                AuctionManager.AuctionItem auction = visibleAuctions.get(i);
                ItemStack displayStack = auction.stack.copy();
                
                // Add seller and price to lore
                java.util.List<Text> loreLines = new java.util.ArrayList<>();
                net.minecraft.component.type.LoreComponent originalLore = displayStack.get(net.minecraft.component.DataComponentTypes.LORE);
                if (originalLore != null) {
                    loreLines.addAll(originalLore.lines());
                }
                loreLines.add(Text.literal("§8----------------------"));
                loreLines.add(Text.literal("§eSeller: §f" + getSellerName(server, auction.seller)));
                loreLines.add(Text.literal("§ePrice: §f$" + String.format(java.util.Locale.US, "%.2f", auction.price)));
                if (auction.seller.equals(player.getUuid())) {
                    loreLines.add(Text.literal("§6§l[Your Listing]"));
                    loreLines.add(Text.literal("§dClick to cancel and retrieve item"));
                } else {
                    loreLines.add(Text.literal("§aClick to buy"));
                }
                displayStack.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(loreLines));
                
                inventory.setStack(slotIndex, displayStack);
            }

            // Fill bottom row controls
            // Slot 45: Prev Page
            ItemStack prevButton;
            if (finalPage > 0) {
                prevButton = new ItemStack(net.minecraft.item.Items.ARROW);
                prevButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§a« Previous Page"));
            } else {
                prevButton = new ItemStack(net.minecraft.item.Items.GRAY_STAINED_GLASS_PANE);
                prevButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§7No Previous Page"));
            }
            inventory.setStack(45, prevButton);

            // Slot 46, 47, 48: Gray Panes and Chest for own listings
            ItemStack grayPane = new ItemStack(net.minecraft.item.Items.GRAY_STAINED_GLASS_PANE);
            grayPane.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal(" "));
            inventory.setStack(46, grayPane.copy());
            
            ItemStack categoryButton = new ItemStack(net.minecraft.item.Items.BOOK);
            categoryButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§bFilter: §f" + category));
            java.util.List<Text> catLore = new java.util.ArrayList<>();
            catLore.add(Text.literal("§7Currently showing: §e" + category));
            catLore.add(Text.literal("§dClick to cycle categories"));
            categoryButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(catLore));
            inventory.setStack(48, categoryButton);

            // Slot 47: Chest Button to toggle own listings
            ItemStack ownListingsButton = new ItemStack(net.minecraft.item.Items.CHEST);
            if (ownOnly) {
                ownListingsButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§a« Show All Listings"));
                java.util.List<Text> ownLore = new java.util.ArrayList<>();
                ownLore.add(Text.literal("§7Currently showing: §eYour Listings"));
                ownLore.add(Text.literal("§dClick to show all listings"));
                ownListingsButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(ownLore));
            } else {
                ownListingsButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§eShow My Listings"));
                java.util.List<Text> ownLore = new java.util.ArrayList<>();
                ownLore.add(Text.literal("§7Currently showing: §aAll Listings"));
                ownLore.add(Text.literal("§dClick to show only your listings"));
                ownListingsButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(ownLore));
            }
            inventory.setStack(47, ownListingsButton);

            // Slot 49: Search Info
            ItemStack searchButton = new ItemStack(net.minecraft.item.Items.COMPASS);
            searchButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§bSearch Items"));
            java.util.List<Text> searchLore = new java.util.ArrayList<>();
            searchLore.add(Text.literal("§7Current filter: §f" + (searchQuery.isEmpty() ? "None" : searchQuery)));
            searchLore.add(Text.literal("§7To filter, type: §e/auction <search terms>"));
            searchLore.add(Text.literal("§dClick to search in chat"));
            searchButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(searchLore));
            inventory.setStack(49, searchButton);

            // Slot 50, 51: Gray Panes
            inventory.setStack(50, grayPane.copy());
            inventory.setStack(51, grayPane.copy());

            // Slot 52: Page Info
            ItemStack infoButton = new ItemStack(net.minecraft.item.Items.PAPER);
            infoButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§ePage Info"));
            java.util.List<Text> infoLore = new java.util.ArrayList<>();
            infoLore.add(Text.literal("§7Current Page: §f" + (finalPage + 1) + " / " + totalPages));
            infoLore.add(Text.literal("§7Total listings: §f" + visibleAuctions.size()));
            infoButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(infoLore));
            inventory.setStack(52, infoButton);

            // Slot 53: Next Page
            ItemStack nextButton;
            if (finalPage < totalPages - 1) {
                nextButton = new ItemStack(net.minecraft.item.Items.ARROW);
                nextButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§a» Next Page"));
            } else {
                nextButton = new ItemStack(net.minecraft.item.Items.GRAY_STAINED_GLASS_PANE);
                nextButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§7No Next Page"));
            }
            inventory.setStack(53, nextButton);

            final int currentPageVal = finalPage;
            final int totalPagesVal = totalPages;
            return new GenericContainerScreenHandler(ScreenHandlerType.GENERIC_9X6, syncId, playerInventory, inventory, 6) {
                @Override
                public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity playerEntity) {
                    if (playerEntity.getWorld().isClient) return;
                    
                    if (slotIndex >= 0 && slotIndex < 54) {
                        if (slotIndex < 45) {
                            int itemIndex = currentPageVal * 45 + slotIndex;
                            if (itemIndex < visibleAuctions.size()) {
                                AuctionManager.AuctionItem auction = visibleAuctions.get(itemIndex);
                                if (auction.seller.equals(playerEntity.getUuid())) {
                                    // Cancel listing - send to Postbox
                                    PostboxManager.addMail(server, auction.seller, auction.stack.copy());
                                    AuctionManager.removeAuction(server, auction.auctionId);
                                    playerEntity.sendMessage(Text.literal("§aYou cancelled the listing. The item was sent to your §b/postbox§a!"), false);
                                    
                                    // Re-open GUI
                                    openAuctionHouse((ServerPlayerEntity) playerEntity, currentPageVal, searchQuery, ownOnly, category);
                                } else {
                                    // Buy item
                                    if (EconomyManager.hasBalance(playerEntity.getUuid(), auction.price)) {
                                        EconomyManager.removeBalance(playerEntity.getUuid(), auction.price);
                                        EconomyManager.addBalance(auction.seller, auction.price);
                                        
                                        // Track stats
                                        StatsManager.addSpentAuction(playerEntity.getUuid(), auction.price);
                                        StatsManager.addEarnedAuction(auction.seller, auction.price);
                                        
                                        // Notify seller
                                        ServerPlayerEntity sellerPlayer = server.getPlayerManager().getPlayer(auction.seller);
                                        if (sellerPlayer != null) {
                                            String itemName = auction.stack.getName().getString();
                                            sellerPlayer.sendMessage(Text.literal("§a" + playerEntity.getGameProfile().getName() + " §abought your §f" + itemName + " §afor §f$" + String.format(java.util.Locale.US, "%.2f", auction.price) + "§a!"), false);
                                        }
                                        
                                        playerEntity.getInventory().offerOrDrop(auction.stack.copy());
                                        AuctionManager.removeAuction(server, auction.auctionId);
                                        
                                        playerEntity.sendMessage(Text.literal("§aYou bought an item for §f$" + String.format(java.util.Locale.US, "%.2f", auction.price) + "§a!"), false);
                                        playerEntity.playSoundToPlayer(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1.0f, 1.0f);
                                        
                                        // Re-open GUI
                                        openAuctionHouse((ServerPlayerEntity) playerEntity, currentPageVal, searchQuery, ownOnly, category);
                                    } else {
                                        playerEntity.sendMessage(Text.literal("§cYou don't have enough money!"), false);
                                    }
                                }
                            }
                        } else if (slotIndex == 45) {
                            // Prev page
                            if (currentPageVal > 0) {
                                playerEntity.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                                openAuctionHouse((ServerPlayerEntity) playerEntity, currentPageVal - 1, searchQuery, ownOnly, category);
                            }
                        } else if (slotIndex == 53) {
                            // Next page
                            if (currentPageVal < totalPagesVal - 1) {
                                playerEntity.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                                openAuctionHouse((ServerPlayerEntity) playerEntity, currentPageVal + 1, searchQuery, ownOnly, category);
                            }
                        } else if (slotIndex == 47) {
                            // Toggle show own listings
                            playerEntity.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                            openAuctionHouse((ServerPlayerEntity) playerEntity, 0, searchQuery, !ownOnly, category);
                        } else if (slotIndex == 48) {
                            // Cycle category
                            playerEntity.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                            String nextCat = "All";
                            for (int i = 0; i < CATEGORIES.length; i++) {
                                if (CATEGORIES[i].equals(category)) {
                                    nextCat = CATEGORIES[(i + 1) % CATEGORIES.length];
                                    break;
                                }
                            }
                            openAuctionHouse((ServerPlayerEntity) playerEntity, 0, searchQuery, ownOnly, nextCat);
                        } else if (slotIndex == 49) {
                            // Search
                            ((ServerPlayerEntity) playerEntity).closeHandledScreen();
                            playerEntity.sendMessage(Text.literal("§eTo search, use: §b/auction <search terms>"), false);
                        }
                        return;
                    } else if (actionType == SlotActionType.QUICK_MOVE) {
                        return;
                    }
                    
                    super.onSlotClick(slotIndex, button, actionType, playerEntity);
                }
                
                @Override
                public boolean canUse(PlayerEntity player) {
                    return true;
                }
            };
        }, Text.literal((ownOnly ? "My Listings" : "Auction House") + (searchQuery.isEmpty() ? "" : " - " + searchQuery))));
    }

    public static void openBiddingHouse(ServerPlayerEntity player) {
        openBiddingHouse(player, 0, "", false, "All");
    }

    public static void openBiddingHouse(ServerPlayerEntity player, int page) {
        openBiddingHouse(player, page, "", false, "All");
    }

    public static void openBiddingHouse(ServerPlayerEntity player, int page, String searchQuery) {
        openBiddingHouse(player, page, searchQuery, false, "All");
    }

    public static void openBiddingHouse(ServerPlayerEntity player, int page, String searchQuery, boolean ownOnly, String category) {
        net.minecraft.server.MinecraftServer server = player.server;
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, playerInventory, playerEntity) -> {
            SimpleInventory inventory = new SimpleInventory(54);
            List<AuctionManager.AuctionItem> visibleAuctions = new java.util.ArrayList<>();
            
            String queryLower = searchQuery.toLowerCase().trim();
            for (AuctionManager.AuctionItem auction : AuctionManager.getAuctions()) {
                if (!auction.isBidding || System.currentTimeMillis() >= auction.bidEndTime) continue;
                
                boolean isSeller = auction.seller.equals(player.getUuid());
                if (ownOnly && !isSeller) {
                    continue;
                }
                
                if (!category.equals("All") && !getItemCategory(auction.stack).equals(category)) {
                    continue;
                }
                
                if (queryLower.isEmpty()) {
                    visibleAuctions.add(auction);
                } else {
                    String itemName = auction.stack.getName().getString().toLowerCase();
                    String itemKey = net.minecraft.registry.Registries.ITEM.getId(auction.stack.getItem()).toString().toLowerCase();
                    if (itemName.contains(queryLower) || itemKey.contains(queryLower)) {
                        visibleAuctions.add(auction);
                    }
                }
            }

            int totalPages = (visibleAuctions.size() + 44) / 45;
            if (totalPages == 0) totalPages = 1;
            int finalPage = Math.max(0, Math.min(page, totalPages - 1));
            
            int startIndex = finalPage * 45;
            int endIndex = Math.min(startIndex + 45, visibleAuctions.size());
            
            for (int i = startIndex; i < endIndex; i++) {
                int slotIndex = i - startIndex;
                AuctionManager.AuctionItem auction = visibleAuctions.get(i);
                ItemStack displayStack = auction.stack.copy();
                
                java.util.List<Text> loreLines = new java.util.ArrayList<>();
                net.minecraft.component.type.LoreComponent originalLore = displayStack.get(net.minecraft.component.DataComponentTypes.LORE);
                if (originalLore != null) {
                    loreLines.addAll(originalLore.lines());
                }
                loreLines.add(Text.literal("§8----------------------"));
                loreLines.add(Text.literal("§eSeller: §f" + getSellerName(server, auction.seller)));
                loreLines.add(Text.literal("§eStarting Price: §f$" + String.format(java.util.Locale.US, "%.2f", auction.price)));
                if (auction.highestBidder != null) {
                    loreLines.add(Text.literal("§eHighest Bid: §f$" + String.format(java.util.Locale.US, "%.2f", auction.highestBid)));
                    loreLines.add(Text.literal("§eBidder: §f" + getSellerName(server, auction.highestBidder)));
                } else {
                    loreLines.add(Text.literal("§eHighest Bid: §7No bids yet"));
                }
                long timeLeft = (auction.bidEndTime - System.currentTimeMillis()) / 1000L;
                long min = timeLeft / 60;
                long sec = timeLeft % 60;
                loreLines.add(Text.literal(String.format("§eTime Left: §f%d:%02d", min, sec)));
                
                if (auction.seller.equals(player.getUuid())) {
                    loreLines.add(Text.literal("§6§l[Your Auction]"));
                    loreLines.add(Text.literal("§cClick to cancel and retrieve item"));
                } else {
                    loreLines.add(Text.literal("§aClick to select and place bid"));
                }
                displayStack.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(loreLines));
                inventory.setStack(slotIndex, displayStack);
            }

            // Fill bottom row controls
            // Slot 45: Prev Page
            ItemStack prevButton;
            if (finalPage > 0) {
                prevButton = new ItemStack(net.minecraft.item.Items.ARROW);
                prevButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§a« Previous Page"));
            } else {
                prevButton = new ItemStack(net.minecraft.item.Items.GRAY_STAINED_GLASS_PANE);
                prevButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§7No Previous Page"));
            }
            inventory.setStack(45, prevButton);

            // Slot 46, 47, 48: Gray Panes, Chest, and Book for category
            ItemStack grayPane = new ItemStack(net.minecraft.item.Items.GRAY_STAINED_GLASS_PANE);
            grayPane.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal(" "));
            inventory.setStack(46, grayPane.copy());
            
            ItemStack categoryButton = new ItemStack(net.minecraft.item.Items.BOOK);
            categoryButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§bFilter: §f" + category));
            java.util.List<Text> catLore = new java.util.ArrayList<>();
            catLore.add(Text.literal("§7Currently showing: §e" + category));
            catLore.add(Text.literal("§dClick to cycle categories"));
            categoryButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(catLore));
            inventory.setStack(48, categoryButton);

            // Slot 47: Chest Button to toggle own listings
            ItemStack ownListingsButton = new ItemStack(net.minecraft.item.Items.CHEST);
            if (ownOnly) {
                ownListingsButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§a« Show All Bids"));
                java.util.List<Text> ownLore = new java.util.ArrayList<>();
                ownLore.add(Text.literal("§7Currently showing: §eYour Bids"));
                ownLore.add(Text.literal("§dClick to show all bids"));
                ownListingsButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(ownLore));
            } else {
                ownListingsButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§eShow My Bids"));
                java.util.List<Text> ownLore = new java.util.ArrayList<>();
                ownLore.add(Text.literal("§7Currently showing: §aAll Bids"));
                ownLore.add(Text.literal("§dClick to show only your bids"));
                ownListingsButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(ownLore));
            }
            inventory.setStack(47, ownListingsButton);

            // Slot 49: Search Info
            ItemStack searchButton = new ItemStack(net.minecraft.item.Items.COMPASS);
            searchButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§bSearch Bids"));
            java.util.List<Text> searchLore = new java.util.ArrayList<>();
            searchLore.add(Text.literal("§7Current filter: §f" + (searchQuery.isEmpty() ? "None" : searchQuery)));
            searchLore.add(Text.literal("§7To filter, type: §e/bid <search terms>"));
            searchLore.add(Text.literal("§dClick to search in chat"));
            searchButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(searchLore));
            inventory.setStack(49, searchButton);

            // Slot 50, 51: Gray Panes
            inventory.setStack(50, grayPane.copy());
            inventory.setStack(51, grayPane.copy());

            // Slot 52: Page Info
            ItemStack infoButton = new ItemStack(net.minecraft.item.Items.PAPER);
            infoButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§ePage Info"));
            java.util.List<Text> infoLore = new java.util.ArrayList<>();
            infoLore.add(Text.literal("§7Current Page: §f" + (finalPage + 1) + " / " + totalPages));
            infoLore.add(Text.literal("§7Total bids: §f" + visibleAuctions.size()));
            infoButton.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(infoLore));
            inventory.setStack(52, infoButton);

            // Slot 53: Next Page
            ItemStack nextButton;
            if (finalPage < totalPages - 1) {
                nextButton = new ItemStack(net.minecraft.item.Items.ARROW);
                nextButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§a» Next Page"));
            } else {
                nextButton = new ItemStack(net.minecraft.item.Items.GRAY_STAINED_GLASS_PANE);
                nextButton.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("§7No Next Page"));
            }
            inventory.setStack(53, nextButton);

            final int currentPageVal = finalPage;
            final int totalPagesVal = totalPages;
            return new GenericContainerScreenHandler(ScreenHandlerType.GENERIC_9X6, syncId, playerInventory, inventory, 6) {
                @Override
                public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity playerEntity) {
                    if (playerEntity.getWorld().isClient) return;
                    if (slotIndex >= 0 && slotIndex < 54) {
                        if (slotIndex < 45) {
                            int itemIndex = currentPageVal * 45 + slotIndex;
                            if (itemIndex < visibleAuctions.size()) {
                                AuctionManager.AuctionItem auction = visibleAuctions.get(itemIndex);
                                if (auction.seller.equals(playerEntity.getUuid())) {
                                    if (auction.highestBidder != null && auction.highestBid > 0) {
                                        EconomyManager.addBalance(auction.highestBidder, auction.highestBid);
                                        ServerPlayerEntity bidder = playerEntity.getServer().getPlayerManager().getPlayer(auction.highestBidder);
                                        if (bidder != null) {
                                            bidder.sendMessage(Text.literal("§eThe bidding auction for §f" + auction.stack.getName().getString() + " §ewas cancelled by the seller. Refunded §f$" + String.format(java.util.Locale.US, "%.2f", auction.highestBid)), false);
                                        }
                                    }
                                    AuctionManager.removeAuction(playerEntity.getServer(), auction.auctionId);
                                    PostboxManager.addMail(playerEntity.getServer(), playerEntity.getUuid(), auction.stack);
                                    playerEntity.sendMessage(Text.literal("§aBidding auction cancelled! Item sent to your /postbox."), false);
                                    playerEntity.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                                    openBiddingHouse((ServerPlayerEntity) playerEntity, currentPageVal, searchQuery, ownOnly, category);
                                } else {
                                    AuctionManager.setSelectedBid(playerEntity.getUuid(), auction.auctionId);
                                    playerEntity.sendMessage(Text.literal("§aSelected §f" + auction.stack.getName().getString() + " §ato bid on!"), false);
                                    playerEntity.sendMessage(Text.literal("§eType §b/bid <amount> §ein chat to place your bid."), false);
                                    ((ServerPlayerEntity) playerEntity).closeHandledScreen();
                                }
                            }
                        } else if (slotIndex == 45) {
                            if (currentPageVal > 0) {
                                playerEntity.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                                openBiddingHouse((ServerPlayerEntity) playerEntity, currentPageVal - 1, searchQuery, ownOnly, category);
                            }
                        } else if (slotIndex == 53) {
                            if (currentPageVal < totalPagesVal - 1) {
                                playerEntity.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                                openBiddingHouse((ServerPlayerEntity) playerEntity, currentPageVal + 1, searchQuery, ownOnly, category);
                            }
                        } else if (slotIndex == 47) {
                            playerEntity.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                            openBiddingHouse((ServerPlayerEntity) playerEntity, 0, searchQuery, !ownOnly, category);
                        } else if (slotIndex == 48) {
                            playerEntity.playSoundToPlayer(SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 1.0f, 1.0f);
                            String nextCat = "All";
                            for (int i = 0; i < CATEGORIES.length; i++) {
                                if (CATEGORIES[i].equals(category)) {
                                    nextCat = CATEGORIES[(i + 1) % CATEGORIES.length];
                                    break;
                                }
                            }
                            openBiddingHouse((ServerPlayerEntity) playerEntity, 0, searchQuery, ownOnly, nextCat);
                        } else if (slotIndex == 49) {
                            ((ServerPlayerEntity) playerEntity).closeHandledScreen();
                            playerEntity.sendMessage(Text.literal("§eTo search, use: §b/bid <search terms>"), false);
                        }
                        return;
                    } else if (actionType == SlotActionType.QUICK_MOVE) {
                        return;
                    }
                    super.onSlotClick(slotIndex, button, actionType, playerEntity);
                }
                @Override public boolean canUse(PlayerEntity p) { return true; }
            };
        }, Text.literal("Bidding Marketplace")));
    }

    public static void openPostbox(ServerPlayerEntity player) {
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, playerInventory, playerEntity) -> {
            SimpleInventory inventory = new SimpleInventory(54);
            List<ItemStack> mail = PostboxManager.getMail(player.getUuid());
            
            for (int i = 0; i < Math.min(54, mail.size()); i++) {
                inventory.setStack(i, mail.get(i).copy());
            }

            return new GenericContainerScreenHandler(ScreenHandlerType.GENERIC_9X6, syncId, playerInventory, inventory, 6) {
                @Override
                public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity playerEntity) {
                    if (playerEntity.getWorld().isClient) return;
                    
                    if (slotIndex >= 0 && slotIndex < 54) {
                        List<ItemStack> currentMail = PostboxManager.getMail(playerEntity.getUuid());
                        if (slotIndex < currentMail.size()) {
                            ItemStack stack = currentMail.get(slotIndex);
                            if (!stack.isEmpty()) {
                                playerEntity.getInventory().offerOrDrop(stack.copy());
                                currentMail.remove(slotIndex);
                                PostboxManager.save(playerEntity.getServer());
                                
                                playerEntity.sendMessage(Text.literal("§aClaimed item from postbox!"), false);
                                playerEntity.playSoundToPlayer(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1.0f, 1.0f);
                                
                                // Reopen
                                openPostbox((ServerPlayerEntity) playerEntity);
                            }
                        }
                    }
                }
                @Override public boolean canUse(PlayerEntity p) { return true; }
            };
        }, Text.literal("Your Postbox")));
    }

    public static String getItemCategory(ItemStack stack) {
        net.minecraft.item.Item item = stack.getItem();
        if (stack.contains(net.minecraft.component.DataComponentTypes.FOOD)) {
            return "Food";
        }
        if (item instanceof net.minecraft.item.BlockItem) {
            return "Blocks";
        }
        if (item instanceof net.minecraft.item.MiningToolItem ||
            item instanceof net.minecraft.item.ShearsItem ||
            item instanceof net.minecraft.item.FishingRodItem ||
            stack.isIn(net.minecraft.registry.tag.ItemTags.AXES) ||
            stack.isIn(net.minecraft.registry.tag.ItemTags.PICKAXES) ||
            stack.isIn(net.minecraft.registry.tag.ItemTags.SHOVELS) ||
            stack.isIn(net.minecraft.registry.tag.ItemTags.HOES)) {
            return "Tools";
        }
        if (item instanceof net.minecraft.item.SwordItem ||
            item instanceof net.minecraft.item.RangedWeaponItem ||
            item instanceof net.minecraft.item.ArmorItem ||
            item instanceof net.minecraft.item.ShieldItem ||
            item instanceof net.minecraft.item.BowItem ||
            item instanceof net.minecraft.item.CrossbowItem ||
            stack.isIn(net.minecraft.registry.tag.ItemTags.SWORDS)) {
            return "Weapons & Armor";
        }
        return "Misc";
    }

    private static String getSellerName(net.minecraft.server.MinecraftServer server, java.util.UUID uuid) {
        ServerPlayerEntity onlinePlayer = server.getPlayerManager().getPlayer(uuid);
        if (onlinePlayer != null) {
            return onlinePlayer.getGameProfile().getName();
        }
        java.util.Optional<com.mojang.authlib.GameProfile> cached = server.getUserCache().getByUuid(uuid);
        if (cached.isPresent()) {
            return cached.get().getName();
        }
        return "Unknown";
    }
}

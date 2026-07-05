package com.shopmod;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.server.MinecraftServer;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AuctionManager {
    private static File getFile(MinecraftServer server) {
        return server.getSavePath(net.minecraft.util.WorldSavePath.ROOT).resolve("shop_mod/auctions.dat").toFile();
    }
    private static final Map<UUID, UUID> selectedBids = new java.util.HashMap<>();
    private static final List<AuctionItem> auctions = new ArrayList<>();

    public static class AuctionItem {
        public UUID auctionId;
        public UUID seller;
        public ItemStack stack;
        public double price;
        public UUID targetPlayer; // null if public
        
        // Bidding fields
        public boolean isBidding;
        public double highestBid;
        public UUID highestBidder;
        public long bidEndTime;
        public transient boolean warned5Min = false;
        public transient boolean warned1Min = false;
        public transient boolean warned10Sec = false;

        public AuctionItem(UUID auctionId, UUID seller, ItemStack stack, double price, UUID targetPlayer) {
            this(auctionId, seller, stack, price, targetPlayer, false, 0.0, null, 0);
        }

        public AuctionItem(UUID auctionId, UUID seller, ItemStack stack, double price, UUID targetPlayer, boolean isBidding, double highestBid, UUID highestBidder, long bidEndTime) {
            this.auctionId = auctionId;
            this.seller = seller;
            this.stack = stack;
            this.price = price;
            this.targetPlayer = targetPlayer;
            this.isBidding = isBidding;
            this.highestBid = highestBid;
            this.highestBidder = highestBidder;
            this.bidEndTime = bidEndTime;
            
            if (isBidding && bidEndTime > 0) {
                long timeLeftSec = (bidEndTime - System.currentTimeMillis()) / 1000L;
                if (timeLeftSec <= 10) {
                    this.warned10Sec = true;
                    this.warned1Min = true;
                    this.warned5Min = true;
                } else if (timeLeftSec <= 60) {
                    this.warned1Min = true;
                    this.warned5Min = true;
                } else if (timeLeftSec <= 300) {
                    this.warned5Min = true;
                }
            }
        }
    }

    public static void load(MinecraftServer server) {
        auctions.clear();
        File file = getFile(server);
        if (!file.exists()) return;

        try {
            NbtCompound nbt = NbtIo.readCompressed(file.toPath(), NbtSizeTracker.ofUnlimitedBytes());
            NbtList list = nbt.getList("Auctions", NbtElement.COMPOUND_TYPE);
            RegistryWrapper.WrapperLookup registries = server.getRegistryManager();

            for (int i = 0; i < list.size(); i++) {
                NbtCompound entry = list.getCompound(i);
                UUID auctionId = entry.getUuid("AuctionId");
                UUID seller = entry.getUuid("Seller");
                double price = entry.getDouble("Price");
                UUID targetPlayer = entry.contains("TargetPlayer") ? entry.getUuid("TargetPlayer") : null;
                
                boolean isBidding = entry.contains("IsBidding") && entry.getBoolean("IsBidding");
                double highestBid = entry.contains("HighestBid") ? entry.getDouble("HighestBid") : 0.0;
                UUID highestBidder = entry.contains("HighestBidder") ? entry.getUuid("HighestBidder") : null;
                long bidEndTime = entry.contains("BidEndTime") ? entry.getLong("BidEndTime") : 0;

                NbtCompound itemNbt = entry.getCompound("Item");
                ItemStack stack = ItemStack.fromNbtOrEmpty(registries, itemNbt);
                
                if (!stack.isEmpty()) {
                    auctions.add(new AuctionItem(auctionId, seller, stack, price, targetPlayer, isBidding, highestBid, highestBidder, bidEndTime));
                }
            }
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to load auctions", e);
        }
    }

    public static void save(MinecraftServer server) {
        try {
            File file = getFile(server);
            if (!file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            
            NbtCompound nbt = new NbtCompound();
            NbtList list = new NbtList();
            RegistryWrapper.WrapperLookup registries = server.getRegistryManager();

            for (AuctionItem auction : auctions) {
                NbtCompound entry = new NbtCompound();
                entry.putUuid("AuctionId", auction.auctionId);
                entry.putUuid("Seller", auction.seller);
                entry.putDouble("Price", auction.price);
                if (auction.targetPlayer != null) {
                    entry.putUuid("TargetPlayer", auction.targetPlayer);
                }
                
                entry.putBoolean("IsBidding", auction.isBidding);
                entry.putDouble("HighestBid", auction.highestBid);
                if (auction.highestBidder != null) {
                    entry.putUuid("HighestBidder", auction.highestBidder);
                }
                entry.putLong("BidEndTime", auction.bidEndTime);

                NbtElement itemNbt = auction.stack.toNbt(registries);
                entry.put("Item", itemNbt);
                
                list.add(entry);
            }
            
            nbt.put("Auctions", list);
            NbtIo.writeCompressed(nbt, file.toPath());
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to save auctions", e);
        }
    }

    public static void addAuction(MinecraftServer server, UUID seller, ItemStack stack, double price, UUID targetPlayer) {
        auctions.add(new AuctionItem(UUID.randomUUID(), seller, stack.copy(), price, targetPlayer, false, 0.0, null, 0));
        save(server);
    }

    public static void addBiddingAuction(MinecraftServer server, UUID seller, ItemStack stack, double startingPrice, int durationSeconds) {
        long endTime = System.currentTimeMillis() + (durationSeconds * 1000L);
        auctions.add(new AuctionItem(UUID.randomUUID(), seller, stack.copy(), startingPrice, null, true, 0.0, null, endTime));
        save(server);
    }
    
    public static boolean removeAuction(MinecraftServer server, UUID auctionId) {
        boolean removed = auctions.removeIf(a -> a.auctionId.equals(auctionId));
        if (removed) save(server);
        return removed;
    }

    public static List<AuctionItem> getAuctions() {
        return auctions;
    }

    public static AuctionItem getAuction(UUID auctionId) {
        for (AuctionItem item : auctions) {
            if (item.auctionId.equals(auctionId)) {
                return item;
            }
        }
        return null;
    }

    public static UUID getSelectedBid(UUID playerUuid) {
        return selectedBids.get(playerUuid);
    }

    public static void setSelectedBid(UUID playerUuid, UUID auctionId) {
        selectedBids.put(playerUuid, auctionId);
    }

    public static void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        boolean changed = false;
        List<AuctionItem> toRemove = new ArrayList<>();

        for (AuctionItem auction : auctions) {
            if (auction.isBidding) {
                if (now >= auction.bidEndTime) {
                    toRemove.add(auction);
                    changed = true;
                    
                    String itemName = auction.stack.getName().getString();
                    if (auction.highestBidder != null) {
                        // Won bid
                        PostboxManager.addMail(server, auction.highestBidder, auction.stack);
                        EconomyManager.addBalance(auction.seller, auction.highestBid);
                        StatsManager.addSpentAuction(auction.highestBidder, auction.highestBid);
                        StatsManager.addEarnedAuction(auction.seller, auction.highestBid);
                        
                        // Notify bidder
                        ServerPlayerEntity bidderPlayer = server.getPlayerManager().getPlayer(auction.highestBidder);
                        if (bidderPlayer != null) {
                            bidderPlayer.sendMessage(net.minecraft.text.Text.literal("§aYou won the bidding for §f" + itemName + " §afor §f$" + String.format(java.util.Locale.US, "%.2f", auction.highestBid) + "! Claim it in your §b/postbox§a."), false);
                        }
                        
                        // Notify seller
                        ServerPlayerEntity sellerPlayer = server.getPlayerManager().getPlayer(auction.seller);
                        if (sellerPlayer != null) {
                            sellerPlayer.sendMessage(net.minecraft.text.Text.literal("§aYour auction for §f" + itemName + " §awas won by §f" + getPlayerName(server, auction.highestBidder) + " §afor §f$" + String.format(java.util.Locale.US, "%.2f", auction.highestBid) + "!"), false);
                        } else {
                            com.shopmod.OfflineEarningsManager.addEarnings(auction.seller, auction.highestBid);
                        }
                    } else {
                        // No bids
                        PostboxManager.addMail(server, auction.seller, auction.stack);
                        
                        // Notify seller
                        ServerPlayerEntity sellerPlayer = server.getPlayerManager().getPlayer(auction.seller);
                        if (sellerPlayer != null) {
                            sellerPlayer.sendMessage(net.minecraft.text.Text.literal("§eYour auction for §f" + itemName + " §eended with no bids. The item has been returned to your §b/postbox§e."), false);
                        }
                    }
                } else {
                    long timeLeftSec = (auction.bidEndTime - now) / 1000L;
                    if (timeLeftSec > 0) {
                        if (timeLeftSec <= 10 && !auction.warned10Sec) {
                            auction.warned10Sec = true;
                            sendExpirationWarning(server, auction, "10 seconds");
                        } else if (timeLeftSec <= 60 && !auction.warned1Min) {
                            auction.warned1Min = true;
                            String timeString = timeLeftSec < 60 ? (timeLeftSec + " seconds") : "1 minute";
                            sendExpirationWarning(server, auction, timeString);
                        } else if (timeLeftSec <= 300 && !auction.warned5Min) {
                            auction.warned5Min = true;
                            sendExpirationWarning(server, auction, "5 minutes");
                        }
                    }
                }
            }
        }

        if (changed) {
            auctions.removeAll(toRemove);
            save(server);
        }
    }

    private static void sendExpirationWarning(MinecraftServer server, AuctionItem auction, String timeString) {
        String itemName = auction.stack.getName().getString();
        net.minecraft.text.Text message = net.minecraft.text.Text.literal("§6[Warning] §eThe auction for §f" + itemName + " §eis expiring in §c" + timeString + "§e!");
        
        ServerPlayerEntity sellerPlayer = server.getPlayerManager().getPlayer(auction.seller);
        if (sellerPlayer != null) {
            sellerPlayer.sendMessage(message, false);
        }
        
        if (auction.highestBidder != null) {
            ServerPlayerEntity bidderPlayer = server.getPlayerManager().getPlayer(auction.highestBidder);
            if (bidderPlayer != null) {
                bidderPlayer.sendMessage(message, false);
            }
        }
    }

    private static String getPlayerName(MinecraftServer server, UUID uuid) {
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

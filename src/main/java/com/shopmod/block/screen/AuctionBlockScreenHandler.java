package com.shopmod.block.screen;

import com.shopmod.EconomyManager;
import com.shopmod.StatsManager;
import com.shopmod.block.entity.AuctionBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;

import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

public class AuctionBlockScreenHandler extends ScreenHandler {
    private final Inventory inventory;
    private final PlayerEntity player;
    private final AuctionBlockEntity blockEntity;
    private final BlockPos blockPos;
    private final UUID ownerUuid;
    private final String ownerName;

    private static int getInventorySizeFromWorld(net.minecraft.world.World world, BlockPos pos) {
        if (world != null && pos != null) {
            net.minecraft.block.Block block = world.getBlockState(pos).getBlock();
            if (block == com.shopmod.block.ModBlocks.WOODEN_AUCTION_TABLE) return 9;
            if (block == com.shopmod.block.ModBlocks.IRON_AUCTION_TABLE) return 18;
            if (block == com.shopmod.block.ModBlocks.GOLDEN_AUCTION_TABLE) return 27;
            if (block == com.shopmod.block.ModBlocks.DIAMOND_AUCTION_TABLE) return 36;
            if (block == com.shopmod.block.ModBlocks.OBSIDIAN_AUCTION_TABLE) return 45;
            if (block == com.shopmod.block.ModBlocks.NETHERITE_AUCTION_TABLE) return 54;
        }
        return 54;
    }

    // Client constructor – receives data from ExtendedScreenHandlerFactory
    public AuctionBlockScreenHandler(int syncId, PlayerInventory playerInventory, AuctionBlockData data) {
        this(syncId, playerInventory, new SimpleInventory(getInventorySizeFromWorld(playerInventory.player.getWorld(), data.pos())), data.pos(), data.ownerUuid(), data.ownerName());
    }

    // Server constructor
    public AuctionBlockScreenHandler(int syncId, PlayerInventory playerInventory, Inventory inventory) {
        this(syncId, playerInventory, inventory,
                inventory instanceof AuctionBlockEntity be ? be.getPos() : BlockPos.ORIGIN,
                inventory instanceof AuctionBlockEntity be2 ? (be2.getOwner() != null ? be2.getOwner() : new UUID(0, 0)) : new UUID(0, 0),
                inventory instanceof AuctionBlockEntity be3 ? getOwnerNameFromServer(be3) : "Unknown");
    }

    private static String getOwnerNameFromServer(AuctionBlockEntity be) {
        if (be.getOwner() == null) return "Unknown";
        if (be.getWorld() != null && be.getWorld().getServer() != null) {
            var cache = be.getWorld().getServer().getUserCache();
            if (cache != null) {
                var profileOpt = cache.getByUuid(be.getOwner());
                if (profileOpt.isPresent()) {
                    return profileOpt.get().getName();
                }
            }
        }
        return "Unknown";
    }

    // Common init
    private AuctionBlockScreenHandler(int syncId, PlayerInventory playerInventory, Inventory inventory, BlockPos pos, UUID ownerUuid, String ownerName) {
        super(ModScreenHandlers.AUCTION_BLOCK_SCREEN_HANDLER, syncId);
        this.player = playerInventory.player;
        this.inventory = inventory;
        this.blockPos = pos;
        this.ownerUuid = ownerUuid;
        this.ownerName = ownerName;
        
        if (inventory instanceof AuctionBlockEntity be) {
            this.blockEntity = be;
        } else {
            this.blockEntity = null;
        }
        
        checkSize(inventory, inventory.size());
        inventory.onOpen(playerInventory.player);

        int rows = inventory.size() / 9;
        for (int row = 0; row < rows; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(inventory, col + row * 9, 8 + col * 18, 18 + row * 18));
            }
        }

        int playerInvStart = 18 + rows * 18 + 13;
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, playerInvStart + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, playerInvStart + 58));
        }
    }

    public int getInventorySize() {
        return this.inventory.size();
    }

    public String getOwnerName() {
        return ownerName;
    }

    public double getPrice(int slot) {
        if (slot < 0 || slot >= getInventorySize()) return 0.0;
        if (this.blockEntity != null) {
            return this.blockEntity.getPrice(slot);
        }
        if (this.player != null && this.player.getWorld().isClient && this.blockPos != null) {
            net.minecraft.block.entity.BlockEntity be = this.player.getWorld().getBlockEntity(this.blockPos);
            if (be instanceof AuctionBlockEntity auctionBe) {
                return auctionBe.getPrice(slot);
            }
        }
        return 0.0;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public boolean isOwner(PlayerEntity player) {
        if (blockEntity != null) {
            // Server side: direct check
            return player.getUuid().equals(blockEntity.getOwner());
        }
        // Client side: use the owner UUID synced via ExtendedScreenHandlerFactory
        if (ownerUuid != null && ownerUuid.getMostSignificantBits() != 0 && ownerUuid.getLeastSignificantBits() != 0) {
            return player.getUuid().equals(ownerUuid);
        }
        // Zero UUID means no owner
        return false;
    }

    @Override
    public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity player) {
        // On client, let super handle it (the client screen intercepts right-clicks before this)
        if (player.getWorld().isClient) {
            super.onSlotClick(slotIndex, button, actionType, player);
            return;
        }
        
        // Block inventory slots
        if (slotIndex >= 0 && slotIndex < getInventorySize()) {
            boolean isOwner = isOwner(player);
            
            if (!isOwner) {
                // Non-owner: can only buy items with a price set
                if (actionType == SlotActionType.PICKUP) {
                    double price = blockEntity != null ? blockEntity.getPrice(slotIndex) : 0.0;
                    ItemStack stack = inventory.getStack(slotIndex);
                    if (!stack.isEmpty() && price > 0) {
                        if (EconomyManager.hasBalance(player.getUuid(), price)) {
                            EconomyManager.removeBalance(player.getUuid(), price);
                             if (blockEntity != null && blockEntity.getOwner() != null) {
                                 EconomyManager.addBalance(blockEntity.getOwner(), price);
                                 StatsManager.addSpentAuctionBlock(player.getUuid(), price);
                                 StatsManager.addEarnedAuctionBlock(blockEntity.getOwner(), price);
                                 blockEntity.addSaleRecord(player.getGameProfile().getName(), stack, price);
                                 if (player instanceof ServerPlayerEntity serverPlayer) {
                                     net.minecraft.server.MinecraftServer server = serverPlayer.getServer();
                                     if (server != null) {
                                          ServerPlayerEntity ownerPlayer = server.getPlayerManager().getPlayer(blockEntity.getOwner());
                                          if (ownerPlayer != null) {
                                              String itemName = stack.getName().getString();
                                              ownerPlayer.sendMessage(Text.literal("§a" + player.getGameProfile().getName() + " §abought your §f" + itemName + " §afor §f$" + String.format(java.util.Locale.US, "%.2f", price) + "§a!"), false);
                                          } else {
                                              com.shopmod.OfflineEarningsManager.addEarnings(blockEntity.getOwner(), price);
                                          }
                                     }
                                 }
                             }
                             player.getInventory().offerOrDrop(stack.copy());
                            inventory.setStack(slotIndex, ItemStack.EMPTY);
                            if (blockEntity != null) {
                                blockEntity.setPrice(slotIndex, 0.0);
                            }
                            
                            player.sendMessage(Text.literal("§aYou bought an item for §f$" + String.format(java.util.Locale.US, "%.2f", price) + "§a!"), false);
                            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1.0f, 1.0f);
                        } else {
                            player.sendMessage(Text.literal("§cYou don't have enough money!"), false);
                        }
                    } else if (!stack.isEmpty() && price <= 0) {
                        player.sendMessage(Text.literal("§cThis item does not have a price set yet!"), false);
                    }
                }
                // Block all non-owner interactions with the block inventory
                return;
            } else {
                // Owner: block right-click on filled slots so client-side price dialog can open
                if (button == 1 && actionType == SlotActionType.PICKUP && !inventory.getStack(slotIndex).isEmpty()) {
                    return;
                }
                // Owner left-click: allow normal item placement/removal via super
            }
        } else if (actionType == SlotActionType.QUICK_MOVE) {
            // Block shift-clicking for non-owners
            if (!isOwner(player)) return;
        }
        
        super.onSlotClick(slotIndex, button, actionType, player);
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return this.inventory.canPlayerUse(player);
    }
}

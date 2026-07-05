package com.shopmod.block;

import com.shopmod.block.entity.AuctionBlockEntity;
import java.util.UUID;
import com.shopmod.block.entity.ModBlockEntities;
import com.shopmod.PostboxManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.block.Block;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.entity.Entity;
import net.minecraft.block.ShapeContext;
import org.jetbrains.annotations.Nullable;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;

public class AuctionBlock extends Block implements BlockEntityProvider {

    private static final VoxelShape OUTLINE_SHAPE;
    
    static {
        VoxelShape base = Block.createCuboidShape(1.0, 0.0, 1.0, 15.0, 3.0, 15.0);
        VoxelShape pillar = Block.createCuboidShape(4.0, 3.0, 4.0, 12.0, 12.0, 12.0);
        VoxelShape topPlate = Block.createCuboidShape(2.0, 12.0, 2.0, 14.0, 14.0, 14.0);
        VoxelShape cloth = Block.createCuboidShape(3.0, 14.0, 3.0, 13.0, 14.1, 13.0);
        OUTLINE_SHAPE = VoxelShapes.union(base, pillar, topPlate, cloth);
    }

    public AuctionBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return OUTLINE_SHAPE;
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return OUTLINE_SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new AuctionBlockEntity(pos, state);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        if (world.isClient) return;
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (blockEntity instanceof AuctionBlockEntity auctionBlockEntity && placer instanceof PlayerEntity player) {
            auctionBlockEntity.setOwner(player.getUuid());
        }
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;

        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (blockEntity instanceof AuctionBlockEntity auctionBlockEntity) {
            if (player.isSneaking() && player.getUuid().equals(auctionBlockEntity.getOwner())) {
                auctionBlockEntity.checkResetStats();
                
                player.sendMessage(Text.literal("§6=== Auction Table Statistics ==="), false);
                player.sendMessage(Text.literal(String.format(java.util.Locale.US, "§eToday's Sales: §f%d §7items | §a$%.2f", 
                    auctionBlockEntity.getTodaySalesCount(), auctionBlockEntity.getTodayEarnings())), false);
                player.sendMessage(Text.literal(String.format(java.util.Locale.US, "§eOverall Sales: §f%d §7items | §a$%.2f", 
                    auctionBlockEntity.getOverallSalesCount(), auctionBlockEntity.getOverallEarnings())), false);
                player.sendMessage(Text.literal("§6----------------------------"), false);
                player.sendMessage(Text.literal("§6--- Recent Sales ---"), false);
                
                java.util.List<String> history = auctionBlockEntity.getSalesHistory();
                if (history.isEmpty()) {
                    player.sendMessage(Text.literal("§7No sales logged yet."), false);
                } else {
                    for (String record : history) {
                        player.sendMessage(Text.literal(record), false);
                    }
                }
                return ActionResult.SUCCESS;
            }

            NamedScreenHandlerFactory screenHandlerFactory = auctionBlockEntity;
            if (screenHandlerFactory != null) {
                player.openHandledScreen(screenHandlerFactory);
            }
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (blockEntity instanceof AuctionBlockEntity auctionBlockEntity) {
            if (!world.isClient) {
                boolean isEmpty = true;
                for (int i = 0; i < auctionBlockEntity.size(); i++) {
                    if (!auctionBlockEntity.getStack(i).isEmpty()) {
                        isEmpty = false;
                        break;
                    }
                }
                
                ItemStack dropStack;
                if (isEmpty) {
                    dropStack = new ItemStack(this);
                } else {
                    dropStack = new ItemStack(this);
                    NbtCompound blockEntityData = auctionBlockEntity.createNbtWithId(world.getRegistryManager());
                    
                    // Clean coordinates and specific metadata
                    blockEntityData.remove("x");
                    blockEntityData.remove("y");
                    blockEntityData.remove("z");
                    blockEntityData.remove("DisplayEntityUuid");
                    
                    net.minecraft.component.type.NbtComponent.set(
                        net.minecraft.component.DataComponentTypes.BLOCK_ENTITY_DATA,
                        dropStack,
                        blockEntityData
                    );
                    
                    // Add preview lore
                    java.util.List<Text> lore = new java.util.ArrayList<>();
                    lore.add(Text.literal("§eContains:"));
                    int count = 0;
                    for (int i = 0; i < auctionBlockEntity.size(); i++) {
                        ItemStack stack = auctionBlockEntity.getStack(i);
                        if (!stack.isEmpty()) {
                            lore.add(Text.literal("§7- §f" + stack.getCount() + "x " + stack.getName().getString()));
                            count++;
                            if (count >= 5) {
                                lore.add(Text.literal("§7... and more"));
                                break;
                            }
                        }
                    }
                    dropStack.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(lore));
                }
                
                UUID ownerUuid = auctionBlockEntity.getOwner();
                if (ownerUuid != null) {
                    if (player.getUuid().equals(ownerUuid)) {
                        // The owner broke it! Drop it normally (only if in survival)
                        if (!player.isCreative()) {
                            Block.dropStack(world, pos, dropStack);
                        }
                    } else {
                        // Someone else broke it! Send to owner's postbox
                        com.shopmod.PostboxManager.addMail(world.getServer(), ownerUuid, dropStack);
                        
                        // Notify owner if online
                        ServerPlayerEntity ownerPlayer = world.getServer().getPlayerManager().getPlayer(ownerUuid);
                        if (ownerPlayer != null) {
                            ownerPlayer.sendMessage(Text.literal("§eYour Auction Table at §f" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + " §ewas broken by §f" + player.getGameProfile().getName() + " §eand sent to your §b/postbox§e!"), false);
                        }
                        
                        // Notify breaker
                        String ownerName = getOwnerName(world.getServer(), ownerUuid);
                        player.sendMessage(Text.literal("§aThis Auction Table belongs to §f" + ownerName + "§a. It has been sent to their §b/postbox§a."), false);
                    }
                } else {
                    // No owner, drop normally (only if in survival)
                    if (!player.isCreative()) {
                        Block.dropStack(world, pos, dropStack);
                    }
                }
            }
            auctionBlockEntity.wasAlreadyBroken = true;
            auctionBlockEntity.clear();
        }
        return super.onBreak(world, pos, state, player);
    }

    private String getOwnerName(net.minecraft.server.MinecraftServer server, UUID uuid) {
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

    @Override
    public void afterBreak(World world, PlayerEntity player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, ItemStack tool) {
        // Prevent default block drops (to avoid double dropping the block item)
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (state.getBlock() != newState.getBlock()) {
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (blockEntity instanceof AuctionBlockEntity auctionBlockEntity) {
                auctionBlockEntity.removeDisplayEntity();
                
                if (!world.isClient && !auctionBlockEntity.wasAlreadyBroken) {
                    UUID ownerUuid = auctionBlockEntity.getOwner();
                    boolean isEmpty = true;
                    for (int i = 0; i < auctionBlockEntity.size(); i++) {
                        if (!auctionBlockEntity.getStack(i).isEmpty()) {
                            isEmpty = false;
                            break;
                        }
                    }
                    
                    ItemStack dropStack;
                    if (isEmpty) {
                        dropStack = new ItemStack(this);
                    } else {
                        dropStack = new ItemStack(this);
                        NbtCompound blockEntityData = auctionBlockEntity.createNbtWithId(world.getRegistryManager());
                        blockEntityData.remove("x");
                        blockEntityData.remove("y");
                        blockEntityData.remove("z");
                        blockEntityData.remove("DisplayEntityUuid");
                        
                        net.minecraft.component.type.NbtComponent.set(
                            net.minecraft.component.DataComponentTypes.BLOCK_ENTITY_DATA,
                            dropStack,
                            blockEntityData
                        );
                        
                        java.util.List<Text> lore = new java.util.ArrayList<>();
                        lore.add(Text.literal("§eContains:"));
                        int count = 0;
                        for (int i = 0; i < auctionBlockEntity.size(); i++) {
                            ItemStack s = auctionBlockEntity.getStack(i);
                            if (!s.isEmpty()) {
                                lore.add(Text.literal("§7- §f" + s.getCount() + "x " + s.getName().getString()));
                                count++;
                                if (count >= 5) {
                                    lore.add(Text.literal("§7... and more"));
                                    break;
                                }
                            }
                        }
                        dropStack.set(net.minecraft.component.DataComponentTypes.LORE, new net.minecraft.component.type.LoreComponent(lore));
                    }
                    
                    if (ownerUuid != null) {
                        com.shopmod.PostboxManager.addMail(world.getServer(), ownerUuid, dropStack);
                        
                        ServerPlayerEntity ownerPlayer = world.getServer().getPlayerManager().getPlayer(ownerUuid);
                        if (ownerPlayer != null) {
                            ownerPlayer.sendMessage(Text.literal("§eYour Auction Table at §f" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + " §ewas destroyed (e.g. by explosion) and sent to your §b/postbox§e!"), false);
                        }
                    } else {
                        Block.dropStack(world, pos, dropStack);
                    }
                    
                    auctionBlockEntity.clear();
                }
                
                ItemScatterer.spawn(world, pos, auctionBlockEntity);
                // update comparators
                world.updateComparators(pos, this);
            }
            super.onStateReplaced(state, world, pos, newState, moved);
        }
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return type == ModBlockEntities.AUCTION_BLOCK_ENTITY 
            ? (world1, pos1, state1, blockEntity1) -> AuctionBlockEntity.tick(world1, pos1, state1, (AuctionBlockEntity) blockEntity1) 
            : null;
    }
}

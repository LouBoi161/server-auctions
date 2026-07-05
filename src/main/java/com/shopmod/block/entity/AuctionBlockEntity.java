package com.shopmod.block.entity;

import com.shopmod.block.screen.AuctionBlockData;
import com.shopmod.ShopMod;
import com.shopmod.block.ModBlocks;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.world.World;

public class AuctionBlockEntity extends BlockEntity implements Inventory, ExtendedScreenHandlerFactory<AuctionBlockData> {
    private final DefaultedList<ItemStack> items = DefaultedList.ofSize(54, ItemStack.EMPTY);
    private final Map<Integer, Double> prices = new HashMap<>();
    private UUID owner = null;

    private UUID displayEntityUuid = null;
    private int displayItemIndex = 0;
    private int tickCounter = 0;
    private final List<String> salesHistory = new ArrayList<>();
    public transient boolean wasAlreadyBroken = false;
    private double todayEarnings = 0.0;
    private int todaySalesCount = 0;
    private double overallEarnings = 0.0;
    private int overallSalesCount = 0;
    private long lastStatsResetTime = System.currentTimeMillis();


    public AuctionBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AUCTION_BLOCK_ENTITY, pos, state);
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
        this.markDirty();
    }

    public UUID getOwner() {
        return owner;
    }

    public double getPrice(int slot) {
        return prices.getOrDefault(slot, 0.0);
    }

    public void setPrice(int slot, double price) {
        prices.put(slot, price);
        this.markDirty();
        
        // Sync to clients immediately since it's a visual update
        if (world != null) {
            world.updateListeners(pos, getCachedState(), getCachedState(), 3);
        }
    }

    // DefaultedList specific methods
    public DefaultedList<ItemStack> getItems() {
        return items;
    }

    @Override
    public int size() {
        if (this.world != null) {
            net.minecraft.block.Block block = this.getCachedState().getBlock();
            if (block == ModBlocks.WOODEN_AUCTION_TABLE) return 9;
            if (block == ModBlocks.IRON_AUCTION_TABLE) return 18;
            if (block == ModBlocks.GOLDEN_AUCTION_TABLE) return 27;
            if (block == ModBlocks.DIAMOND_AUCTION_TABLE) return 36;
            if (block == ModBlocks.OBSIDIAN_AUCTION_TABLE) return 45;
            if (block == ModBlocks.NETHERITE_AUCTION_TABLE) return 54;
        }
        return 54;
    }

    @Override
    public boolean isEmpty() {
        int limit = size();
        for (int i = 0; i < limit; i++) {
            if (!items.get(i).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getStack(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeStack(int slot, int amount) {
        ItemStack result = Inventories.splitStack(items, slot, amount);
        if (!result.isEmpty()) {
            this.markDirty();
        }
        return result;
    }

    @Override
    public ItemStack removeStack(int slot) {
        return Inventories.removeStack(items, slot);
    }

    @Override
    public void setStack(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > this.getMaxCountPerStack()) {
            stack.setCount(this.getMaxCountPerStack());
        }
        this.markDirty();
    }

    @Override
    public boolean canPlayerUse(PlayerEntity player) {
        return Inventory.canPlayerUse(this, player);
    }

    @Override
    public void clear() {
        items.clear();
        prices.clear();
        this.markDirty();
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        Inventories.writeNbt(nbt, items, registries);
        if (owner != null) {
            nbt.putUuid("Owner", owner);
        }
        
        
        NbtCompound pricesNbt = new NbtCompound();
        for (Map.Entry<Integer, Double> entry : prices.entrySet()) {
            pricesNbt.putDouble(String.valueOf(entry.getKey()), entry.getValue());
        }
        nbt.put("Prices", pricesNbt);

        if (displayEntityUuid != null) {
            nbt.putUuid("DisplayEntityUuid", displayEntityUuid);
        }

        NbtList historyNbt = new NbtList();
        for (String record : salesHistory) {
            historyNbt.add(NbtString.of(record));
        }
        nbt.put("SalesHistory", historyNbt);

        nbt.putDouble("TodayEarnings", todayEarnings);
        nbt.putInt("TodaySalesCount", todaySalesCount);
        nbt.putDouble("OverallEarnings", overallEarnings);
        nbt.putInt("OverallSalesCount", overallSalesCount);
        nbt.putLong("LastStatsResetTime", lastStatsResetTime);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        Inventories.readNbt(nbt, items, registries);
        if (nbt.contains("Owner")) {
            owner = nbt.getUuid("Owner");
        }
        
        prices.clear();
        if (nbt.contains("Prices")) {
            NbtCompound pricesNbt = nbt.getCompound("Prices");
            for (String key : pricesNbt.getKeys()) {
                prices.put(Integer.parseInt(key), pricesNbt.getDouble(key));
            }
        }

        if (nbt.contains("DisplayEntityUuid")) {
            displayEntityUuid = nbt.getUuid("DisplayEntityUuid");
        }

        salesHistory.clear();
        if (nbt.contains("SalesHistory")) {
            NbtList historyNbt = nbt.getList("SalesHistory", NbtElement.STRING_TYPE);
            for (int i = 0; i < historyNbt.size(); i++) {
                salesHistory.add(historyNbt.getString(i));
            }
        }

        todayEarnings = nbt.getDouble("TodayEarnings");
        todaySalesCount = nbt.getInt("TodaySalesCount");
        overallEarnings = nbt.getDouble("OverallEarnings");
        overallSalesCount = nbt.getInt("OverallSalesCount");
        lastStatsResetTime = nbt.contains("LastStatsResetTime") ? nbt.getLong("LastStatsResetTime") : System.currentTimeMillis();
    }

    @Nullable
    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }

    @Override
    public Text getDisplayName() {
        return Text.literal("Bazaar Stand");
    }

    @Override
    public AuctionBlockData getScreenOpeningData(ServerPlayerEntity player) {
        UUID ownerUuid = this.owner != null ? this.owner : new UUID(0, 0);
        String ownerName = "Unknown";
        if (this.owner != null) {
            var cache = player.getServer().getUserCache();
            if (cache != null) {
                var profileOpt = cache.getByUuid(this.owner);
                if (profileOpt.isPresent()) {
                    ownerName = profileOpt.get().getName();
                }
            }
        }
        return new AuctionBlockData(this.pos, ownerUuid, ownerName);
    }

    @Nullable
    @Override
    public ScreenHandler createMenu(int syncId, net.minecraft.entity.player.PlayerInventory playerInventory, PlayerEntity player) {
        return new com.shopmod.block.screen.AuctionBlockScreenHandler(syncId, playerInventory, this);
    }

    public void checkResetStats() {
        long now = System.currentTimeMillis();
        if (now - lastStatsResetTime >= 86400000L) {
            todayEarnings = 0.0;
            todaySalesCount = 0;
            lastStatsResetTime = now;
            this.markDirty();
        }
    }

    public double getTodayEarnings() { return todayEarnings; }
    public int getTodaySalesCount() { return todaySalesCount; }
    public double getOverallEarnings() { return overallEarnings; }
    public int getOverallSalesCount() { return overallSalesCount; }

    public void addSaleRecord(String buyerName, ItemStack stack, double price) {
        checkResetStats();
        
        todayEarnings += price;
        todaySalesCount += stack.getCount();
        overallEarnings += price;
        overallSalesCount += stack.getCount();

        String itemName = stack.getName().getString();
        String record = "§a" + buyerName + " §7bought §f" + stack.getCount() + "x " + itemName + " §7for §f$" + String.format(java.util.Locale.US, "%.2f", price);
        salesHistory.add(0, record); // Newest first
        while (salesHistory.size() > 10) {
            salesHistory.remove(salesHistory.size() - 1);
        }
        this.markDirty();
    }

    public List<String> getSalesHistory() {
        return salesHistory;
    }

    public static void tick(World world, BlockPos pos, BlockState state, AuctionBlockEntity blockEntity) {
        if (world.isClient) return;
        blockEntity.tickCounter++;
        
        // Bob and spin every tick
        if (blockEntity.displayEntityUuid != null && world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
            net.minecraft.entity.Entity entity = serverWorld.getEntity(blockEntity.displayEntityUuid);
            if (entity instanceof net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity display) {
                double bob = Math.sin(blockEntity.tickCounter * 0.1) * 0.05;
                float yaw = (blockEntity.tickCounter * 4.0f) % 360.0f; // Spin speed
                display.setYaw(yaw);
                display.setPosition(pos.getX() + 0.5, pos.getY() + 1.3 + bob, pos.getZ() + 0.5);
                display.setBillboardMode(net.minecraft.entity.decoration.DisplayEntity.BillboardMode.FIXED);
            }
        }

        if (blockEntity.tickCounter % 60 == 0) { // Cycle every 3 seconds (60 ticks)
            blockEntity.updateDisplayEntity(world, pos);
        }
    }

    private void setDisplayScale(net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity display, float scale) {
        try {
            java.lang.reflect.Field scaleField;
            try {
                scaleField = net.minecraft.entity.decoration.DisplayEntity.class.getDeclaredField("SCALE");
            } catch (NoSuchFieldException e) {
                scaleField = net.minecraft.entity.decoration.DisplayEntity.class.getDeclaredField("field_42402"); // Intermediary fallback
            }
            scaleField.setAccessible(true);
            @SuppressWarnings("unchecked")
            net.minecraft.entity.data.TrackedData<org.joml.Vector3f> scaleKey = (net.minecraft.entity.data.TrackedData<org.joml.Vector3f>) scaleField.get(null);
            display.getDataTracker().set(scaleKey, new org.joml.Vector3f(scale, scale, scale));
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to set display scale via reflection", e);
        }
    }

    private void setDisplayTeleportDuration(net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity display, int duration) {
        try {
            java.lang.reflect.Field field;
            try {
                field = net.minecraft.entity.decoration.DisplayEntity.class.getDeclaredField("TELEPORT_DURATION");
            } catch (NoSuchFieldException e) {
                field = net.minecraft.entity.decoration.DisplayEntity.class.getDeclaredField("field_45114"); // Intermediary fallback
            }
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            net.minecraft.entity.data.TrackedData<java.lang.Integer> key = (net.minecraft.entity.data.TrackedData<java.lang.Integer>) field.get(null);
            display.getDataTracker().set(key, duration);
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to set display teleport duration via reflection", e);
        }
    }

    public void updateDisplayEntity(World world, BlockPos pos) {
        if (world.isClient) return;
        
        List<ItemStack> activeItems = new ArrayList<>();
        for (int i = 0; i < size(); i++) {
            ItemStack stack = getStack(i);
            if (!stack.isEmpty() && getPrice(i) > 0) {
                activeItems.add(stack);
            }
        }

        if (activeItems.isEmpty()) {
            removeDisplayEntity();
            return;
        }

        if (displayItemIndex >= activeItems.size()) {
            displayItemIndex = 0;
        }
        ItemStack toDisplay = activeItems.get(displayItemIndex);
        displayItemIndex = (displayItemIndex + 1) % activeItems.size();

        net.minecraft.entity.Entity entity = null;
        if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
            if (displayEntityUuid != null) {
                entity = serverWorld.getEntity(displayEntityUuid);
            }

            // Clean up duplicates / orphaned entities at this block
            net.minecraft.util.math.Box searchBox = new net.minecraft.util.math.Box(pos).expand(0.1);
            List<net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity> displays = serverWorld.getEntitiesByClass(
                net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity.class,
                searchBox,
                e -> true
            );

            if (!displays.isEmpty()) {
                if (entity == null) {
                    entity = displays.get(0);
                    displayEntityUuid = entity.getUuid();
                }
                for (net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity display : displays) {
                    if (display != entity) {
                        display.discard();
                    }
                }
            }

            if (entity == null) {
                net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity display = new net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity(
                    net.minecraft.entity.EntityType.ITEM_DISPLAY,
                    serverWorld
                );
                display.setPosition(pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5);
                display.setBillboardMode(net.minecraft.entity.decoration.DisplayEntity.BillboardMode.FIXED);
                setDisplayScale(display, 0.5f);
                setDisplayTeleportDuration(display, 3);
                serverWorld.spawnEntity(display);
                entity = display;
                displayEntityUuid = display.getUuid();
            } else if (entity instanceof net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity display) {
                display.setBillboardMode(net.minecraft.entity.decoration.DisplayEntity.BillboardMode.FIXED);
                setDisplayScale(display, 0.5f);
                setDisplayTeleportDuration(display, 3);
            }

            if (entity instanceof net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity itemDisplay) {
                if (!ItemStack.areEqual(itemDisplay.getItemStack(), toDisplay)) {
                    itemDisplay.setItemStack(toDisplay.copy());
                }
            }
        }
    }

    public void removeDisplayEntity() {
        if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
            if (displayEntityUuid != null) {
                net.minecraft.entity.Entity entity = serverWorld.getEntity(displayEntityUuid);
                if (entity != null) {
                    entity.discard();
                }
            }
            net.minecraft.util.math.Box searchBox = new net.minecraft.util.math.Box(pos).expand(0.1);
            List<net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity> displays = serverWorld.getEntitiesByClass(
                net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity.class,
                searchBox,
                e -> true
            );
            for (net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity display : displays) {
                display.discard();
            }
        }
        displayEntityUuid = null;
    }
}

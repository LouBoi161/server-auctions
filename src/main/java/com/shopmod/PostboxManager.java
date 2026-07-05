package com.shopmod;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PostboxManager {
    private static File getFile(MinecraftServer server) {
        return server.getSavePath(net.minecraft.util.WorldSavePath.ROOT).resolve("shop_mod/postbox.dat").toFile();
    }
    private static final Map<UUID, List<ItemStack>> postboxes = new HashMap<>();

    public static void load(MinecraftServer server) {
        postboxes.clear();
        File file = getFile(server);
        if (!file.exists()) return;

        try {
            NbtCompound nbt = NbtIo.readCompressed(file.toPath(), NbtSizeTracker.ofUnlimitedBytes());
            RegistryWrapper.WrapperLookup registries = server.getRegistryManager();

            for (String key : nbt.getKeys()) {
                UUID playerUuid = UUID.fromString(key);
                NbtList list = nbt.getList(key, NbtElement.COMPOUND_TYPE);
                List<ItemStack> items = new ArrayList<>();
                for (int i = 0; i < list.size(); i++) {
                    NbtCompound itemNbt = list.getCompound(i);
                    ItemStack stack = ItemStack.fromNbtOrEmpty(registries, itemNbt);
                    if (!stack.isEmpty()) {
                        items.add(stack);
                    }
                }
                if (!items.isEmpty()) {
                    postboxes.put(playerUuid, items);
                }
            }
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to load postbox data", e);
        }
    }

    public static void save(MinecraftServer server) {
        try {
            File file = getFile(server);
            if (!file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }

            NbtCompound nbt = new NbtCompound();
            RegistryWrapper.WrapperLookup registries = server.getRegistryManager();

            for (Map.Entry<UUID, List<ItemStack>> entry : postboxes.entrySet()) {
                NbtList list = new NbtList();
                for (ItemStack stack : entry.getValue()) {
                    if (!stack.isEmpty()) {
                        list.add(stack.toNbt(registries));
                    }
                }
                if (!list.isEmpty()) {
                    nbt.put(entry.getKey().toString(), list);
                }
            }

            NbtIo.writeCompressed(nbt, file.toPath());
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to save postbox data", e);
        }
    }

    public static List<ItemStack> getMail(UUID player) {
        return postboxes.getOrDefault(player, new ArrayList<>());
    }

    public static void addMail(MinecraftServer server, UUID player, ItemStack stack) {
        if (stack.isEmpty()) return;
        List<ItemStack> items = postboxes.computeIfAbsent(player, k -> new ArrayList<>());
        items.add(stack.copy());
        save(server);
    }

    public static void clearMail(MinecraftServer server, UUID player) {
        postboxes.remove(player);
        save(server);
    }
}

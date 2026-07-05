package com.shopmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class EconomyManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MinecraftServer currentServer;
    private static Map<UUID, Double> balances = new HashMap<>();

    private static File getFile(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("shop_mod/economy.json").toFile();
    }

    public static void load(MinecraftServer server) {
        currentServer = server;
        balances = new HashMap<>();
        File file = getFile(server);
        if (!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }

        if (file.exists()) {
            try (FileReader reader = new FileReader(file)) {
                Type type = new TypeToken<Map<UUID, Double>>() {}.getType();
                Map<UUID, Double> loaded = GSON.fromJson(reader, type);
                if (loaded != null) {
                    balances = loaded;
                }
            } catch (Exception e) {
                ShopMod.LOGGER.error("Failed to load economy data", e);
            }
        }
    }

    public static void save() {
        if (currentServer == null) return;
        File file = getFile(currentServer);
        try (FileWriter writer = new FileWriter(file)) {
            GSON.toJson(balances, writer);
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to save economy data", e);
        }
    }

    public static double getBalance(UUID player) {
        return balances.getOrDefault(player, 0.0);
    }

    public static void setBalance(UUID player, double amount) {
        balances.put(player, amount);
        save();
    }

    public static void addBalance(UUID player, double amount) {
        setBalance(player, getBalance(player) + amount);
    }

    public static boolean hasBalance(UUID player, double amount) {
        return getBalance(player) >= amount;
    }

    public static boolean removeBalance(UUID player, double amount) {
        if (hasBalance(player, amount)) {
            setBalance(player, getBalance(player) - amount);
            return true;
        }
        return false;
    }

    public static Map<UUID, Double> getAllBalances() {
        return balances;
    }
}

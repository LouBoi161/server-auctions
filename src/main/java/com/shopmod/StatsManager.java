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

public class StatsManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MinecraftServer currentServer;
    
    public static class PlayerStats {
        public double earnedSell = 0.0;
        public double earnedAuction = 0.0;
        public double earnedAuctionBlock = 0.0;
        public double spentAuction = 0.0;
        public double spentAuctionBlock = 0.0;
    }

    private static Map<UUID, PlayerStats> stats = new HashMap<>();

    private static File getFile(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("shop_mod/stats.json").toFile();
    }

    public static void load(MinecraftServer server) {
        currentServer = server;
        stats = new HashMap<>();
        File file = getFile(server);
        if (!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }

        if (file.exists()) {
            try (FileReader reader = new FileReader(file)) {
                Type type = new TypeToken<Map<UUID, PlayerStats>>() {}.getType();
                Map<UUID, PlayerStats> loaded = GSON.fromJson(reader, type);
                if (loaded != null) {
                    stats = loaded;
                }
            } catch (Exception e) {
                ShopMod.LOGGER.error("Failed to load stats data", e);
            }
        }
    }

    public static void save() {
        if (currentServer == null) return;
        File file = getFile(currentServer);
        try (FileWriter writer = new FileWriter(file)) {
            GSON.toJson(stats, writer);
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to save stats data", e);
        }
    }

    private static PlayerStats getOrCreateStats(UUID player) {
        return stats.computeIfAbsent(player, k -> new PlayerStats());
    }

    public static PlayerStats getStats(UUID player) {
        return getOrCreateStats(player);
    }

    public static void addEarnedSell(UUID player, double amount) {
        getOrCreateStats(player).earnedSell += amount;
        save();
    }

    public static void addEarnedAuction(UUID player, double amount) {
        getOrCreateStats(player).earnedAuction += amount;
        save();
    }

    public static void addEarnedAuctionBlock(UUID player, double amount) {
        getOrCreateStats(player).earnedAuctionBlock += amount;
        save();
    }

    public static void addSpentAuction(UUID player, double amount) {
        getOrCreateStats(player).spentAuction += amount;
        save();
    }

    public static void addSpentAuctionBlock(UUID player, double amount) {
        getOrCreateStats(player).spentAuctionBlock += amount;
        save();
    }
}

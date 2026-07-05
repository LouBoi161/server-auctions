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

public class OfflineEarningsManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MinecraftServer currentServer;
    private static Map<UUID, Double> offlineEarnings = new HashMap<>();

    private static File getFile(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("shop_mod/offline_earnings.json").toFile();
    }

    public static void load(MinecraftServer server) {
        currentServer = server;
        offlineEarnings = new HashMap<>();
        File file = getFile(server);
        if (!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }

        if (file.exists()) {
            try (FileReader reader = new FileReader(file)) {
                Type type = new TypeToken<Map<UUID, Double>>() {}.getType();
                Map<UUID, Double> loaded = GSON.fromJson(reader, type);
                if (loaded != null) {
                    offlineEarnings = loaded;
                }
            } catch (Exception e) {
                ShopMod.LOGGER.error("Failed to load offline earnings data", e);
            }
        }
    }

    public static void save() {
        if (currentServer == null) return;
        File file = getFile(currentServer);
        try (FileWriter writer = new FileWriter(file)) {
            GSON.toJson(offlineEarnings, writer);
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to save offline earnings data", e);
        }
    }

    public static void addEarnings(UUID player, double amount) {
        if (amount <= 0.0) return;
        offlineEarnings.put(player, offlineEarnings.getOrDefault(player, 0.0) + amount);
        save();
    }

    public static double claimEarnings(UUID player) {
        Double amount = offlineEarnings.remove(player);
        if (amount != null && amount > 0.0) {
            save();
            return amount;
        }
        return 0.0;
    }
}

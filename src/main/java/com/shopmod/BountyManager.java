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

public class BountyManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MinecraftServer currentServer;
    private static Map<UUID, Double> bounties = new HashMap<>();

    private static File getFile(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("shop_mod/bounties.json").toFile();
    }

    public static void load(MinecraftServer server) {
        currentServer = server;
        bounties = new HashMap<>();
        File file = getFile(server);
        if (!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }

        if (file.exists()) {
            try (FileReader reader = new FileReader(file)) {
                Type type = new TypeToken<Map<UUID, Double>>() {}.getType();
                Map<UUID, Double> loaded = GSON.fromJson(reader, type);
                if (loaded != null) {
                    bounties = loaded;
                }
            } catch (Exception e) {
                ShopMod.LOGGER.error("Failed to load bounty data", e);
            }
        }
    }

    public static void save() {
        if (currentServer == null) return;
        File file = getFile(currentServer);
        try (FileWriter writer = new FileWriter(file)) {
            GSON.toJson(bounties, writer);
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to save bounty data", e);
        }
    }

    public static double getBounty(UUID player) {
        return bounties.getOrDefault(player, 0.0);
    }

    public static void setBounty(UUID player, double amount) {
        if (amount <= 0.0) {
            bounties.remove(player);
        } else {
            bounties.put(player, amount);
        }
        save();
    }

    public static void addBounty(UUID player, double amount) {
        setBounty(player, getBounty(player) + amount);
    }

    public static Map<UUID, Double> getAllBounties() {
        return bounties;
    }
}

package com.shopmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.HashMap;
import java.util.Map;

public class PriceConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MinecraftServer currentServer;

    public static class PriceData {
        public double defaultFallbackPrice = 0.0;
        public Map<String, Double> itemPrices = new HashMap<>();
    }

    private static PriceData priceData = new PriceData();

    private static File getFile(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("shop_mod/prices.json").toFile();
    }

    public static void load(MinecraftServer server) {
        currentServer = server;
        priceData = new PriceData();
        File file = getFile(server);
        if (!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
        }

        if (file.exists()) {
            try (FileReader reader = new FileReader(file)) {
                // Try to read as PriceData
                PriceData loaded = GSON.fromJson(reader, PriceData.class);
                if (loaded != null && loaded.itemPrices != null) {
                    priceData = loaded;
                } else {
                    // Try parsing as the old Map format to migrate it
                    try (FileReader reader2 = new FileReader(file)) {
                        java.lang.reflect.Type oldType = new com.google.gson.reflect.TypeToken<Map<String, Double>>() {}.getType();
                        Map<String, Double> oldMap = GSON.fromJson(reader2, oldType);
                        if (oldMap != null) {
                            priceData.itemPrices.putAll(oldMap);
                        }
                    } catch (Exception e) {
                        ShopMod.LOGGER.error("Failed to migrate old prices format", e);
                    }
                }
            } catch (Exception e) {
                ShopMod.LOGGER.error("Failed to load prices data", e);
            }
        }

        // Ensure all registered items are in the map
        boolean updated = false;
        for (Identifier id : Registries.ITEM.getIds()) {
            String key = id.toString();
            if (!priceData.itemPrices.containsKey(key)) {
                priceData.itemPrices.put(key, 0.0);
                updated = true;
            }
        }
        if (updated) {
            save();
        }
    }

    public static void save() {
        if (currentServer == null) return;
        File file = getFile(currentServer);
        try (FileWriter writer = new FileWriter(file)) {
            GSON.toJson(priceData, writer);
        } catch (Exception e) {
            ShopMod.LOGGER.error("Failed to save prices data", e);
        }
    }

    public static double getPrice(Item item) {
        Identifier id = Registries.ITEM.getId(item);
        if (id == null) return 0.0;
        
        double price = priceData.itemPrices.getOrDefault(id.toString(), 0.0);
        if (price > 0.0) {
            return price;
        }
        return priceData.defaultFallbackPrice;
    }

    public static void setPrice(Item item, double price) {
        Identifier id = Registries.ITEM.getId(item);
        if (id != null) {
            priceData.itemPrices.put(id.toString(), price);
            save();
        }
    }

    public static double getDefaultFallbackPrice() {
        return priceData.defaultFallbackPrice;
    }

    public static void setDefaultFallbackPrice(double price) {
        priceData.defaultFallbackPrice = price;
        save();
    }
}

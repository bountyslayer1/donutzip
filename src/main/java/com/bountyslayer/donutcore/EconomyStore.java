package com.bountyslayer.donutcore;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class EconomyStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("donutcore-economy.json");
    private static final Map<String, Long> BALANCES = new HashMap<>();

    private EconomyStore() {}

    public static synchronized void load() {
        BALANCES.clear();
        if (!Files.exists(FILE)) return;
        try {
            BalanceFile data = GSON.fromJson(Files.readString(FILE), BalanceFile.class);
            if (data != null && data.balances != null) BALANCES.putAll(data.balances);
        } catch (Exception exception) {
            System.err.println("[DonutCore] Could not load economy file: " + exception.getMessage());
        }
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(new BalanceFile(BALANCES)));
        } catch (IOException exception) {
            System.err.println("[DonutCore] Could not save economy file: " + exception.getMessage());
        }
    }

    public static synchronized long balance(UUID player) {
        return BALANCES.getOrDefault(player.toString(), 0L);
    }

    public static synchronized void deposit(UUID player, long amount) {
        if (amount <= 0) return;
        BALANCES.merge(player.toString(), amount, Math::addExact);
    }

    public static synchronized boolean withdraw(UUID player, long amount) {
        if (amount <= 0) return false;
        long current = balance(player);
        if (current < amount) return false;
        BALANCES.put(player.toString(), current - amount);
        return true;
    }

    public static synchronized java.util.List<String> topBalances(int limit) {
        return BALANCES.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(limit)
            .map(e -> e.getKey().substring(0, 8) + ": $" + e.getValue())
            .toList();
    }

    private static final class BalanceFile {
        private Map<String, Long> balances;
        private BalanceFile(Map<String, Long> balances) {
            this.balances = new HashMap<>(balances);
        }
    }
}

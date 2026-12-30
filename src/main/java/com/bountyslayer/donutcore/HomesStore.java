package com.bountyslayer.donutcore;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class HomesStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("donutcore-homes.json");
    private static final Map<String, Map<String, Home>> HOMES = new HashMap<>();
    private HomesStore() {}

    public static synchronized void load() {
        HOMES.clear();
        try {
            if (Files.exists(FILE)) {
                Data data = GSON.fromJson(Files.readString(FILE), Data.class);
                if (data != null && data.players != null) HOMES.putAll(data.players);
            }
        } catch (Exception e) {
            System.err.println("[DonutCore] Could not load homes: " + e.getMessage());
        }
    }

    public static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(new Data(HOMES)));
        } catch (Exception e) {
            System.err.println("[DonutCore] Could not save homes: " + e.getMessage());
        }
    }

    public static synchronized Map<String, Home> list(UUID id) {
        return new HashMap<>(HOMES.getOrDefault(id.toString(), Map.of()));
    }

    public static synchronized boolean set(ServerPlayer player, String name) {
        String key = clean(name);
        Map<String, Home> homes = HOMES.computeIfAbsent(player.getUUID().toString(), ignored -> new HashMap<>());
        if (!homes.containsKey(key) && homes.size() >= 4) return false;
        homes.put(key, new Home(player.level().dimension().location().toString(),
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        save();
        return true;
    }

    public static synchronized boolean delete(UUID id, String name) {
        Map<String, Home> homes = HOMES.get(id.toString());
        if (homes == null || homes.remove(clean(name)) == null) return false;
        save();
        return true;
    }

    public static synchronized boolean rename(UUID id, String oldName, String newName) {
        Map<String, Home> homes = HOMES.get(id.toString());
        if (homes == null || !homes.containsKey(clean(oldName))) return false;
        String next = clean(newName);
        if (!homes.containsKey(next) && homes.size() >= 4) return false;
        Home h = homes.remove(clean(oldName));
        homes.put(next, h);
        save();
        return true;
    }

    public static synchronized boolean teleport(ServerPlayer player, String name) {
        Home h = HOMES.getOrDefault(player.getUUID().toString(), Map.of()).get(clean(name));
        if (h == null) return false;
        Level target = player.serverLevel();
        if (!target.dimension().location().toString().equals(h.dimension)) {
            for (Level level : player.getServer().getAllLevels()) {
                if (level.dimension().location().toString().equals(h.dimension)) { target = level; break; }
            }
        }
        if (!target.dimension().location().toString().equals(h.dimension)) return false;
        player.teleportTo(target, h.x, h.y, h.z, java.util.Set.of(), h.yaw, h.pitch);
        return true;
    }

    private static String clean(String name) {
        return name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
    }

    public static final class Home {
        public String dimension;
        public double x, y, z;
        public float yaw, pitch;
        public Home(String dimension, double x, double y, double z, float yaw, float pitch) {
            this.dimension=dimension; this.x=x; this.y=y; this.z=z; this.yaw=yaw; this.pitch=pitch;
        }
    }
    private static final class Data {
        Map<String, Map<String, Home>> players;
        Data(Map<String, Map<String, Home>> players) { this.players=players; }
    }
}

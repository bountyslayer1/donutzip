package com.bountyslayer.donutcore;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import java.nio.file.*;
import java.util.*;

public final class SpawnerStore {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("donutcore-spawners.json");
    private static final Gson G=new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String,Data> PLAYERS=new HashMap<>();
    private static long ticks;
    private SpawnerStore(){}
    public static synchronized void load(){try{if(Files.exists(FILE)){DataFile d=G.fromJson(Files.readString(FILE),DataFile.class);if(d!=null&&d.players!=null)PLAYERS.putAll(d.players);}}catch(Exception e){System.err.println("[DonutCore] Spawner load: "+e.getMessage());}}
    public static synchronized void save(){try{Files.createDirectories(FILE.getParent());Files.writeString(FILE,G.toJson(new DataFile(PLAYERS)));}catch(Exception e){System.err.println("[DonutCore] Spawner save: "+e.getMessage());}}
    public static synchronized long shards(UUID id){return data(id).shards;}
    public static synchronized boolean buy(UUID id,String type,long price){if(!List.of("skeleton","zombie","creeper","spider","iron_golem","villager").contains(type))return false;Data d=data(id);if(d.shards<300||!EconomyStore.withdraw(id,price))return false;d.shards-=300;d.counts.merge(type,1,Integer::sum);save();EconomyStore.save();return true;}
    public static synchronized int count(UUID id,String type){return data(id).counts.getOrDefault(type,0);}
    public static synchronized Map<String,Integer> counts(UUID id){return new HashMap<>(data(id).counts);}
    public static synchronized Map<String,Long> storage(UUID id){return new HashMap<>(data(id).storage);}
    public static synchronized long collect(UUID id,String type){Data d=data(id);long amount=d.storage.getOrDefault(type,0L);d.storage.put(type,0L);save();return amount;}
    public static synchronized void init(){ServerTickEvents.END_SERVER_TICK.register(server->{ticks++;if(ticks%1200==0){for(var p:server.getPlayerList().getPlayers()){Data d=data(p.getUUID());d.shards++;}save();}if(ticks%400==0){for(Data d:PLAYERS.values()){for(var e:d.counts.entrySet()){String drop=switch(e.getKey()){case "skeleton"->"bone";case "zombie"->"rotten_flesh";case "creeper"->"gunpowder";case "spider"->"string";case "iron_golem"->"iron_ingot";default->"emerald";};d.storage.merge(drop,(long)e.getValue(),Long::sum);}}save();}});}
    private static Data data(UUID id){return PLAYERS.computeIfAbsent(id.toString(),k->new Data());}
    private static final class Data{long shards;Map<String,Integer>counts=new HashMap<>();Map<String,Long>storage=new HashMap<>();}
    private static final class DataFile{Map<String,Data>players;DataFile(Map<String,Data>p){players=p;}}
}
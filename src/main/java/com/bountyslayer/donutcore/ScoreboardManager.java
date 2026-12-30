package com.bountyslayer.donutcore;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import java.util.Locale;

public final class ScoreboardManager {
    private static int ticks;
    private ScoreboardManager(){}
    public static void init(){
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(++ticks%40!=0)return;
            ensureObjective(server);
            for(ServerPlayer p:server.getPlayerList().getPlayers()) update(server,p);
        });
    }
    private static void ensureObjective(MinecraftServer s){
        if(s.getScoreboard().getObjective("donutcore")==null){
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"scoreboard objectives add donutcore dummy \"DonutCore Stats\"");
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"scoreboard objectives setdisplay sidebar donutcore");
        }
    }
    private static void update(MinecraftServer s,ServerPlayer p){
        int kills=p.getStats().getValue(Stats.CUSTOM,Stats.PLAYER_KILLS);
        int deaths=p.getStats().getValue(Stats.CUSTOM,Stats.DEATHS);
        int playTicks=p.getStats().getValue(Stats.CUSTOM,Stats.PLAY_TIME);
        double kd=deaths==0?kills:(double)kills/deaths;
        String name=p.getName().getString().replaceAll("[^A-Za-z0-9_]","");
        set(s,"\"Money: $"+EconomyStore.balance(p.getUUID())+"\"",EconomyStore.balance(p.getUUID()));
        set(s,"\"Kills: "+name+"\"",kills);
        set(s,"\"Playtime: "+(playTicks/72000)+"m "+name+"\"",playTicks/1200);
        set(s,"\"K/D: "+String.format(Locale.ROOT,"%.2f",kd)+" "+name+"\"", (int)Math.round(kd*100));
    }
    private static void set(MinecraftServer s,String holder,long score){
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"scoreboard players set "+holder+" donutcore "+Math.max(0,Math.min(Integer.MAX_VALUE,score)));
    }
}
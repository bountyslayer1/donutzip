package com.bountyslayer.donutcore;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.*;

public final class CoreSystems {
    private static final Map<UUID,UUID> TPA=new HashMap<>();
    private static final Map<String,double[]> WARPS=new HashMap<>();
    private static final Map<UUID,Long> REWARD=new HashMap<>();
    private static final Map<UUID,Set<String>> SETTINGS=new HashMap<>();
    private static final Map<Integer,Auction> AUCTIONS=new LinkedHashMap<>();
    private static int nextAuction=1;
    private CoreSystems(){}
    public static void register(){
        CommandRegistrationCallback.EVENT.register((d,r,e)->{
            d.register(Commands.literal("settings").executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();c.getSource().sendSuccess(()->Component.literal("Your toggles: "+SETTINGS.getOrDefault(p.getUUID(),Set.of())+" | Available: fullbright, sellconfirm, buyconfirm"),false);return 1;})
                .then(Commands.argument("toggle",StringArgumentType.word()).executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();String k=StringArgumentType.getString(c,"toggle").toLowerCase(Locale.ROOT);if(!List.of("fullbright","sellconfirm","buyconfirm","deleteconfirm").contains(k)){c.getSource().sendFailure(Component.literal("Unknown setting."));return 0;}Set<String>s=SETTINGS.computeIfAbsent(p.getUUID(),x->new HashSet<>());if(!s.add(k))s.remove(k);c.getSource().sendSuccess(()->Component.literal(k+" is now "+(s.contains(k)?"ON":"OFF")+"."),false);return 1;})));
            d.register(Commands.literal("daily").executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();long now=p.level().getServer().overworld().getDayTime();long last=REWARD.getOrDefault(p.getUUID(),Long.MIN_VALUE);if(last!=Long.MIN_VALUE&&now-last<24000){c.getSource().sendFailure(Component.literal("Daily reward already claimed. Try again after the next in-game day."));return 0;}REWARD.put(p.getUUID(),now);EconomyStore.deposit(p.getUUID(),1000);EconomyStore.save();c.getSource().sendSuccess(()->Component.literal("Daily reward: $1,000."),false);return 1;}));
            d.register(Commands.literal("warp").then(Commands.argument("name",StringArgumentType.word()).executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();String n=StringArgumentType.getString(c,"name").toLowerCase(Locale.ROOT);double[]v=WARPS.get(n);if(v==null){c.getSource().sendFailure(Component.literal("Warp not found."));return 0;}p.teleportTo(p.serverLevel(),v[0],v[1],v[2],Set.of(),p.getYRot(),p.getXRot());return 1;})));
            d.register(Commands.literal("setwarp").requires(s->s.hasPermission(2)).then(Commands.argument("name",StringArgumentType.word()).executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();WARPS.put(StringArgumentType.getString(c,"name").toLowerCase(Locale.ROOT),new double[]{p.getX(),p.getY(),p.getZ()});c.getSource().sendSuccess(()->Component.literal("Warp saved."),false);return 1;})));
            d.register(Commands.literal("delwarp").requires(s->s.hasPermission(2)).then(Commands.argument("name",StringArgumentType.word()).executes(c->{boolean ok=WARPS.remove(StringArgumentType.getString(c,"name").toLowerCase(Locale.ROOT))!=null;c.getSource().sendSuccess(()->Component.literal(ok?"Warp deleted.":"Warp not found."),false);return ok?1:0;})));
            d.register(Commands.literal("tpa").then(Commands.argument("player",EntityArgument.player()).executes(c->{ServerPlayer from=c.getSource().getPlayerOrException(),to=EntityArgument.getPlayer(c,"player");if(from==to)return 0;TPA.put(to.getUUID(),from.getUUID());to.sendSystemMessage(Component.literal(from.getName().getString()+" requested to teleport to you. Use /tpaccept."));c.getSource().sendSuccess(()->Component.literal("Teleport request sent."),false);return 1;})));
            d.register(Commands.literal("tpaccept").executes(c->{ServerPlayer to=c.getSource().getPlayerOrException();UUID id=TPA.remove(to.getUUID());if(id==null){c.getSource().sendFailure(Component.literal("No pending request."));return 0;}ServerPlayer from=to.getServer().getPlayerList().getPlayer(id);if(from==null)return 0;from.teleportTo(to.serverLevel(),to.getX(),to.getY(),to.getZ(),Set.of(),to.getYRot(),to.getXRot());from.sendSystemMessage(Component.literal("Teleport request accepted."));return 1;})));
            d.register(Commands.literal("tpdeny").executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();return TPA.remove(p.getUUID())==null?0:1;}));
            d.register(Commands.literal("leaderboard").executes(c->{var top=EconomyStore.topBalances(10);c.getSource().sendSuccess(()->Component.literal("Top balances: "+top),false);return 1;}));
            d.register(Commands.literal("kit").then(Commands.argument("name",StringArgumentType.word()).executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();String n=StringArgumentType.getString(c,"name");if(!n.equalsIgnoreCase("starter")){c.getSource().sendFailure(Component.literal("Available kit: starter."));return 0;}p.getInventory().add(new ItemStack(Items.IRON_SWORD));p.getInventory().add(new ItemStack(Items.IRON_PICKAXE));p.getInventory().add(new ItemStack(Items.COOKED_BEEF,16));c.getSource().sendSuccess(()->Component.literal("Starter kit delivered."),false);return 1;})));
            d.register(Commands.literal("auction").executes(c->{c.getSource().sendSuccess(()->Component.literal("Auctions: "+AUCTIONS.values().stream().map(a->"#"+a.id+" "+a.item+" $"+a.price+" seller="+a.sellerName).toList()),false);return 1;})
                .then(Commands.literal("sell").then(Commands.argument("price",LongArgumentType.longArg(1)).executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();ItemStack held=p.getMainHandItem();long price=LongArgumentType.getLong(c,"price");if(held.isEmpty())return 0;ItemStack copy=held.copy();p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);int id=nextAuction++;AUCTIONS.put(id,new Auction(id,p.getUUID(),p.getName().getString(),copy,price));c.getSource().sendSuccess(()->Component.literal("Listed auction #"+id),false);return 1;})))
                .then(Commands.literal("buy").then(Commands.argument("id",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1)).executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();int id=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"id");Auction a=AUCTIONS.get(id);if(a==null||a.owner.equals(p.getUUID())||!EconomyStore.withdraw(p.getUUID(),a.price))return 0;AUCTIONS.remove(id);EconomyStore.deposit(a.owner,a.price);p.getInventory().add(a.item.copy());EconomyStore.save();return 1;}))));
        });
    }
    private static final class Auction{int id;UUID owner;String sellerName;ItemStack item;long price;Auction(int i,UUID o,String n,ItemStack s,long p){id=i;owner=o;sellerName=n;item=s;price=p;}}
}
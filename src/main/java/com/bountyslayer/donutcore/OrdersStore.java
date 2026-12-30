package com.bountyslayer.donutcore;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import java.nio.file.*;
import java.util.*;

public final class OrdersStore {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("donutcore-orders.json");
    private static final Gson G=new GsonBuilder().setPrettyPrinting().create();
    private static final Map<Integer,Order> ORDERS=new LinkedHashMap<>();
    private static int nextId=1;
    private OrdersStore(){}
    public static synchronized void load(){ try { if(Files.exists(FILE)){ Data d=G.fromJson(Files.readString(FILE),Data.class); if(d!=null){ORDERS.clear();if(d.orders!=null)ORDERS.putAll(d.orders);nextId=Math.max(1,d.nextId);} } }catch(Exception e){System.err.println("[DonutCore] Orders load: "+e.getMessage());}}
    public static synchronized void save(){try{Files.createDirectories(FILE.getParent());Files.writeString(FILE,G.toJson(new Data(ORDERS,nextId)));}catch(Exception e){System.err.println("[DonutCore] Orders save: "+e.getMessage());}}
    public static synchronized Order create(ServerPlayer buyer,String item,int qty,long total){
        ResourceLocation id=ResourceLocation.tryParse(item.contains(":")?item:"minecraft:"+item);
        if(id==null||!BuiltInRegistries.ITEM.containsKey(id)||qty<1||qty>2304||total<1)return null;
        if(!EconomyStore.withdraw(buyer.getUUID(),total))return null;
        Order o=new Order(nextId++,buyer.getUUID().toString(),buyer.getName().getString(),id.toString(),qty,total);
        ORDERS.put(o.id,o);save();EconomyStore.save();return o;
    }
    public static synchronized Order get(int id){return ORDERS.get(id);}
    public static synchronized Collection<Order> all(){return new ArrayList<>(ORDERS.values());}
    public static synchronized boolean fulfil(ServerPlayer seller,int id){
        Order o=ORDERS.get(id); if(o==null||o.status!=0||seller.getUUID().toString().equals(o.buyer))return false;
        ResourceLocation key=ResourceLocation.tryParse(o.item); if(key==null||!BuiltInRegistries.ITEM.containsKey(key))return false;
        var item=BuiltInRegistries.ITEM.get(key);
        // Validate the full quantity before removing anything; failed fulfilments must never eat items.
        int available=0;
        for(int i=0;i<seller.getInventory().getContainerSize();i++){
            ItemStack stack=seller.getInventory().getItem(i);
            if(!stack.isEmpty()&&stack.getItem()==item)available+=stack.getCount();
        }
        if(available<o.quantity)return false;
        int left=o.quantity;
        for(int i=0;i<seller.getInventory().getContainerSize()&&left>0;i++){
            ItemStack stack=seller.getInventory().getItem(i);
            if(stack.isEmpty()||stack.getItem()!=item)continue;
            int take=Math.min(left,stack.getCount());stack.shrink(take);left-=take;
        }
        EconomyStore.deposit(seller.getUUID(),o.payment);o.status=1;o.seller=seller.getUUID().toString();o.sellerName=seller.getName().getString();save();EconomyStore.save();return true;
    }
    public static synchronized boolean cancel(ServerPlayer buyer,int id){
        Order o=ORDERS.get(id);if(o==null||o.status!=0||!o.buyer.equals(buyer.getUUID().toString()))return false;
        o.status=2;EconomyStore.deposit(buyer.getUUID(),o.payment);save();EconomyStore.save();return true;
    }
    public static final class Order {public int id,quantity,status;public String buyer,buyerName,item,seller,sellerName;public long payment;Order(int id,String b,String n,String i,int q,long p){this.id=id;buyer=b;buyerName=n;item=i;quantity=q;payment=p;}}
    private static final class Data {Map<Integer,Order> orders;int nextId;Data(Map<Integer,Order> o,int n){orders=o;nextId=n;}}
}
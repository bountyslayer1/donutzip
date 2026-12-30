package com.bountyslayer.donutcore;

import com.mojang.brigadier.arguments.LongArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

public final class DonutCore implements ModInitializer {
    private static final Map<Item, Long> SELL_PRICES = new HashMap<>();

    static {
        SELL_PRICES.put(Items.OAK_LOG, 8L);
        SELL_PRICES.put(Items.SPRUCE_LOG, 8L);
        SELL_PRICES.put(Items.OAK_PLANKS, 2L);
        SELL_PRICES.put(Items.SPRUCE_PLANKS, 2L);
        SELL_PRICES.put(Items.COAL, 3L);
        SELL_PRICES.put(Items.RAW_IRON, 6L);
        SELL_PRICES.put(Items.RAW_GOLD, 8L);
        SELL_PRICES.put(Items.RAW_COPPER, 2L);
        SELL_PRICES.put(Items.REDSTONE, 3L);
        SELL_PRICES.put(Items.DIAMOND, 100L);
        SELL_PRICES.put(Items.EMERALD, 35L);
    }

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> { EconomyStore.load(); HomesStore.load(); OrdersStore.load(); SpawnerStore.load(); SpawnerStore.init(); ScoreboardManager.init(); CoreSystems.register(); });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> { EconomyStore.save(); HomesStore.save(); OrdersStore.save(); SpawnerStore.save(); });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(Commands.literal("money")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    context.getSource().sendSuccess(() -> Component.literal("Balance: $" + EconomyStore.balance(player.getUUID())), false);
                    return 1;
                }));

            dispatcher.register(Commands.literal("balance")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    context.getSource().sendSuccess(() -> Component.literal("Balance: $" + EconomyStore.balance(player.getUUID())), false);
                    return 1;
                }));

            dispatcher.register(Commands.literal("pay")
                .then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("amount", LongArgumentType.longArg(1))
                .executes(context -> {
                    ServerPlayer sender = context.getSource().getPlayerOrException();
                    ServerPlayer target = EntityArgument.getPlayer(context, "player");
                    long amount = LongArgumentType.getLong(context, "amount");
                    if (sender.getUUID().equals(target.getUUID())) {
                        context.getSource().sendFailure(Component.literal("You cannot pay yourself."));
                        return 0;
                    }
                    if (!EconomyStore.withdraw(sender.getUUID(), amount)) {
                        context.getSource().sendFailure(Component.literal("You do not have enough money."));
                        return 0;
                    }
                    EconomyStore.deposit(target.getUUID(), amount);
                    EconomyStore.save();
                    context.getSource().sendSuccess(() -> Component.literal("Paid $" + amount + " to " + target.getName().getString() + "."), false);
                    target.sendSystemMessage(Component.literal("You received $" + amount + " from " + sender.getName().getString() + "."));
                    return 1;
                }))));

            dispatcher.register(Commands.literal("stats")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    context.getSource().sendSuccess(() -> Component.literal(
                        "Stats for " + player.getName().getString() + " | Balance: $" + EconomyStore.balance(player.getUUID())
                        + " | Kills: " + player.getStats().getValue(net.minecraft.stats.Stats.CUSTOM, net.minecraft.stats.Stats.PLAYER_KILLS)
                    ), false);
                    return 1;
                }));

            dispatcher.register(Commands.literal("sell")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    long total = 0;
                    int soldStacks = 0;
                    for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                        ItemStack stack = player.getInventory().getItem(slot);
                        Long price = SELL_PRICES.get(stack.getItem());
                        if (price == null || stack.isEmpty()) continue;
                        long payout = Math.multiplyExact(price, stack.getCount());
                        total = Math.addExact(total, payout);
                        stack.setCount(0);
                        soldStacks++;
                    }
                    if (total == 0) {
                        context.getSource().sendFailure(Component.literal("You have no supported items to sell."));
                        return 0;
                    }
                    EconomyStore.deposit(player.getUUID(), total);
                    EconomyStore.save();
                    long paid = total;
                    int stacks = soldStacks;
                    context.getSource().sendSuccess(() -> Component.literal("Sold " + stacks + " stacks/items for $" + paid + "."), false);
                    return 1;
                }));


            dispatcher.register(Commands.literal("home")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    HomeMenu.open(player);
                    return 1;
                })
                .then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                    .executes(context -> {
                        ServerPlayer player = context.getSource().getPlayerOrException();
                        String name = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "name");
                        if (!HomesStore.teleport(player, name)) {
                            context.getSource().sendFailure(Component.literal("Home not found or its dimension is unavailable. Use /home to open your homes menu."));
                            return 0;
                        }
                        context.getSource().sendSuccess(() -> Component.literal("Teleported to home '" + name + "'."), false);
                        return 1;
                    })));

            dispatcher.register(Commands.literal("sethome")
                .then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                    .executes(context -> {
                        ServerPlayer player = context.getSource().getPlayerOrException();
                        String name = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "name");
                        if (!HomesStore.set(player, name)) {
                            context.getSource().sendFailure(Component.literal("You already have 4 homes. Delete one with /delhome <name> first."));
                            return 0;
                        }
                        context.getSource().sendSuccess(() -> Component.literal("Saved home '" + name + "'."), false);
                        return 1;
                    })));

            dispatcher.register(Commands.literal("delhome")
                .then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                    .executes(context -> {
                        ServerPlayer player = context.getSource().getPlayerOrException();
                        String name = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "name");
                        if (!HomesStore.delete(player.getUUID(), name)) {
                            context.getSource().sendFailure(Component.literal("Home not found."));
                            return 0;
                        }
                        context.getSource().sendSuccess(() -> Component.literal("Deleted home '" + name + "'."), false);
                        return 1;
                    })));

            dispatcher.register(Commands.literal("renamehome")
                .then(Commands.argument("oldName", com.mojang.brigadier.arguments.StringArgumentType.word())
                .then(Commands.argument("newName", com.mojang.brigadier.arguments.StringArgumentType.word())
                    .executes(context -> {
                        ServerPlayer player = context.getSource().getPlayerOrException();
                        String oldName = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "oldName");
                        String newName = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "newName");
                        if (!HomesStore.rename(player.getUUID(), oldName, newName)) {
                            context.getSource().sendFailure(Component.literal("Could not rename that home. Check its name."));
                            return 0;
                        }
                        context.getSource().sendSuccess(() -> Component.literal("Renamed home '" + oldName + "' to '" + newName + "'."), false);
                        return 1;
                    })));


            dispatcher.register(Commands.literal("orders")
                .executes(ctx -> {
                    ServerPlayer p=ctx.getSource().getPlayerOrException();
                    ctx.getSource().sendSuccess(() -> Component.literal("Open orders: "+OrdersStore.all().stream().filter(o->o.status==0).map(o->"#"+o.id+" "+o.quantity+"x "+o.item+" for $"+o.payment+" by "+o.buyerName).toList()),false); return 1;
                })
                .then(Commands.literal("create")
                    .then(Commands.argument("item",com.mojang.brigadier.arguments.StringArgumentType.word())
                    .then(Commands.argument("quantity",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,2304))
                    .then(Commands.argument("totalPrice",LongArgumentType.longArg(1))
                    .executes(ctx -> {ServerPlayer p=ctx.getSource().getPlayerOrException();var o=OrdersStore.create(p,com.mojang.brigadier.arguments.StringArgumentType.getString(ctx,"item"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx,"quantity"),LongArgumentType.getLong(ctx,"totalPrice"));if(o==null){ctx.getSource().sendFailure(Component.literal("Invalid item/order or insufficient balance."));return 0;}ctx.getSource().sendSuccess(()->Component.literal("Order #"+o.id+" created. $"+o.payment+" is held in escrow."),false);return 1;})))))
                .then(Commands.literal("fulfil").then(Commands.argument("id",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1)).executes(ctx->{ServerPlayer p=ctx.getSource().getPlayerOrException();int id=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx,"id");if(!OrdersStore.fulfil(p,id)){ctx.getSource().sendFailure(Component.literal("Could not fulfil order. Check it is open, you are not the buyer, and you have all requested items."));return 0;}ctx.getSource().sendSuccess(()->Component.literal("Order fulfilled and escrow paid."),false);return 1;})))
                .then(Commands.literal("cancel").then(Commands.argument("id",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1)).executes(ctx->{ServerPlayer p=ctx.getSource().getPlayerOrException();int id=com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx,"id");if(!OrdersStore.cancel(p,id)){ctx.getSource().sendFailure(Component.literal("Only the owner can cancel an open order."));return 0;}ctx.getSource().sendSuccess(()->Component.literal("Order cancelled and escrow refunded."),false);return 1;}))));

            dispatcher.register(Commands.literal("spawner")
                .executes(ctx->{ServerPlayer p=ctx.getSource().getPlayerOrException();ctx.getSource().sendSuccess(()->Component.literal("Shards: "+SpawnerStore.shards(p.getUUID())+" | spawners: "+SpawnerStore.counts(p.getUUID())+" | storage: "+SpawnerStore.storage(p.getUUID())),false);return 1;})
                .then(Commands.literal("buy").then(Commands.argument("type",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx->{ServerPlayer p=ctx.getSource().getPlayerOrException();String type=com.mojang.brigadier.arguments.StringArgumentType.getString(ctx,"type").toLowerCase(java.util.Locale.ROOT);if(!SpawnerStore.buy(p.getUUID(),type,20_000_000L)){ctx.getSource().sendFailure(Component.literal("Purchase failed. Valid types: skeleton, zombie, creeper, spider, iron_golem, villager. Requires 300 shards and $20,000,000."));return 0;}ctx.getSource().sendSuccess(()->Component.literal("Purchased one "+type+" spawner. It produces simulated drops into storage."),false);return 1;})))
                .then(Commands.literal("collect").then(Commands.argument("drop",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx->{ServerPlayer p=ctx.getSource().getPlayerOrException();String drop=com.mojang.brigadier.arguments.StringArgumentType.getString(ctx,"drop");long amount=SpawnerStore.collect(p.getUUID(),drop);if(amount==0){ctx.getSource().sendFailure(Component.literal("No stored "+drop+"."));return 0;}var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("minecraft:"+drop));int left=(int)Math.min(amount,Integer.MAX_VALUE);while(left>0){int give=Math.min(left,item.getDefaultMaxStackSize());if(!p.getInventory().add(new ItemStack(item,give)))p.drop(new ItemStack(item,give),false);left-=give;}ctx.getSource().sendSuccess(()->Component.literal("Collected "+amount+" "+drop+"."),false);return 1;}))));

            dispatcher.register(Commands.literal("shop")
                .executes(context -> {
                    context.getSource().sendSuccess(() -> Component.literal(
                        "DonutCore Shop prices: Oak/Spruce logs $8 each; planks $2; coal $3; raw iron $6; raw gold $8; raw copper $2; redstone $3; diamond $100; emerald $35. Use /sell to sell supported items."
                    ), false);
                    return 1;
                }));
        });
    }
}

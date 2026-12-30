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
        ServerLifecycleEvents.SERVER_STARTED.register(server -> EconomyStore.load());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> EconomyStore.save());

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

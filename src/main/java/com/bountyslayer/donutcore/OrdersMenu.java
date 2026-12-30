package com.bountyslayer.donutcore;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public final class OrdersMenu {
    private static final int PAGE_SIZE = 45;
    private OrdersMenu() {}

    public static void open(ServerPlayer player) { open(player, 0); }

    private static void open(ServerPlayer player, int page) {
        List<OrdersStore.Order> open = OrdersStore.all().stream()
            .filter(order -> order.status == 0)
            .sorted((a, b) -> Integer.compare(b.id, a.id))
            .toList();
        int pages = Math.max(1, (open.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int current = Math.max(0, Math.min(page, pages - 1));
        SimpleContainer contents = new SimpleContainer(54);
        contents.setItem(4, named(Items.BOOK, "DonutCore | Orders",
            "Open orders: " + open.size(),
            "Click an order to fulfil it, or cancel your own.",
            "Create: /orders create <item> <quantity> <totalPrice>"));
        int start = current * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && start + i < open.size(); i++) {
            OrdersStore.Order order = open.get(start + i);
            ResourceLocation key = ResourceLocation.tryParse(order.item);
            Item item = key != null && BuiltInRegistries.ITEM.containsKey(key)
                ? BuiltInRegistries.ITEM.get(key) : Items.PAPER;
            boolean own = order.buyer.equals(player.getUUID().toString());
            contents.setItem(i, named(item, "Order #" + order.id,
                "Item: " + order.item,
                "Quantity: " + order.quantity,
                "Total payment: $" + order.payment,
                "Buyer: " + order.buyerName,
                own ? "Click to CANCEL and refund." : "Click to FULFIL if you have the items."));
        }
        contents.setItem(45, named(Items.ARROW, "Previous page"));
        contents.setItem(49, named(Items.PAPER, "Page " + (current + 1) + "/" + pages,
            "Orders are paid from escrow when fulfilled."));
        contents.setItem(53, named(Items.ARROW, "Next page"));
        contents.setItem(50, named(Items.BARRIER, "Close"));
        player.openMenu(new SimpleMenuProvider((id, inv, p) ->
            new Menu(id, inv, contents, player, open, current, pages),
            Component.literal("DonutCore | Orders")));
    }

    private static ItemStack named(Item item, String name, String... lore) {
        ItemStack stack = new ItemStack(item);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(net.minecraft.core.component.DataComponents.LORE,
            new net.minecraft.world.item.component.ItemLore(
                java.util.Arrays.stream(lore).map(Component::literal).toList()));
        return stack;
    }

    private static final class Menu extends ChestMenu {
        private final ServerPlayer owner;
        private final List<OrdersStore.Order> orders;
        private final int page;
        private final int pages;

        Menu(int id, Inventory inv, SimpleContainer contents, ServerPlayer owner,
             List<OrdersStore.Order> orders, int page, int pages) {
            super(net.minecraft.world.inventory.MenuType.GENERIC_9x6, id, inv, contents, 6);
            this.owner = owner;
            this.orders = orders;
            this.page = page;
            this.pages = pages;
        }

        @Override
        public void clicked(int slotId, int button, ClickType clickType,
                            net.minecraft.world.entity.player.Player player) {
            if (player != owner || slotId < 0 || slotId >= 54) return;
            if (slotId == 50) { player.closeContainer(); return; }
            if (slotId == 45 && page > 0) { OrdersMenu.open(owner, page - 1); return; }
            if (slotId == 53 && page + 1 < pages) { OrdersMenu.open(owner, page + 1); return; }
            if (slotId < 0 || slotId >= PAGE_SIZE) return;
            int index = page * PAGE_SIZE + slotId;
            if (index >= orders.size()) return;
            OrdersStore.Order order = orders.get(index);
            boolean success;
            if (order.buyer.equals(owner.getUUID().toString())) {
                success = OrdersStore.cancel(owner, order.id);
                owner.sendSystemMessage(Component.literal(success
                    ? "Order #" + order.id + " cancelled. Your $" + order.payment + " escrow was refunded."
                    : "That order can no longer be cancelled."));
            } else {
                success = OrdersStore.fulfil(owner, order.id);
                owner.sendSystemMessage(Component.literal(success
                    ? "Order #" + order.id + " fulfilled. You received $" + order.payment + "."
                    : "Could not fulfil order. Check that it is still open and you have all requested items."));
            }
            if (success) OrdersMenu.open(owner, page);
        }
    }
}

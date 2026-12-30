package com.bountyslayer.donutcore;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ShopMenu {
    private static final Map<Item, Long> PRICES = new LinkedHashMap<>();
    static {
        PRICES.put(Items.OAK_LOG, 8L);
        PRICES.put(Items.SPRUCE_LOG, 8L);
        PRICES.put(Items.OAK_PLANKS, 2L);
        PRICES.put(Items.SPRUCE_PLANKS, 2L);
        PRICES.put(Items.COAL, 3L);
        PRICES.put(Items.RAW_IRON, 6L);
        PRICES.put(Items.RAW_GOLD, 8L);
        PRICES.put(Items.RAW_COPPER, 2L);
        PRICES.put(Items.REDSTONE, 3L);
        PRICES.put(Items.DIAMOND, 100L);
        PRICES.put(Items.EMERALD, 35L);
    }

    private ShopMenu() {}

    public static void open(ServerPlayer player) {
        SimpleContainer inventory = new SimpleContainer(54);
        inventory.setItem(4, named(Items.EMERALD, "DonutCore Shop", "Click an item to buy one."));
        int slot = 10;
        for (Map.Entry<Item, Long> entry : PRICES.entrySet()) {
            inventory.setItem(slot, named(entry.getKey(), entry.getKey().getDescription().getString(),
                "Price: $" + entry.getValue(), "Click to purchase 1."));
            slot += 2;
        }
        inventory.setItem(49, named(Items.BARRIER, "Close"));
        player.openMenu(new SimpleMenuProvider((id, inv, p) ->
            new Menu(id, inv, inventory, player), Component.literal("DonutCore | Shop")));
    }

    private static ItemStack named(Item item, String name, String... lore) {
        ItemStack stack = new ItemStack(item);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(net.minecraft.core.component.DataComponents.LORE,
            new net.minecraft.world.item.component.ItemLore(java.util.Arrays.stream(lore).map(Component::literal).toList()));
        return stack;
    }

    private static final class Menu extends ChestMenu {
        private final ServerPlayer owner;
        Menu(int id, Inventory inv, SimpleContainer contents, ServerPlayer owner) {
            super(net.minecraft.world.inventory.MenuType.GENERIC_9x6, id, inv, contents, 6);
            this.owner = owner;
        }
        @Override
        public void clicked(int slotId, int button, ClickType clickType, net.minecraft.world.entity.player.Player player) {
            if (player != owner || slotId < 0 || slotId >= 54) return;
            if (slotId == 49) { player.closeContainer(); return; }
            int index = (slotId - 10) / 2;
            if (slotId >= 10 && slotId <= 30 && (slotId - 10) % 2 == 0 && index < PRICES.size()) {
                Item item = PRICES.keySet().stream().skip(index).findFirst().orElse(null);
                if (item == null) return;
                long price = PRICES.get(item);
                if (!EconomyStore.withdraw(owner.getUUID(), price)) {
                    owner.sendSystemMessage(Component.literal("Not enough money. Price: $" + price));
                    return;
                }
                ItemStack bought = new ItemStack(item);
                if (!owner.getInventory().add(bought)) owner.drop(bought, false);
                EconomyStore.save();
                owner.sendSystemMessage(Component.literal("Purchased " + item.getDescription().getString() + " for $" + price + "."));
                return;
            }
        }
    }
}

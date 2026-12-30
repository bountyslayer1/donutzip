package com.bountyslayer.donutcore;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.ContainerListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class HomeMenu {
    private HomeMenu() {}

    public static void open(ServerPlayer player) {
        Map<String, HomesStore.Home> homes = HomesStore.list(player.getUUID());
        List<String> names = new ArrayList<>(homes.keySet());
        names.sort(Comparator.naturalOrder());
        SimpleContainer container = new SimpleContainer(54);
        container.setItem(4, new ItemStack(Items.COMPASS));
        for (int i = 0; i < names.size() && i < 4; i++) {
            container.setItem(20 + i * 2, new ItemStack(Items.ENDER_PEARL));
        }
        container.setItem(49, new ItemStack(Items.BARRIER));
        container.addListener(new ContainerListener() {
            @Override
            public void containerChanged(Container changed) {
                // Container listeners are notified after the menu click updates a slot.
            }
        });
        player.openMenu(new SimpleMenuProvider((id, inventory, p) ->
                new HomeChestMenu(id, inventory, container, names, player),
                Component.literal("DonutCore | Homes")));
    }

    private static final class HomeChestMenu extends ChestMenu {
        private final List<String> names;
        private final ServerPlayer owner;
        private final SimpleContainer contents;
        HomeChestMenu(int id, Inventory inventory, SimpleContainer container, List<String> names, ServerPlayer owner) {
            super(net.minecraft.world.inventory.MenuType.GENERIC_9x6, id, inventory, container, 6);
            this.names = List.copyOf(names);
            this.owner = owner;
            this.contents = container;
        }

        @Override
        public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType clickType,
                            net.minecraft.world.entity.player.Player player) {
            if (player != owner || slotId < 0 || slotId >= 54) return;
            if (slotId == 49) {
                player.closeContainer();
                return;
            }
            int index = (slotId - 20) / 2;
            if (slotId >= 20 && slotId <= 26 && (slotId - 20) % 2 == 0 && index < names.size()) {
                String name = names.get(index);
                if (HomesStore.teleport(owner, name)) {
                    owner.sendSystemMessage(Component.literal("Teleported to home '" + name + "'."));
                } else {
                    owner.sendSystemMessage(Component.literal("That home is in a dimension that is not available."));
                }
                player.closeContainer();
                return;
            }
            super.clicked(slotId, button, clickType, player);
        }
    }
}

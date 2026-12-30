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

public final class SellMenu {
    private static final Map<Item, Long> PRICES = new LinkedHashMap<>();
    static {
        PRICES.put(Items.OAK_LOG, 8L); PRICES.put(Items.SPRUCE_LOG, 8L);
        PRICES.put(Items.OAK_PLANKS, 2L); PRICES.put(Items.SPRUCE_PLANKS, 2L);
        PRICES.put(Items.COAL, 3L); PRICES.put(Items.RAW_IRON, 6L);
        PRICES.put(Items.RAW_GOLD, 8L); PRICES.put(Items.RAW_COPPER, 2L);
        PRICES.put(Items.REDSTONE, 3L); PRICES.put(Items.DIAMOND, 100L);
        PRICES.put(Items.EMERALD, 35L);
    }
    private SellMenu() {}

    public static void open(ServerPlayer player) {
        SimpleContainer contents = new SimpleContainer(54);
        contents.setItem(4, named(Items.GOLD_INGOT, "DonutCore Sell", "Click the gold block to sell supported items", "from your inventory."));
        int slot=10;
        for (Map.Entry<Item,Long> e:PRICES.entrySet()) {
            contents.setItem(slot,named(e.getKey(),e.getKey().getDescription().getString(),"Sell price: $"+e.getValue()+" each"));
            slot+=2;
        }
        contents.setItem(49,named(Items.GOLD_BLOCK,"SELL INVENTORY","Confirm sale of supported items."));
        contents.setItem(53,named(Items.BARRIER,"Close"));
        player.openMenu(new SimpleMenuProvider((id,inv,p)->new Menu(id,inv,contents,player),Component.literal("DonutCore | Sell")));
    }

    private static ItemStack named(Item item,String name,String... lore) {
        ItemStack stack=new ItemStack(item);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(name));
        stack.set(net.minecraft.core.component.DataComponents.LORE,new net.minecraft.world.item.component.ItemLore(java.util.Arrays.stream(lore).map(Component::literal).toList()));
        return stack;
    }

    private static final class Menu extends ChestMenu {
        private final ServerPlayer owner;
        Menu(int id,Inventory inv,SimpleContainer contents,ServerPlayer owner) {
            super(net.minecraft.world.inventory.MenuType.GENERIC_9x6,id,inv,contents,6);
            this.owner=owner;
        }
        @Override
        public void clicked(int slotId,int button,ClickType clickType,net.minecraft.world.entity.player.Player player) {
            if(player!=owner||slotId<0||slotId>=54)return;
            if(slotId==53){player.closeContainer();return;}
            if(slotId!=49)return;
            long total=0; int count=0;
            for(int i=0;i<owner.getInventory().getContainerSize();i++){
                ItemStack stack=owner.getInventory().getItem(i);
                Long price=PRICES.get(stack.getItem());
                if(stack.isEmpty()||price==null)continue;
                total=Math.addExact(total,Math.multiplyExact(price,stack.getCount()));
                count+=stack.getCount(); stack.setCount(0);
            }
            if(total<=0){owner.sendSystemMessage(Component.literal("You have no supported items to sell."));return;}
            EconomyStore.deposit(owner.getUUID(),total); EconomyStore.save();
            owner.sendSystemMessage(Component.literal("Sold "+count+" items for $"+total+"."));
            owner.closeContainer();
        }
    }
}

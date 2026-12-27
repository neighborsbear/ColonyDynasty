package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 아이템 등록. */
public final class ModItems {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ColonyDynasty.MOD_ID);

    public static final RegistryObject<Item> CHARTER = item("dynasty_charter", DynastyItem.Kind.CHARTER, 16);
    public static final RegistryObject<Item> CONTRACT = item("marriage_contract", DynastyItem.Kind.CONTRACT, 1);
    public static final RegistryObject<Item> CHRONICLE = item("dynasty_chronicle", DynastyItem.Kind.CHRONICLE, 1);

    private ModItems() {
    }

    private static RegistryObject<Item> item(String name, DynastyItem.Kind kind, int stack) {
        return ITEMS.register(name, () -> new DynastyItem(kind, new Item.Properties().stacksTo(stack)));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                ITEMS.getEntries().forEach(event::accept);
            }
        });
    }
}

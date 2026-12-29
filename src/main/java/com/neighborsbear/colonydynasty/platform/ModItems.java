package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.core.Coin;
import com.neighborsbear.colonydynasty.core.Good;
import com.neighborsbear.colonydynasty.core.Mint;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** 아이템과 블록 등록. */
public final class ModItems {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ColonyDynasty.MOD_ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ColonyDynasty.MOD_ID);

    public static final RegistryObject<Item> CHARTER = item("dynasty_charter", DynastyItem.Kind.CHARTER, 16);
    public static final RegistryObject<Item> CONTRACT = item("marriage_contract", DynastyItem.Kind.CONTRACT, 1);
    public static final RegistryObject<Item> CHRONICLE = item("dynasty_chronicle", DynastyItem.Kind.CHRONICLE, 1);
    public static final RegistryObject<Item> ELIXIR = ITEMS.register("elixir_herb", () -> new DynastyItem(DynastyItem.Kind.ELIXIR, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
    /** 테스트용 불임 치유 약. 쓰면 플레이어의 불임 판정이 없어진다. */
    public static final RegistryObject<Item> CURE = item("cure_draught", DynastyItem.Kind.CURE, 1);
    public static final RegistryObject<Item> CROWN =ITEMS.register("crown", () -> new CrownItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Block> THRONE = BLOCKS.register("throne", () -> new ThroneBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_PLANKS).noOcclusion()));
    public static final RegistryObject<Item> THRONE_ITEM = ITEMS.register("throne", () -> new BlockItem(THRONE.get(), new Item.Properties()));
    public static final RegistryObject<Block> EXCHANGE = BLOCKS.register("exchange_counter", () -> new ExchangeBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_PLANKS).noOcclusion()));
    public static final RegistryObject<Item> EXCHANGE_ITEM = ITEMS.register("exchange_counter", () -> new BlockItem(EXCHANGE.get(), new Item.Properties()));
    public static final RegistryObject<Block> TOY_CHEST = BLOCKS.register("toy_chest", () -> new ToyChestBlock(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion()));
    public static final RegistryObject<Item> TOY_CHEST_ITEM = ITEMS.register("toy_chest", () -> new BlockItem(TOY_CHEST.get(), new Item.Properties()));
    private static final Map<Good, RegistryObject<Item>> GOODS = new EnumMap<>(Good.class);
    private static final Map<String, RegistryObject<Item>> COINS = new HashMap<>();

    static {
        for (Good good : Good.values()) {
            GOODS.put(good, ITEMS.register(good.key(), () -> new Item(new Item.Properties())));
        }
        for (Mint mint : Mint.values()) {
            for (Coin coin : Coin.values()) {
                COINS.put(mint.item(coin), ITEMS.register(mint.item(coin), () -> new Item(new Item.Properties())));
            }
        }
    }

    private ModItems() {
    }

    private static RegistryObject<Item> item(String name, DynastyItem.Kind kind, int stack) {
        return ITEMS.register(name, () -> new DynastyItem(kind, new Item.Properties().stacksTo(stack)));
    }

    public static Item good(Good good) {
        return GOODS.get(good).get();
    }

    public static Item coin(Mint mint, Coin coin) {
        return COINS.get(mint.item(coin)).get();
    }

    public static Item elixir() {
        return ELIXIR.get();
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                ITEMS.getEntries().forEach(event::accept);
            }
        });
    }
}

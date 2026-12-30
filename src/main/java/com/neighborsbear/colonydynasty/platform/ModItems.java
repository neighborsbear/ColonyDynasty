package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.core.Coin;
import com.neighborsbear.colonydynasty.core.Good;
import com.neighborsbear.colonydynasty.core.Mint;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** 아이템과 블록 등록. */
public final class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ColonyDynasty.MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ColonyDynasty.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ColonyDynasty.MOD_ID);

    public static final DeferredItem<Item> CHARTER = item("dynasty_charter", DynastyItem.Kind.CHARTER, 16);
    public static final DeferredItem<Item> CONTRACT = item("marriage_contract", DynastyItem.Kind.CONTRACT, 1);
    public static final DeferredItem<Item> CHRONICLE = item("dynasty_chronicle", DynastyItem.Kind.CHRONICLE, 1);
    public static final DeferredItem<Item> ELIXIR = ITEMS.register("elixir_herb", () -> new DynastyItem(DynastyItem.Kind.ELIXIR, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
    /** 불임 치료제. 허공이나 사람에게 쓰면 불임을 치료한다. */
    public static final DeferredItem<Item> CURE = item("cure_draught", DynastyItem.Kind.CURE, 16);
    public static final DeferredItem<Item> CROWN =ITEMS.register("crown", () -> new CrownItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    /** 인장. 집단의 수장이 받는다. */
    public static final DeferredItem<Item> SIGNET = ITEMS.register("signet", () -> new SignetItem(new Item.Properties().stacksTo(1)));
    /** 조약서. 두 집단이 맺은 조약을 적는다. */
    public static final DeferredItem<Item> TREATY = ITEMS.register("treaty", () -> new TreatyItem(new Item.Properties().stacksTo(1)));
    /** 봉한 편지. 서명한 책을 인장으로 봉한 것이다. */
    public static final DeferredItem<Item> SEALED_LETTER = ITEMS.register("sealed_letter", () -> new SealedLetterItem(new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<Block> THRONE = BLOCKS.register("throne", () -> new ThroneBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DARK_OAK_PLANKS).noOcclusion()));
    public static final DeferredItem<Item> THRONE_ITEM = ITEMS.register("throne", () -> new BlockItem(THRONE.get(), new Item.Properties()));
    public static final DeferredBlock<Block> EXCHANGE = BLOCKS.register("exchange_counter", () -> new ExchangeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DARK_OAK_PLANKS).noOcclusion()));
    public static final DeferredItem<Item> EXCHANGE_ITEM = ITEMS.register("exchange_counter", () -> new BlockItem(EXCHANGE.get(), new Item.Properties()));
    public static final DeferredBlock<Block> TOY_CHEST = BLOCKS.register("toy_chest", () -> new ToyChestBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).noOcclusion()));
    public static final DeferredItem<Item> TOY_CHEST_ITEM = ITEMS.register("toy_chest", () -> new BlockItem(TOY_CHEST.get(), new Item.Properties()));
    /** 밧줄. 쓰러진 적을 묶는다. */
    public static final DeferredItem<Item> ROPE = ITEMS.register("rope", () -> new Item(new Item.Properties()));
    /** 그물. 던져 맞힌 병사를 잠시 묶고, 두 번 맞히면 쓰러뜨린다. */
    public static final DeferredItem<Item> NET = ITEMS.register("net", () -> new ThrowItem(new Item.Properties().stacksTo(16)));
    /** 수면약. 던지면 떨어진 자리 둘레의 병사에게 약 기운을 준다. */
    public static final DeferredItem<Item> DRAUGHT = ITEMS.register("sleeping_draught", () -> new ThrowItem(new Item.Properties().stacksTo(16)));
    /** 마비 화살. 맞을 때마다 병사에게 약 기운을 준다. */
    public static final DeferredItem<Item> NUMBING_ARROW = ITEMS.register("numbing_arrow", () -> new NumbingArrowItem(new Item.Properties()));
    /** 올가미 덫. 땅에 놓으면 밟은 적이 묶인다. */
    public static final DeferredBlock<Block> SNARE = BLOCKS.register("snare", () -> new SnareBlock(BlockBehaviour.Properties.of().noCollission().noOcclusion().strength(0.2F).sound(SoundType.WOOL)));
    public static final DeferredItem<Item> SNARE_ITEM = ITEMS.register("snare", () -> new BlockItem(SNARE.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SnareBlockEntity>> SNARE_ENTITY = BLOCK_ENTITIES.register("snare",
            () -> BlockEntityType.Builder.of(SnareBlockEntity::new, SNARE.get()).build(null));
    private static final Map<Good, DeferredItem<Item>> GOODS = new EnumMap<>(Good.class);
    private static final Map<String, DeferredItem<Item>> WARES = new HashMap<>();
    private static final Map<String, DeferredItem<Item>> COINS = new HashMap<>();

    static {
        for (Good good : Good.values()) {
            GOODS.put(good, ITEMS.register(good.key(), () -> Wares.create(good.key())));
        }
        for (String name : Wares.NAMES) {
            WARES.put(name, ITEMS.register(name, () -> Wares.create(name)));
        }
        for (Mint mint : Mint.values()) {
            for (Coin coin : Coin.values()) {
                COINS.put(mint.item(coin), ITEMS.register(mint.item(coin), () -> new Item(new Item.Properties())));
            }
        }
    }

    private ModItems() {
    }

    private static DeferredItem<Item> item(String name, DynastyItem.Kind kind, int stack) {
        return ITEMS.register(name, () -> new DynastyItem(kind, new Item.Properties().stacksTo(stack)));
    }

    public static Item good(Good good) {
        return GOODS.get(good).get();
    }

    /** 특산품 아이템. 이름은 Wares.NAMES 가운데 하나다. */
    public static Item ware(String name) {
        return WARES.get(name).get();
    }

    public static Item coin(Mint mint, Coin coin) {
        return COINS.get(mint.item(coin)).get();
    }

    public static Item signet() {
        return SIGNET.get();
    }

    public static Item treaty() {
        return TREATY.get();
    }

    public static Item sealedLetter() {
        return SEALED_LETTER.get();
    }

    public static Item rope() {
        return ROPE.get();
    }

    public static Item net() {
        return NET.get();
    }

    public static Item draught() {
        return DRAUGHT.get();
    }

    public static BlockEntityType<SnareBlockEntity> snareEntity() {
        return SNARE_ENTITY.get();
    }

    public static Item elixir() {
        return ELIXIR.get();
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                // 숨긴 특산품은 창작 탭에 넣지 않는다
                ITEMS.getEntries().forEach(item -> {
                    if (!Wares.hidden(item.getId().getPath())) {
                        event.accept(item.get());
                    }
                });
            }
        });
    }
}

package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.world.Hurl;
import com.neighborsbear.colonydynasty.world.PackLlama;
import com.neighborsbear.colonydynasty.world.Soldier;
import com.neighborsbear.colonydynasty.world.SiegeEngine;
import com.neighborsbear.colonydynasty.world.SiegeStone;
import com.neighborsbear.colonydynasty.world.ThroneSeat;
import com.neighborsbear.colonydynasty.world.Trooper;
import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.world.Townsman;
import com.neighborsbear.colonydynasty.world.TradeShip;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 엔티티 등록. 저장하지 않으므로 모드를 지워도 월드에 남지 않는다. */
public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ColonyDynasty.MOD_ID);

    public static final RegistryObject<EntityType<Townsman>> TOWNSMAN = ENTITIES.register("townsman",
            () -> EntityType.Builder.<Townsman>of(Townsman::new, MobCategory.MISC).sized(0.6F, 1.8F).noSave().clientTrackingRange(8).build("townsman"));
    /** MineColonies 경비병은 MONSTER로 분류된 것만 공격한다. */
    public static final RegistryObject<EntityType<Soldier>> SOLDIER = ENTITIES.register("soldier",
            () -> EntityType.Builder.<Soldier>of(Soldier::new, MobCategory.MONSTER).sized(0.6F, 1.8F).noSave().clientTrackingRange(8).build("soldier"));

    /** 우리 편 병사. 싸움 중에만 나온다. 적의 병사만 친다. */
    public static final RegistryObject<EntityType<Trooper>> TROOPER = ENTITIES.register("trooper",
            () -> EntityType.Builder.<Trooper>of(Trooper::new, MobCategory.MISC).sized(0.6F, 1.8F).noSave().clientTrackingRange(8).build("trooper"));

    /** 던져지는 그물과 수면약. */
    public static final RegistryObject<EntityType<Hurl>> HURL = ENTITIES.register("hurl",
            () -> EntityType.Builder.<Hurl>of(Hurl::new, MobCategory.MISC).sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build("hurl"));

    /** 상단의 짐을 지는 라마. */
    public static final RegistryObject<EntityType<PackLlama>> PACK_LLAMA = ENTITIES.register("pack_llama",
            () -> EntityType.Builder.<PackLlama>of(PackLlama::new, MobCategory.MISC).sized(0.9F, 1.87F).noSave().clientTrackingRange(8).build("pack_llama"));
    /** 바다를 건너는 배. */
    public static final RegistryObject<EntityType<TradeShip>> TRADE_SHIP = ENTITIES.register("trade_ship",
            () -> EntityType.Builder.<TradeShip>of(TradeShip::new, MobCategory.MISC).sized(1.375F, 0.5625F).noSave().clientTrackingRange(8).build("trade_ship"));

    /** 공성 무기 넷. 저장하지 않는다. 크기는 Engine이 정한다. */
    public static final RegistryObject<EntityType<SiegeEngine>> SIEGE_RAM = siege("siege_ram", Engine.RAM);
    public static final RegistryObject<EntityType<SiegeEngine>> SIEGE_CATAPULT = siege("siege_catapult", Engine.CATAPULT);
    public static final RegistryObject<EntityType<SiegeEngine>> SIEGE_TOWER = siege("siege_tower", Engine.TOWER);
    public static final RegistryObject<EntityType<SiegeEngine>> SIEGE_LADDER = siege("siege_ladder", Engine.LADDER);
    /** 투석기가 던지는 돌. */
    public static final RegistryObject<EntityType<SiegeStone>> SIEGE_STONE = ENTITIES.register("siege_stone",
            () -> EntityType.Builder.<SiegeStone>of(SiegeStone::new, MobCategory.MISC).sized(0.5F, 0.5F).noSave().clientTrackingRange(10).updateInterval(5).build("siege_stone"));

    private static RegistryObject<EntityType<SiegeEngine>> siege(String name, Engine kind) {
        return ENTITIES.register(name, () -> EntityType.Builder.<SiegeEngine>of(SiegeEngine::new, MobCategory.MISC)
                .sized((float) kind.width, (float) kind.height).noSave().clientTrackingRange(10).updateInterval(1).build(name));
    }

    /** 옥좌에 앉는 자리. */
    public static final RegistryObject<EntityType<ThroneSeat>> THRONE_SEAT = ENTITIES.register("throne_seat",
            () -> EntityType.Builder.<ThroneSeat>of(ThroneSeat::new, MobCategory.MISC).sized(0.5F, 0.5F).noSave().fireImmune().clientTrackingRange(8).build("throne_seat"));

    private ModEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(TOWNSMAN.get(), Townsman.attributes().build());
            event.put(SOLDIER.get(), Townsman.attributes().build());
            event.put(TROOPER.get(), Townsman.attributes().build());
            event.put(PACK_LLAMA.get(), Llama.createAttributes().build());
        });
    }
}

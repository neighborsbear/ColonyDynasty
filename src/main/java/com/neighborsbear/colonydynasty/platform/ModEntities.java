package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.world.Soldier;
import com.neighborsbear.colonydynasty.world.Townsman;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** 엔티티 등록. 저장하지 않으므로 모드를 지워도 월드에 남지 않는다. */
public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ColonyDynasty.MOD_ID);

    public static final Supplier<EntityType<Townsman>> TOWNSMAN = ENTITIES.register("townsman",
            () -> EntityType.Builder.<Townsman>of(Townsman::new, MobCategory.MISC).sized(0.6F, 1.8F).noSave().clientTrackingRange(8).build("townsman"));
    /** MineColonies 경비병은 MONSTER로 분류된 것만 공격한다. */
    public static final Supplier<EntityType<Soldier>> SOLDIER = ENTITIES.register("soldier",
            () -> EntityType.Builder.<Soldier>of(Soldier::new, MobCategory.MONSTER).sized(0.6F, 1.8F).noSave().clientTrackingRange(8).build("soldier"));

    private ModEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(TOWNSMAN.get(), Townsman.attributes().build());
            event.put(SOLDIER.get(), Townsman.attributes().build());
        });
    }
}

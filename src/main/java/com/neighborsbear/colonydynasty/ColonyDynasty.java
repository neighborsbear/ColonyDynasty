package com.neighborsbear.colonydynasty;

import com.mojang.logging.LogUtils;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import com.neighborsbear.colonydynasty.platform.ModEvents;
import com.neighborsbear.colonydynasty.platform.ModPieces;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.world.PirateRaid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

/** 모드의 시작점. */
@Mod(ColonyDynasty.MOD_ID)
public class ColonyDynasty {
    public static final String MOD_ID = "colonydynasty";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ColonyDynasty(IEventBus modBus, ModContainer container) {
        ModItems.register(modBus);
        ModEntities.register(modBus);
        ModPieces.register(modBus);
        ModEvents.register(modBus, container);
        PirateRaid.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, com.neighborsbear.colonydynasty.platform.ModConfig.SPEC);
    }
}

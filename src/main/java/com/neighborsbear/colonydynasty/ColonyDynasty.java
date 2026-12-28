package com.neighborsbear.colonydynasty;

import com.mojang.logging.LogUtils;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import com.neighborsbear.colonydynasty.platform.ModEvents;
import com.neighborsbear.colonydynasty.platform.ModPieces;
import com.neighborsbear.colonydynasty.platform.ModItems;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** 모드의 시작점. */
@Mod(ColonyDynasty.MOD_ID)
public class ColonyDynasty {
    public static final String MOD_ID = "colonydynasty";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ColonyDynasty() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.register(modBus);
        ModEntities.register(modBus);
        ModPieces.register(modBus);
        ModEvents.register(modBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, com.neighborsbear.colonydynasty.platform.ModConfig.SPEC);
    }
}

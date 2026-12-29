package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.world.VillageHarbor;
import com.neighborsbear.colonydynasty.world.VillageHouse;
import com.neighborsbear.colonydynasty.world.VillagePlan;
import com.neighborsbear.colonydynasty.world.WharfPier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** 땅과 함께 만들어지는 콜로니 마을의 조각. */
public final class ModPieces {
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ColonyDynasty.MOD_ID);

    public static final Supplier<StructurePieceType> PLAN = PIECES.register("village_plan", () -> (StructurePieceType) (context, tag) -> new VillagePlan(tag));
    public static final Supplier<StructurePieceType> HOUSE = PIECES.register("village_house", () -> (StructurePieceType) (context, tag) -> new VillageHouse(tag));

    public static final Supplier<StructurePieceType> HARBOR = PIECES.register("village_harbor", () -> (StructurePieceType) (context, tag) -> new VillageHarbor(tag));
    public static final Supplier<StructurePieceType> PIER = PIECES.register("village_pier", () -> (StructurePieceType) (context, tag) -> new WharfPier(tag));

    private ModPieces() {
    }

    public static void register(IEventBus modBus) {
        PIECES.register(modBus);
    }
}

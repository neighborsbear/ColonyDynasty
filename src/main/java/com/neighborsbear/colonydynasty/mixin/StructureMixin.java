package com.neighborsbear.colonydynasty.mixin;

import com.neighborsbear.colonydynasty.world.Kingdom;
import com.neighborsbear.colonydynasty.world.Settlements;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/** 마을이 생길 자리에 바닐라 건물 대신 콜로니 마을을 넣는다. */
@Mixin(Structure.class)
public abstract class StructureMixin {
    @Inject(method = "generate", at = @At("RETURN"), cancellable = true)
    private void colonydynasty$settle(RegistryAccess registries, ChunkGenerator generator, BiomeSource biomes, RandomState random, StructureTemplateManager templates, long seed,
                                      ChunkPos chunk, int references, LevelHeightAccessor heights, Predicate<Holder<Biome>> valid, CallbackInfoReturnable<StructureStart> callback) {
        StructureStart start = callback.getReturnValue();
        if (start.isValid() && Kingdom.crowds(generator, (Structure) (Object) this, chunk)) {
            callback.setReturnValue(StructureStart.INVALID_START);
        } else if (start.isValid() && Settlements.replaces(registries, (Structure) (Object) this)) {
            callback.setReturnValue(Settlements.replace(registries, start, generator, random, seed, chunk, references, heights));
        }
    }
}

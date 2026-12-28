package com.neighborsbear.colonydynasty.mixin;

import com.neighborsbear.colonydynasty.world.Kingdom;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 정해 둔 청크에 시작 왕국을 넣는다. */
@Mixin(ChunkGenerator.class)
public abstract class KingdomMixin {
    @Inject(method = "createStructures", at = @At("TAIL"))
    private void colonydynasty$settle(RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk, StructureTemplateManager templates, CallbackInfo callback) {
        Kingdom.settle((ChunkGenerator) (Object) this, registries, state, structures, chunk);
    }
}

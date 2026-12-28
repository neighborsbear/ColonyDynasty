package com.neighborsbear.colonydynasty.world;

import com.ldtteam.structurize.util.BlockInfo;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.platform.ModPieces;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.common.world.PieceBeardifierModifier;

/** 땅과 함께 만들어지는 건물 한 채. 바닐라 마을의 집처럼 청크마다 자기 몫만 놓는다. */
public class VillageHouse extends StructurePiece implements PieceBeardifierModifier {
    private final Land.Plot plot;
    private final String style;

    public VillageHouse(Land.Plot plot, String style, int height) {
        super(ModPieces.HOUSE.get(), 0, new BoundingBox(plot.x, plot.y, plot.z, plot.x + plot.width - 1, plot.y + height, plot.z + plot.depth - 1));
        this.plot = plot;
        this.style = style;
    }

    public VillageHouse(CompoundTag tag) {
        super(ModPieces.HOUSE.get(), tag);
        plot = WorldData.readPlot(tag.getCompound("plot"));
        style = tag.getString("style");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.put("plot", WorldData.writePlot(plot, new CompoundTag()));
        tag.putString("style", style);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        Villages.Design design = Villages.design(level.getLevel(), style, plot.kind, plot.level, plot.rotation);
        if (design == null) {
            return;
        }
        Villages.foundation(level, plot, box);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (BlockInfo info : design.blocks()) {
            int y = info.getPos().getY() - design.ground();
            pos.set(plot.x + info.getPos().getX(), plot.y + y, plot.z + info.getPos().getZ());
            if (pos.getX() >= box.minX() && pos.getX() <= box.maxX() && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ()) {
                Villages.put(level, info, pos.immutable(), y);
            }
        }
    }

    /** 도면에서 바닥보다 두 칸 위부터 놓이는 블록의 수. 고장마다 건물이 달라 시험에서 이 수와 견준다. */
    public long walls(ServerLevel level) {
        Villages.Design design = Villages.design(level, style, plot.kind, plot.level, plot.rotation);
        return design == null ? 0 : design.blocks().stream().filter(info -> info.getPos().getY() - design.ground() >= 2 && Villages.placed(info.getState())).count();
    }

    // ---- 집터 둘레의 땅을 고르게 한다 ----

    @Override
    public BoundingBox getBeardifierBox() {
        return getBoundingBox();
    }

    @Override
    public TerrainAdjustment getTerrainAdjustment() {
        return TerrainAdjustment.BEARD_THIN;
    }

    @Override
    public int getGroundLevelDelta() {
        return 1;
    }
}

package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.platform.ModPieces;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.common.world.PieceBeardifierModifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 땅과 함께 만들어지는 마을의 배치. 건물 사이의 길을 내고, 마을을 장부에 올릴 때 처음 모습을 알려 준다. */
public class VillagePlan extends StructurePiece implements PieceBeardifierModifier {
    final long seed;
    final int x;
    final int y;
    final int z;
    final Scale scale;
    final String style;
    final int searched;
    final List<Land.Plot> plots;
    /** 다른 모드의 무역소가 선 자리. 없으면 null. */
    final BoundingBox market;

    VillagePlan(Land land, BoundingBox market) {
        super(ModPieces.PLAN.get(), 0, market == null ? bounds(land) : BoundingBox.encapsulatingBoxes(List.of(bounds(land), market)).orElseThrow());
        this.market = market;
        seed = land.seed;
        x = land.x;
        y = land.y;
        z = land.z;
        scale = land.scale;
        style = land.style;
        searched = land.searched;
        plots = List.copyOf(land.plots);
    }

    public VillagePlan(CompoundTag tag) {
        super(ModPieces.PLAN.get(), tag);
        seed = tag.getLong("seed");
        x = tag.getInt("x");
        y = tag.getInt("y");
        z = tag.getInt("z");
        scale = Scale.byKey(tag.getString("scale"));
        style = tag.getString("style");
        searched = tag.getInt("searched");
        int[] box = tag.getIntArray("market");
        market = box.length == 6 ? new BoundingBox(box[0], box[1], box[2], box[3], box[4], box[5]) : null;
        plots = new ArrayList<>();
        WorldData.each(tag, "plots", p -> plots.add(WorldData.readPlot(p)));
    }

    /** 터를 정하지 못한 자리. 번호를 맞추려고 남겨 둔 것이라 세상에는 없다. */
    static boolean missing(Land.Plot plot) {
        return plot.width == 0;
    }

    private static BoundingBox bounds(Land land) {
        BoundingBox box = new BoundingBox(land.x, land.y, land.z, land.x, land.y + 1, land.z);
        for (Land.Plot plot : land.plots) {
            if (!missing(plot)) {
                box = BoundingBox.encapsulatingBoxes(List.of(box, new BoundingBox(plot.x, plot.y, plot.z, plot.x + plot.width - 1, plot.y + 1, plot.z + plot.depth - 1))).orElse(box);
            }
        }
        return box;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("seed", seed);
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        tag.putString("scale", scale.key());
        tag.putString("style", style);
        tag.putInt("searched", searched);
        tag.put("plots", WorldData.list(plots, WorldData::writePlot));
        if (market != null) {
            tag.putIntArray("market", new int[]{market.minX(), market.minY(), market.minZ(), market.maxX(), market.maxY(), market.maxZ()});
        }
    }

    /** 건물마다 가장 가까운 먼저 지은 건물까지 길을 낸다. */
    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        for (int i = 1; i < plots.size(); i++) {
            Land.Plot from = plots.get(i);
            Land.Plot to = null;
            for (Land.Plot other : plots.subList(0, i)) {
                if (!missing(other) && (to == null || apart(from, other) < apart(from, to))) {
                    to = other;
                }
            }
            if (!missing(from) && to != null) {
                road(level, middleX(from), middleZ(from), middleX(to), middleZ(to), box);
            }
        }
        if (market != null) {
            double mx = (market.minX() + market.maxX()) / 2.0;
            double mz = (market.minZ() + market.maxZ()) / 2.0;
            plots.stream().filter(p -> !missing(p)).min(Comparator.comparingDouble(p -> Math.hypot(middleX(p) - mx, middleZ(p) - mz)))
                    .ifPresent(p -> road(level, mx, mz, middleX(p), middleZ(p), box));
        }
    }

    private static double middleX(Land.Plot plot) {
        return plot.x + plot.width / 2.0;
    }

    private static double middleZ(Land.Plot plot) {
        return plot.z + plot.depth / 2.0;
    }

    private static double apart(Land.Plot a, Land.Plot b) {
        return Math.hypot(middleX(a) - middleX(b), middleZ(a) - middleZ(b));
    }

    private void road(WorldGenLevel level, double ax, double az, double bx, double bz, BoundingBox box) {
        double length = Math.max(1, Math.hypot(bx - ax, bz - az));
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int px = Math.max(box.minX(), (int) Math.min(ax, bx) - 2); px <= Math.min(box.maxX(), (int) Math.max(ax, bx) + 2); px++) {
            for (int pz = Math.max(box.minZ(), (int) Math.min(az, bz) - 2); pz <= Math.min(box.maxZ(), (int) Math.max(az, bz) + 2); pz++) {
                double along = Math.max(0, Math.min(1, ((px - ax) * (bx - ax) + (pz - az) * (bz - az)) / (length * length)));
                // 가장자리가 고르지 않게 칸마다 폭을 조금 바꾼다. 이웃 청크와 이어지도록 좌표로만 정한다
                double width = 1.3 + ((px * 31 + pz * 17) & 3) * 0.2;
                int x = px;
                int z = pz;
                if (Math.hypot(px - ax - along * (bx - ax), pz - az - along * (bz - az)) > width || market != null && market.intersects(px, pz, px, pz)
                        || plots.stream().anyMatch(p -> p.overlaps(x, z, 1, 1, 0))) {
                    continue;
                }
                pos.set(px, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, px, pz) - 1, pz);
                BlockState ground = level.getBlockState(pos);
                BlockState road = !ground.getFluidState().isEmpty() ? Blocks.SPRUCE_PLANKS.defaultBlockState() : ground.is(BlockTags.SAND) ? Blocks.SMOOTH_SANDSTONE.defaultBlockState()
                        : ground.is(BlockTags.DIRT) ? Blocks.DIRT_PATH.defaultBlockState() : null;
                if (road != null) {
                    level.setBlock(pos, road, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    // ---- 길은 땅의 모양을 바꾸지 않는다 ----

    @Override
    public BoundingBox getBeardifierBox() {
        return getBoundingBox();
    }

    @Override
    public TerrainAdjustment getTerrainAdjustment() {
        return TerrainAdjustment.NONE;
    }

    @Override
    public int getGroundLevelDelta() {
        return 0;
    }
}

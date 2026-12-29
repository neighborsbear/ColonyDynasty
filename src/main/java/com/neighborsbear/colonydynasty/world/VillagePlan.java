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
import java.util.Objects;
import java.util.stream.Stream;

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
    /** 모험가 길드. 없으면 null. */
    final Land.Plot guild;
    /** 말 상인의 마구간. 없으면 null. */
    final Land.Plot stable;
    /** 환전소. 없으면 null. */
    final Land.Plot exchange;
    final Land.Plot wharf;
    /** 다른 모드의 무역소가 선 자리. 없으면 null. */
    final BoundingBox market;
    /** 시작 왕국의 부두. 없으면 null. */
    final BoundingBox harbor;
    /** 시작 왕국인지. */
    final boolean start;

    VillagePlan(Land land, BoundingBox market, BoundingBox harbor) {
        super(ModPieces.PLAN.get(), 0, BoundingBox.encapsulatingBoxes(Stream.of(bounds(land), market, harbor).filter(Objects::nonNull).toList()).orElseThrow());
        this.market = market;
        this.harbor = harbor;
        start = land.start;
        seed = land.seed;
        x = land.x;
        y = land.y;
        z = land.z;
        scale = land.scale;
        style = land.style;
        searched = land.searched;
        plots = List.copyOf(land.plots);
        guild = land.guild;
        stable = land.stable;
        exchange = land.exchange;
        wharf = land.wharf;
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
        market = readBox(tag, "market");
        harbor = readBox(tag, "harbor");
        start = tag.getBoolean("start");
        plots = new ArrayList<>();
        WorldData.each(tag, "plots", p -> plots.add(WorldData.readPlot(p)));
        guild = tag.contains("guild") ? WorldData.readPlot(tag.getCompound("guild")) : null;
        stable = tag.contains("stable") ? WorldData.readPlot(tag.getCompound("stable")) : null;
        exchange = tag.contains("exchange") ? WorldData.readPlot(tag.getCompound("exchange")) : null;
        wharf = tag.contains("wharf") ? WorldData.readPlot(tag.getCompound("wharf")) : null;
    }

    /** 터를 정하지 못한 자리. 번호를 맞추려고 남겨 둔 것이라 세상에는 없다. */
    static boolean missing(Land.Plot plot) {
        return plot.width == 0;
    }

    private static BoundingBox bounds(Land land) {
        BoundingBox box = new BoundingBox(land.x, land.y, land.z, land.x, land.y + 1, land.z);
        for (Land.Plot plot : land.built()) {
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
        if (guild != null) {
            tag.put("guild", WorldData.writePlot(guild, new CompoundTag()));
        }
        if (stable != null) {
            tag.put("stable", WorldData.writePlot(stable, new CompoundTag()));
        }
        if (wharf != null) {
            tag.put("wharf", WorldData.writePlot(wharf, new CompoundTag()));
        }
        if (exchange != null) {
            tag.put("exchange", WorldData.writePlot(exchange, new CompoundTag()));
        }
        writeBox(tag, "market", market);
        writeBox(tag, "harbor", harbor);
        tag.putBoolean("start", start);
    }

    private static BoundingBox readBox(CompoundTag tag, String key) {
        int[] box = tag.getIntArray(key);
        return box.length == 6 ? new BoundingBox(box[0], box[1], box[2], box[3], box[4], box[5]) : null;
    }

    private static void writeBox(CompoundTag tag, String key, BoundingBox box) {
        if (box != null) {
            tag.putIntArray(key, new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
        }
    }

    /** 집은 아니지만 길을 내고, 길이나 새 건물이 덮으면 안 되는 자리. */
    List<BoundingBox> spots() {
        return Stream.of(market, harbor).filter(Objects::nonNull).toList();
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
        Stream.of(guild, stable, exchange, wharf).filter(Objects::nonNull).forEach(mark -> plots.stream().filter(p -> !missing(p)).min(Comparator.comparingDouble(p -> apart(mark, p)))
                .ifPresent(p -> road(level, middleX(mark), middleZ(mark), middleX(p), middleZ(p), box)));
        for (BoundingBox spot : spots()) {
            double mx = (spot.minX() + spot.maxX()) / 2.0;
            double mz = (spot.minZ() + spot.maxZ()) / 2.0;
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
                if (Math.hypot(px - ax - along * (bx - ax), pz - az - along * (bz - az)) > width || spots().stream().anyMatch(s -> s.intersects(x, z, x, z))
                        || guild != null && guild.overlaps(x, z, 1, 1, 0) || stable != null && stable.overlaps(x, z, 1, 1, 0) || exchange != null && exchange.overlaps(x, z, 1, 1, 0) || wharf != null && wharf.overlaps(x, z, 1, 1, 0) || plots.stream().anyMatch(p -> p.overlaps(x, z, 1, 1, 0))) {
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

package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.platform.ModPieces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.common.world.PieceBeardifierModifier;

/** 항구에서 바다로 뻗는 잔교. 앞 끝에서 시작해 땅 높이에서 바다의 널빤지까지 내려간다. */
public class WharfPier extends StructurePiece implements PieceBeardifierModifier {
    /** 널빤지 아래로 기둥을 세우는 깊이와, 널빤지 위로 비우는 높이. */
    private static final int DOWN = 24;
    private static final int UP = 8;
    /** 널빤지 위로 비우는 칸 수. */
    private static final int CLEAR = 4;

    /** {ex, ez, dx, dz, deck, top}. 시작 칸, 앞 방향, 널빤지 높이, 판매대 바닥 높이다. */
    private final int[] at;

    public WharfPier(int[] at) {
        super(ModPieces.PIER.get(), 0, box(at));
        this.at = at;
    }

    public WharfPier(CompoundTag tag) {
        super(ModPieces.PIER.get(), tag);
        at = tag.getIntArray("pier");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putIntArray("pier", at);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        build(level, at, box, false);
    }

    /** 잔교를 같은 방법으로 짓는다. box는 지을 범위이고 null이면 어디든 짓는다. careful이면 자연 땅만 파내고 사람이 놓은 블록은 건너뛴다. */
    public static void build(LevelAccessor level, int[] at, BoundingBox box, boolean careful) {
        int ex = at[0];
        int ez = at[1];
        int dx = at[2];
        int dz = at[3];
        int deck = at[4];
        int top = at[5];
        // 옆 방향은 앞 방향을 90도 돌린 것이다
        int px = -dz;
        int pz = dx;
        for (int along = 0; along < Wharf.PIER; along++) {
            for (int side = -2 * Wharf.PIER_WIDE; side <= 2 * Wharf.PIER_WIDE; side++) {
                if (!Wharf.pierCell(along, side)) {
                    continue;
                }
                int x = ex + dx * along + px * side;
                int z = ez + dz * along + pz * side;
                boolean edge = Math.abs(side) == (along >= Wharf.PIER - Wharf.PIER_END ? 2 * Wharf.PIER_WIDE : Wharf.PIER_WIDE);
                // 땅 쪽 첫 칸은 땅보다 낮으면 계단으로 내려가고, 땅이 높으면 바다 쪽으로 계단이 내려간다
                int h = Math.max(deck, top - along);
                BlockState floor;
                if (along == 0 && top < deck) {
                    h = deck;
                    floor = stairs(dx, dz);
                } else if (h > deck) {
                    floor = stairs(-dx, -dz);
                } else {
                    floor = Blocks.SPRUCE_PLANKS.defaultBlockState();
                }
                BlockPos pos = new BlockPos(x, h, z);
                if (box != null && !box.isInside(pos)) {
                    continue;
                }
                if (careful && blocked(level, pos, CLEAR)) {
                    continue;
                }
                for (int up = 1; up <= CLEAR; up++) {
                    set(level, pos.above(up), Blocks.AIR.defaultBlockState(), box);
                }
                set(level, pos, floor, box);
                if (edge && along % 4 == 2) {
                    pillar(level, pos, box, careful);
                    if (along % 8 == 2) {
                        set(level, pos.above(), Blocks.SPRUCE_FENCE.defaultBlockState(), box);
                        set(level, pos.above(2), Blocks.LANTERN.defaultBlockState(), box);
                    }
                }
            }
        }
    }

    /** 널빤지 밑으로 땅이나 바닥에 닿을 때까지 통나무 기둥을 세운다. */
    private static void pillar(LevelAccessor level, BlockPos deck, BoundingBox box, boolean careful) {
        for (int down = 1; down <= DOWN; down++) {
            BlockPos pos = deck.below(down);
            if (box != null && !box.isInside(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isSolid() || careful && !clearable(state)) {
                break;
            }
            set(level, pos, Blocks.SPRUCE_LOG.defaultBlockState(), box);
        }
    }

    /** 칸과 그 위 칸들이 비울 수 있는 것인지. 단단한 블록이 있으면 그 칸은 건너뛴다. */
    private static boolean blocked(LevelAccessor level, BlockPos pos, int up) {
        for (int i = 0; i <= up; i++) {
            if (!clearable(level.getBlockState(pos.above(i)))) {
                return true;
            }
        }
        return false;
    }

    /** 공기, 물, 풀처럼 밀어낼 수 있거나 자연 땅의 블록인지. */
    private static boolean clearable(BlockState state) {
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
                || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE) || state.is(BlockTags.TERRACOTTA) || state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS);
    }

    private static BlockState stairs(int dx, int dz) {
        return Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.fromDelta(dx, 0, dz));
    }

    private static void set(LevelAccessor level, BlockPos pos, BlockState state, BoundingBox box) {
        if (box == null || box.isInside(pos)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    /** 잔교가 차지할 상자. 앞 끝에서 길이, 옆 방향, 아래와 위로 넓다. */
    public static BoundingBox box(int[] at) {
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (int along = 0; along < Wharf.PIER; along++) {
            for (int side = -2 * Wharf.PIER_WIDE; side <= 2 * Wharf.PIER_WIDE; side++) {
                int x = at[0] + at[2] * along - at[3] * side;
                int z = at[1] + at[3] * along + at[2] * side;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);
            }
        }
        return new BoundingBox(minX, at[4] - DOWN, minZ, maxX, Math.max(at[4], at[5]) + UP, maxZ);
    }

    /** 잔교의 시작 칸을 널빤지 높이와 판매대 바닥 높이로 붙인 배열. */
    public static int[] at(int[] tip, int deck, int top) {
        return new int[]{tip[0], tip[1], tip[2], tip[3], deck, top};
    }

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

package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.platform.ModPieces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.common.world.PieceBeardifierModifier;

/** 시작 왕국의 부두와 광장. 광장 한쪽에는 지도와 사진을 걸 벽이 있다. */
public class VillageHarbor extends StructurePiece implements PieceBeardifierModifier {
    /** 광장이 끝나고 계단이 시작되는 곳. */
    private static final int PLAZA = 14;

    private final Kingdom.Harbor harbor;

    VillageHarbor(Kingdom.Harbor harbor) {
        super(ModPieces.HARBOR.get(), 0, harbor.box());
        this.harbor = harbor;
    }

    public VillageHarbor(CompoundTag tag) {
        super(ModPieces.HARBOR.get(), tag);
        int[] h = tag.getIntArray("harbor");
        harbor = new Kingdom.Harbor(h[0], h[1], h[2], h[3], h[4]);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putIntArray("harbor", new int[]{harbor.x(), harbor.y(), harbor.z(), harbor.dx(), harbor.dz()});
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        for (int along = -Kingdom.INLAND; along <= Kingdom.PIER; along++) {
            for (int side = -Kingdom.HALF; side <= Kingdom.HALF; side++) {
                BlockPos deck = harbor.at(along, side, 0);
                if (deck.getX() < box.minX() || deck.getX() > box.maxX() || deck.getZ() < box.minZ() || deck.getZ() > box.maxZ()) {
                    continue;
                }
                if (along < -PLAZA) {
                    stairs(level, deck, -PLAZA - along, side);
                } else if (along < 0) {
                    plaza(level, deck, along, side);
                } else {
                    pier(level, deck, along, side);
                }
            }
        }
    }

    /** 땅이 광장보다 높으면 계단으로 잇는다. */
    private void stairs(WorldGenLevel level, BlockPos deck, int step, int side) {
        int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, deck.getX(), deck.getZ()) - 1;
        if (Math.abs(side) > 2) {
            return;
        }
        if (ground < deck.getY() + step) {
            // 계단이 끝난 곳부터는 마을 길과 이어지는 흙길이다
            BlockPos top = deck.atY(ground);
            BlockState soil = level.getBlockState(top);
            if (Math.abs(side) <= 1 && (soil.is(BlockTags.DIRT) || soil.is(BlockTags.SAND))) {
                set(level, top, (soil.is(BlockTags.SAND) ? Blocks.SMOOTH_SANDSTONE : Blocks.DIRT_PATH).defaultBlockState());
            }
            return;
        }
        BlockPos pos = deck.above(step);
        Direction up = Direction.fromDelta(-harbor.dx(), 0, -harbor.dz());
        set(level, pos, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, up));
        clear(level, pos, 8);
    }

    private void plaza(WorldGenLevel level, BlockPos deck, int along, int side) {
        clear(level, deck, 14);
        boolean edge = Math.abs(side) == Kingdom.HALF || along == -PLAZA || along == -1;
        set(level, deck, (edge ? Blocks.STONE_BRICKS : Math.floorMod(along * 7 + side * 3, 5) == 0 ? Blocks.ANDESITE : Blocks.POLISHED_ANDESITE).defaultBlockState());
        for (int down = 1; down <= 12 && !level.getBlockState(deck.below(down)).isSolid(); down++) {
            set(level, deck.below(down), Blocks.STONE_BRICKS.defaultBlockState());
        }
        if (Math.abs(side) == Kingdom.HALF - 1 && (along == -2 || along == -PLAZA + 1)) {
            lamp(level, deck);
        }
        if (side == 5 && along >= -11 && along <= -4) {
            wall(level, deck, along == -11 || along == -4);
        }
        if (Math.abs(side - 5) <= 1 && along >= -12 && along <= -3) {
            set(level, deck.above(6), Blocks.SPRUCE_SLAB.defaultBlockState());
        }
        if (side == -4 && along == -9) {
            set(level, deck, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        }
    }

    /** 지도와 사진을 거는 벽. */
    private void wall(WorldGenLevel level, BlockPos deck, boolean post) {
        for (int up = 1; up <= 5; up++) {
            set(level, deck.above(up), (post ? Blocks.STRIPPED_SPRUCE_LOG : up == 1 ? Blocks.STONE_BRICKS : Blocks.OAK_PLANKS).defaultBlockState());
        }
    }

    private void pier(WorldGenLevel level, BlockPos deck, int along, int side) {
        int half = along >= Kingdom.PIER - 4 ? 5 : 2;
        if (Math.abs(side) > half) {
            return;
        }
        clear(level, deck, 8);
        set(level, deck, Blocks.SPRUCE_PLANKS.defaultBlockState());
        if (Math.abs(side) == half && along % 4 == 2) {
            for (int down = 1; down <= 23 && !level.getBlockState(deck.below(down)).isSolid(); down++) {
                set(level, deck.below(down), Blocks.SPRUCE_LOG.defaultBlockState());
            }
            if (along % 8 == 2) {
                lamp(level, deck);
            }
        }
    }

    private static void lamp(WorldGenLevel level, BlockPos deck) {
        set(level, deck.above(), Blocks.SPRUCE_FENCE.defaultBlockState());
        set(level, deck.above(2), Blocks.LANTERN.defaultBlockState());
    }

    private static void clear(WorldGenLevel level, BlockPos deck, int height) {
        for (int up = 1; up <= height; up++) {
            if (!level.getBlockState(deck.above(up)).isAir()) {
                set(level, deck.above(up), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static void set(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    // ---- 물가의 모양은 그대로 둔다 ----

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

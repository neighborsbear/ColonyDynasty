package com.neighborsbear.colonydynasty.world;

import com.ldtteam.structurize.util.BlockInfo;
import com.neighborsbear.colonydynasty.core.Land;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 말 상인의 마구간 도면. 앞은 -z이고, 말 칸 셋과 상인의 자리 하나가 나란히 있다. 나무는 길드 건물처럼 마을의 양식을 따른다. */
final class Stable {
    static final String KIND = "stable";
    /** 말을 둘 수 있는 칸의 수. */
    static final int STALLS = 3;
    private static final int WIDTH = 19;
    private static final int DEPTH = 11;
    private static final int HEIGHT = 9;
    /** 칸을 나누는 기둥의 간격과 첫 기둥. */
    private static final int STEP = 4;
    private static final int LEFT = 1;
    private static final int RIGHT = 17;
    private static final int FRONT = 4;
    private static final int BACK = 9;

    private final GuildHouse.Wood wood;
    private final Map<BlockPos, BlockState> blocks = new TreeMap<>((a, b) -> a.getY() != b.getY() ? a.getY() - b.getY() : a.getZ() != b.getZ() ? a.getZ() - b.getZ() : a.getX() - b.getX());
    private final Map<BlockPos, CompoundTag> texts = new TreeMap<>();

    private Stable(GuildHouse.Wood wood) {
        this.wood = wood;
        shell();
        roof();
        for (int stall = 0; stall < STALLS; stall++) {
            stall(LEFT + STEP * stall);
        }
        shop(LEFT + STEP * STALLS);
        front();
    }

    static Villages.Design design(String style, int rotation) {
        Stable stable = new Stable(GuildHouse.WOODS.getOrDefault(style, GuildHouse.OAK));
        GuildHouse.connect(stable.blocks);
        Rotation turn = Rotation.values()[rotation];
        List<BlockInfo> list = new ArrayList<>();
        stable.blocks.forEach((pos, state) -> list.add(new BlockInfo(GuildHouse.turn(pos, turn, WIDTH, DEPTH), state.rotate(turn), stable.texts.get(pos))));
        boolean side = rotation % 2 == 1;
        return new Villages.Design(new Villages.Size(side ? DEPTH : WIDTH, side ? WIDTH : DEPTH, HEIGHT), 0, list);
    }

    /** 이 칸의 말이 서는 자리. */
    static BlockPos stall(Land.Plot plot, int stall) {
        return place(plot, LEFT + STEP * stall + 2, 6);
    }

    /** 말 상인이 서는 자리. */
    static BlockPos desk(Land.Plot plot) {
        return place(plot, LEFT + STEP * STALLS + 2, 5);
    }

    private static BlockPos place(Land.Plot plot, int x, int z) {
        return GuildHouse.turn(new BlockPos(x, 1, z), Rotation.values()[plot.rotation], WIDTH, DEPTH).offset(plot.x, plot.y, plot.z);
    }

    // ---- 짓기 ----

    private void set(int x, int y, int z, BlockState state) {
        blocks.put(new BlockPos(x, y, z), state);
    }

    private void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    /** 지붕 아래면의 높이. */
    private static int eave(int z) {
        return 4 + Math.min(z - 2, 10 - z);
    }

    private void shell() {
        for (int y = 1; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                for (int z = 0; z < DEPTH; z++) {
                    set(x, y, z, Blocks.AIR);
                }
            }
        }
        for (int x = LEFT; x <= RIGHT; x++) {
            boolean post = (x - LEFT) % STEP == 0;
            for (int z = 1; z < FRONT; z++) {
                set(x, 0, z, wood.base());
            }
            for (int z = FRONT; z <= BACK; z++) {
                boolean side = x == LEFT || x == RIGHT;
                set(x, 0, z, side || z == BACK || z == FRONT ? wood.base() : Blocks.COARSE_DIRT);
                for (int y = 1; y < eave(z); y++) {
                    if (post && (z == FRONT || z == BACK)) {
                        set(x, y, z, wood.post());
                    } else if (side || z == BACK) {
                        set(x, y, z, y == 1 ? wood.base() : wood.floor());
                    } else if (post && y <= 2) {
                        set(x, y, z, y == 1 ? wood.floor() : wood.fence());
                    }
                }
            }
            // 앞은 틔우고 처마 밑에 들보를 건다
            if (!post) {
                set(x, 4, FRONT, wood.post().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                set(x, 5, FRONT, wood.floor());
            }
        }
        for (int z = 6; z <= 7; z++) {
            set(LEFT, 2, z, Blocks.GLASS_PANE);
            set(RIGHT, 2, z, Blocks.GLASS_PANE);
        }
    }

    private void roof() {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 2; z <= 10; z++) {
                set(x, eave(z), z, z == 6 ? wood.slab().defaultBlockState()
                        : wood.roof().defaultBlockState().setValue(StairBlock.FACING, z < 6 ? Direction.SOUTH : Direction.NORTH));
            }
        }
    }

    /** 말 한 마리의 칸. 앞을 울타리와 문으로 막고 여물과 물을 둔다. */
    private void stall(int post) {
        set(post + 1, 1, FRONT, wood.fence());
        set(post + 2, 1, FRONT, wood.gate().defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH));
        set(post + 3, 1, FRONT, wood.fence());
        set(post + 1, 1, BACK - 1, Blocks.HAY_BLOCK);
        set(post + 3, 1, BACK - 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
    }

    private void shop(int post) {
        set(post + 1, 1, BACK - 1, Blocks.HAY_BLOCK);
        set(post + 1, 2, BACK - 1, Blocks.HAY_BLOCK);
        set(post + 2, 1, BACK - 1, Blocks.HAY_BLOCK);
        set(post + 3, 1, BACK - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        set(post + 3, 1, BACK - 2, Blocks.CRAFTING_TABLE);
        for (int z = FRONT; z < BACK; z++) {
            for (int x = post + 1; x < post + STEP; x++) {
                set(x, 0, z, wood.floor());
            }
        }
    }

    private void front() {
        for (int post = LEFT; post < RIGHT; post += STEP) {
            set(post + 2, 4, FRONT - 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        sign(LEFT + STEP, "sign.colonydynasty.stable");
        sign(LEFT + STEP * STALLS, "sign.colonydynasty.horses");
        // 말을 매어 두는 난간
        for (int x = LEFT; x <= LEFT + 2; x++) {
            set(x, 1, 1, wood.fence());
        }
    }

    private void sign(int x, String key) {
        set(x, 2, FRONT - 1, wood.sign().defaultBlockState().setValue(WallSignBlock.FACING, Direction.NORTH));
        texts.put(new BlockPos(x, 2, FRONT - 1), GuildHouse.writing(key));
    }
}

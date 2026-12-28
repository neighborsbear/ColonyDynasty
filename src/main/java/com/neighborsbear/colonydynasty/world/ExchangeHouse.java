package com.neighborsbear.colonydynasty.world;

import com.ldtteam.structurize.util.BlockInfo;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.platform.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 환전소 도면. 앞은 -z이고, 창살 친 환전대가 방을 가로지른다. 나무는 길드 건물처럼 마을의 양식을 따른다. */
final class ExchangeHouse {
    static final String KIND = "exchange";
    private static final int WIDTH = 11;
    private static final int DEPTH = 11;
    private static final int HEIGHT = 10;
    private static final int LEFT = 1;
    private static final int RIGHT = 9;
    private static final int FRONT = 2;
    private static final int BACK = 8;
    private static final int MIDDLE = 5;
    /** 환전대가 놓인 줄. */
    private static final int COUNTER = 5;

    private final GuildHouse.Wood wood;
    private final Map<BlockPos, BlockState> blocks = new TreeMap<>((a, b) -> a.getY() != b.getY() ? a.getY() - b.getY() : a.getZ() != b.getZ() ? a.getZ() - b.getZ() : a.getX() - b.getX());
    private final Map<BlockPos, CompoundTag> texts = new TreeMap<>();

    private ExchangeHouse(GuildHouse.Wood wood) {
        this.wood = wood;
        shell();
        roof();
        counter();
        front();
    }

    static Villages.Design design(String style, int rotation) {
        ExchangeHouse house = new ExchangeHouse(GuildHouse.WOODS.getOrDefault(style, GuildHouse.OAK));
        GuildHouse.connect(house.blocks);
        Rotation turn = Rotation.values()[rotation];
        List<BlockInfo> list = new ArrayList<>();
        house.blocks.forEach((pos, state) -> list.add(new BlockInfo(GuildHouse.turn(pos, turn, WIDTH, DEPTH), state.rotate(turn), house.texts.get(pos))));
        boolean side = rotation % 2 == 1;
        return new Villages.Design(new Villages.Size(side ? DEPTH : WIDTH, side ? WIDTH : DEPTH, HEIGHT), 0, list);
    }

    /** 환전상이 서는 자리. */
    static BlockPos desk(Land.Plot plot) {
        return GuildHouse.turn(new BlockPos(MIDDLE, 1, COUNTER + 1), Rotation.values()[plot.rotation], WIDTH, DEPTH).offset(plot.x, plot.y, plot.z);
    }

    private void set(int x, int y, int z, BlockState state) {
        blocks.put(new BlockPos(x, y, z), state);
    }

    private void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    /** 지붕 아래면의 높이. */
    private static int eave(int z) {
        return 4 + Math.min(z - 1, 9 - z);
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
            for (int z = FRONT; z <= BACK; z++) {
                boolean side = x == LEFT || x == RIGHT;
                boolean edge = side || z == FRONT || z == BACK;
                set(x, 0, z, edge ? wood.base() : wood.floor());
                for (int y = 1; edge && y < eave(z); y++) {
                    set(x, y, z, side && (z == FRONT || z == BACK) ? wood.post() : y == 1 ? wood.base() : wood.wall());
                }
            }
        }
        for (int x : new int[]{3, 7}) {
            set(x, 2, FRONT, Blocks.GLASS_PANE);
            set(x, 3, FRONT, Blocks.GLASS_PANE);
        }
        for (int x : new int[]{LEFT, RIGHT}) {
            set(x, 2, 4, Blocks.GLASS_PANE);
            set(x, 3, 4, Blocks.GLASS_PANE);
        }
    }

    private void roof() {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 1; z <= 9; z++) {
                set(x, eave(z), z, z == MIDDLE ? wood.slab().defaultBlockState() : wood.roof().defaultBlockState().setValue(StairBlock.FACING, z < MIDDLE ? Direction.SOUTH : Direction.NORTH));
            }
        }
    }

    /** 창살 사이로 가운데만 트인 환전대. 뒤쪽은 환전상만 쓴다. */
    private void counter() {
        for (int x = LEFT + 1; x < RIGHT; x++) {
            boolean open = Math.abs(x - MIDDLE) <= 1;
            set(x, 1, COUNTER, open ? ModItems.EXCHANGE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH) : wood.floor().defaultBlockState());
            if (!open) {
                set(x, 2, COUNTER, Blocks.IRON_BARS);
            }
            set(x, 3, COUNTER, Blocks.IRON_BARS);
            set(x, 4, COUNTER, wood.post().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        for (int x : new int[]{2, 3, 7, 8}) {
            set(x, 1, BACK - 1, x == 2 || x == 8 ? Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP) : Blocks.BOOKSHELF.defaultBlockState());
            set(x, 2, BACK - 1, Blocks.BOOKSHELF);
        }
        for (int z : new int[]{COUNTER - 1, COUNTER + 1}) {
            for (int x = LEFT + 1; x < RIGHT; x++) {
                set(x, 5, z, wood.post().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            set(MIDDLE, 4, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
            set(x, 1, COUNTER - 1, Blocks.GREEN_CARPET);
        }
    }

    private void front() {
        BlockState door = wood.door().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        set(MIDDLE, 1, FRONT, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(MIDDLE, 2, FRONT, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
            set(x, 0, 1, wood.base());
            set(x, 0, 0, wood.base());
        }
        set(MIDDLE, 3, FRONT - 1, wood.sign().defaultBlockState().setValue(WallSignBlock.FACING, Direction.NORTH));
        texts.put(new BlockPos(MIDDLE, 3, FRONT - 1), GuildHouse.writing("sign.colonydynasty.exchange"));
        for (int x : new int[]{MIDDLE - 2, MIDDLE + 2}) {
            set(x, 1, 1, wood.fence());
            set(x, 2, 1, Blocks.LANTERN);
        }
    }
}

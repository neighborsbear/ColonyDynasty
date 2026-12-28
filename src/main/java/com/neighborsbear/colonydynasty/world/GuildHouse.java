package com.neighborsbear.colonydynasty.world;

import com.ldtteam.structurize.util.BlockInfo;
import com.neighborsbear.colonydynasty.core.Land;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 모험가 길드 건물의 도면. 도면 파일 대신 코드로 짓고, 나무와 돌은 마을의 양식을 따른다.
 * 앞(문이 있는 쪽)은 돌리지 않았을 때 -z이다. 1층은 접수대와 넓은 방, 2층은 침대 여섯 개다.
 */
final class GuildHouse {
    static final String KIND = "guild";
    static final int WIDTH = 18;
    static final int DEPTH = 15;
    private static final int HEIGHT = 16;
    private static final int LEFT = 1;
    private static final int RIGHT = 16;
    private static final int FRONT = 2;
    private static final int BACK = 13;
    /** 2층 바닥의 높이. */
    private static final int LOFT = 5;

    record Wood(Block post, Block wall, Block floor, Block roof, Block slab, Block chair, Block base, Block door, Block fence, Block gate, Block sign) {
    }

    static final Wood OAK = new Wood(Blocks.OAK_LOG, Blocks.WHITE_TERRACOTTA, Blocks.OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.OAK_STAIRS, Blocks.STONE_BRICKS, Blocks.OAK_DOOR, Blocks.OAK_FENCE, Blocks.OAK_FENCE_GATE, Blocks.OAK_WALL_SIGN);
    static final Map<String, Wood> WOODS = Map.of(
            "Medieval Oak", OAK,
            "Medieval Birch", new Wood(Blocks.STRIPPED_SPRUCE_LOG, Blocks.BIRCH_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.BIRCH_STAIRS, Blocks.STONE_BRICKS, Blocks.BIRCH_DOOR, Blocks.BIRCH_FENCE, Blocks.BIRCH_FENCE_GATE, Blocks.BIRCH_WALL_SIGN),
            "Medieval Dark Oak", new Wood(Blocks.DARK_OAK_LOG, Blocks.WHITE_TERRACOTTA, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_STAIRS, Blocks.COBBLESTONE, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_FENCE_GATE, Blocks.DARK_OAK_WALL_SIGN),
            "Medieval Spruce", new Wood(Blocks.SPRUCE_LOG, Blocks.WHITE_TERRACOTTA, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_STAIRS, Blocks.COBBLESTONE, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_FENCE_GATE, Blocks.SPRUCE_WALL_SIGN),
            "Nordic Spruce", new Wood(Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_STAIRS, Blocks.COBBLESTONE, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_FENCE_GATE, Blocks.SPRUCE_WALL_SIGN),
            "Urban Savanna", new Wood(Blocks.ACACIA_LOG, Blocks.SMOOTH_SANDSTONE, Blocks.ACACIA_PLANKS, Blocks.ACACIA_STAIRS, Blocks.ACACIA_SLAB, Blocks.DARK_OAK_STAIRS, Blocks.STONE_BRICKS, Blocks.ACACIA_DOOR, Blocks.ACACIA_FENCE, Blocks.ACACIA_FENCE_GATE, Blocks.ACACIA_WALL_SIGN),
            "Desert Oasis", new Wood(Blocks.STRIPPED_ACACIA_LOG, Blocks.SMOOTH_SANDSTONE, Blocks.BIRCH_PLANKS, Blocks.SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.ACACIA_STAIRS, Blocks.CUT_SANDSTONE, Blocks.ACACIA_DOOR, Blocks.ACACIA_FENCE, Blocks.ACACIA_FENCE_GATE, Blocks.ACACIA_WALL_SIGN));

    private final Wood wood;
    /** 아래층부터 차례로 놓도록 높이가 앞에 온다. */
    private final Map<BlockPos, BlockState> blocks = new TreeMap<>((a, b) -> a.getY() != b.getY() ? a.getY() - b.getY() : a.getZ() != b.getZ() ? a.getZ() - b.getZ() : a.getX() - b.getX());
    private final Map<BlockPos, CompoundTag> texts = new TreeMap<>();

    private GuildHouse(Wood wood) {
        this.wood = wood;
        shell();
        roof();
        hall();
        loft();
        front();
    }

    static Villages.Design design(String style, int rotation) {
        GuildHouse house = new GuildHouse(WOODS.getOrDefault(style, OAK));
        connect(house.blocks);
        Rotation turn = Rotation.values()[rotation];
        List<BlockInfo> list = new ArrayList<>();
        house.blocks.forEach((pos, state) -> list.add(new BlockInfo(turn(pos, turn, WIDTH, DEPTH), state.rotate(turn), house.texts.get(pos))));
        boolean side = rotation % 2 == 1;
        return new Villages.Design(new Villages.Size(side ? DEPTH : WIDTH, side ? WIDTH : DEPTH, HEIGHT), 0, list);
    }

    /** 문이 그쪽을 보게 돌린 것. 터의 가로세로는 그대로다. */
    static Land.Plot facing(Land.Plot plot, int x, int z) {
        double dx = x - (plot.x + plot.width / 2.0);
        double dz = z - (plot.z + plot.depth / 2.0);
        boolean flip = switch (Rotation.values()[plot.rotation]) {
            case NONE -> dz > 0;
            case CLOCKWISE_90 -> dx < 0;
            case CLOCKWISE_180 -> dz < 0;
            case COUNTERCLOCKWISE_90 -> dx > 0;
        };
        return flip ? new Land.Plot(plot.kind, plot.x, plot.y, plot.z, plot.width, plot.depth, (plot.rotation + 2) % 4) : plot;
    }

    /** 접수원이 서는 자리. */
    static BlockPos desk(Land.Plot plot) {
        return turn(new BlockPos(8, 1, 11), Rotation.values()[plot.rotation], WIDTH, DEPTH).offset(plot.x, plot.y, plot.z);
    }

    /** 가로 width, 세로 depth인 도면을 돌렸을 때 이 칸이 가는 곳. */
    static BlockPos turn(BlockPos pos, Rotation turn, int width, int depth) {
        return switch (turn) {
            case NONE -> pos;
            case CLOCKWISE_90 -> new BlockPos(depth - 1 - pos.getZ(), pos.getY(), pos.getX());
            case CLOCKWISE_180 -> new BlockPos(width - 1 - pos.getX(), pos.getY(), depth - 1 - pos.getZ());
            case COUNTERCLOCKWISE_90 -> new BlockPos(pos.getZ(), pos.getY(), width - 1 - pos.getX());
        };
    }

    // ---- 짓기 ----

    private void set(int x, int y, int z, BlockState state) {
        blocks.put(new BlockPos(x, y, z), state);
    }

    private void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    private BlockState stairs(Block block, Direction facing) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing);
    }

    private static boolean post(int x, int z) {
        return (x == LEFT || x == RIGHT) && (z == FRONT || z == 6 || z == 9 || z == BACK) || (z == FRONT || z == BACK) && (x == 6 || x == 11);
    }

    /** 지붕 아래면의 높이. */
    private static int eave(int z) {
        return 8 + Math.min(z - 1, 14 - z);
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
                boolean edge = x == LEFT || x == RIGHT || z == FRONT || z == BACK;
                set(x, 0, z, edge ? wood.base : wood.floor);
                set(x, LOFT, z, wood.floor);
                if (!edge) {
                    continue;
                }
                for (int y = 1; y < eave(z); y++) {
                    set(x, y, z, post(x, z) ? wood.post : y == 1 ? wood.base : wood.wall);
                }
                // 층 사이에는 가로 들보가 지나간다
                boolean along = z == FRONT || z == BACK;
                if (!post(x, z)) {
                    set(x, LOFT, z, wood.post.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along ? Direction.Axis.X : Direction.Axis.Z));
                }
            }
        }
        for (int y : new int[]{2, 3, 7}) {
            for (int x : new int[]{3, 4, 13, 14}) {
                set(x, y, FRONT, Blocks.GLASS_PANE);
                set(x, y, BACK, Blocks.GLASS_PANE);
            }
            for (int z : new int[]{4, 11}) {
                set(LEFT, y, z, Blocks.GLASS_PANE);
                set(RIGHT, y, z, Blocks.GLASS_PANE);
            }
        }
        for (int y : new int[]{8, 9}) {
            for (int z : new int[]{7, 8}) {
                set(LEFT, y, z, Blocks.GLASS_PANE);
                set(RIGHT, y, z, Blocks.GLASS_PANE);
            }
        }
    }

    private void roof() {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 1; z <= 14; z++) {
                set(x, eave(z), z, stairs(wood.roof, z <= 7 ? Direction.SOUTH : Direction.NORTH));
            }
            set(x, eave(7) + 1, 7, wood.slab);
            set(x, eave(8) + 1, 8, wood.slab);
        }
    }

    private void hall() {
        // 벽난로와 굴뚝
        for (int z = 6; z <= 9; z++) {
            for (int y = 0; y <= 13; y++) {
                set(0, y, z, y > LOFT && (z == 6 || z == 9) ? blocks.getOrDefault(new BlockPos(0, y, z), Blocks.AIR.defaultBlockState()) : Blocks.BRICKS.defaultBlockState());
            }
            for (int y = 0; y <= 4; y++) {
                set(LEFT, y, z, Blocks.BRICKS);
            }
        }
        for (int z = 7; z <= 8; z++) {
            set(LEFT, 1, z, Blocks.CAMPFIRE);
            set(LEFT, 2, z, Blocks.AIR);
            set(LEFT, 0, z, Blocks.BRICKS);
        }
        // 접수대. 뒤로는 양옆으로 돌아 들어간다
        for (int x = 6; x <= 11; x++) {
            set(x, 1, 10, wood.floor);
        }
        set(6, 1, 10, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH));
        set(11, 2, 10, Blocks.LANTERN);
        for (int x : new int[]{6, 7, 10, 11}) {
            for (int y = 1; y <= 3; y++) {
                set(x, y, 12, Blocks.BOOKSHELF);
            }
        }
        sign(8, 3, 12, Direction.NORTH, "sign.colonydynasty.desk");
        // 게시판
        for (int x = 2; x <= 4; x++) {
            set(x, 1, 12, wood.post);
            set(x, 2, 12, wood.floor);
            set(x, 3, 12, wood.floor);
        }
        sign(3, 3, 11, Direction.NORTH, "sign.colonydynasty.board");
        sign(2, 2, 11, Direction.NORTH, null);
        sign(4, 2, 11, Direction.NORTH, null);
        // 개인 보관함
        set(13, 1, 12, Blocks.ENDER_CHEST.defaultBlockState().setValue(EnderChestBlock.FACING, Direction.NORTH));
        set(14, 1, 12, Blocks.ENDER_CHEST.defaultBlockState().setValue(EnderChestBlock.FACING, Direction.NORTH));
        table(3, 5, 5);
        table(10, 12, 6);
        for (int x : new int[]{5, 12}) {
            hang(x, 4, 7);
        }
        // 2층으로 오르는 계단
        for (int step = 1; step <= LOFT; step++) {
            int z = 3 + step;
            set(15, step, z, stairs(wood.chair, Direction.SOUTH));
            for (int y = 1; y < step; y++) {
                set(15, y, z, wood.floor);
            }
            if (z >= 5 && step < LOFT) {
                set(15, LOFT, z, Blocks.AIR);
            }
        }
        for (int z = 4; z <= 7; z++) {
            set(14, LOFT + 1, z, Blocks.OAK_FENCE);
        }
    }

    /** 긴 식탁과 양쪽 의자. */
    private void table(int from, int to, int z) {
        for (int x = from; x <= to; x++) {
            set(x, 1, z, wood.slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            set(x, 1, z - 1, stairs(wood.chair, Direction.NORTH));
            set(x, 1, z + 1, stairs(wood.chair, Direction.SOUTH));
        }
        set((from + to) / 2, 2, z, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
    }

    private void hang(int x, int y, int z) {
        set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void loft() {
        for (int i = 0; i < 6; i++) {
            int x = 3 + 2 * i;
            BlockState bed = (i % 2 == 0 ? Blocks.GREEN_BED : Blocks.BROWN_BED).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
            set(x, LOFT + 1, 12, bed.setValue(BedBlock.PART, BedPart.HEAD));
            set(x, LOFT + 1, 11, bed.setValue(BedBlock.PART, BedPart.FOOT));
            set(x + 1, LOFT + 1, 12, wood.post);
        }
        set(4, LOFT + 2, 12, Blocks.LANTERN);
        set(10, LOFT + 2, 12, Blocks.LANTERN);
        // 넓은 다락에 들보를 가로질러 등을 건다
        for (int x : new int[]{6, 11}) {
            for (int z = 4; z <= 11; z++) {
                set(x, 10, z, wood.post.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            }
            hang(x, 9, 6);
        }
    }

    private void front() {
        for (int x = 8; x <= 9; x++) {
            BlockState door = wood.door.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HINGE, x == 8 ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
            set(x, 1, FRONT, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            set(x, 2, FRONT, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }
        for (int x = 7; x <= 10; x++) {
            set(x, 0, 1, wood.base);
            set(x, 0, 0, wood.base);
        }
        for (int x : new int[]{6, 11}) {
            set(x, 4, 1, wood.post.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            hang(x, 3, 1);
        }
        sign(8, 3, 1, Direction.NORTH, "sign.colonydynasty.guild");
        sign(9, 3, 1, Direction.NORTH, "sign.colonydynasty.welcome");
        for (int x : new int[]{7, 10}) {
            set(x, 7, 1, Blocks.GREEN_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.NORTH));
        }
    }

    private void sign(int x, int y, int z, Direction facing, String key) {
        set(x, y, z, wood.sign.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        texts.put(new BlockPos(x, y, z), writing(key));
    }

    /** 벽에 거는 간판의 글. 고쳐 쓰지 못하게 왁스를 바른다. key가 null이면 빈 간판이다. */
    static CompoundTag writing(String key) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:sign");
        tag.putBoolean("is_waxed", true);
        for (String side : new String[]{"front_text", "back_text"}) {
            ListTag lines = new ListTag();
            for (int line = 0; line < 4; line++) {
                lines.add(StringTag.valueOf(key != null && line == 1 && side.equals("front_text") ? "{\"translate\":\"" + key + "\"}" : "\"\""));
            }
            CompoundTag text = new CompoundTag();
            text.put("messages", lines);
            text.putString("color", "black");
            text.putBoolean("has_glowing_text", false);
            tag.put(side, text);
        }
        return tag;
    }

    /** 유리판과 울타리는 땅과 함께 만들어질 때 스스로 이어지지 않으므로 미리 잇는다. */
    static void connect(Map<BlockPos, BlockState> blocks) {
        blocks.replaceAll((pos, state) -> {
            if (!(state.getBlock() instanceof IronBarsBlock) && !(state.getBlock() instanceof FenceBlock)) {
                return state;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockState next = blocks.getOrDefault(pos.relative(side), Blocks.AIR.defaultBlockState());
                state = state.setValue(net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(side), next.getBlock() == state.getBlock() || next.canOcclude() || state.getBlock() instanceof FenceBlock && next.getBlock() instanceof FenceGateBlock);
            }
            return state;
        });
    }
}

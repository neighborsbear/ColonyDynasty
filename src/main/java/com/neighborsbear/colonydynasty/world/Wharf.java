package com.neighborsbear.colonydynasty.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.IntBinaryOperator;
import java.util.function.Predicate;

import com.ldtteam.structurize.util.BlockInfo;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** 물가 마을의 항구. 배 상인의 판매대와 짐을 쌓은 통이 있고, 앞은 바다를 본다. 앞은 -z이고 바다 쪽이다. */
public final class Wharf {
    public static final String KIND = "wharf";
    /** 가로와 세로(설계 좌표). 가로는 옆으로, 세로는 앞뒤로 간다. */
    public static final int WIDTH = 11;
    public static final int DEPTH = 9;
    public static final int HEIGHT = 8;
    /** 땅 높이 함수가 돌려주는 값. 물이면 WATER다. 불려 오지 않은 청크면 UNKNOWN이라 그 자리는 쓰이지 않는다. */
    public static final int WATER = Integer.MIN_VALUE;
    public static final int UNKNOWN = Integer.MIN_VALUE + 1;
    /** 잔교의 길이, 너비, 끝 네 칸의 너비. */
    public static final int PIER = 20;
    public static final int PIER_WIDE = 2;
    public static final int PIER_END = 4;
    /** 항구의 배 상인이 있는 땅인지. 설정이 끄면 없고, 모드에 맡기면 배 모드가 있을 때만이다. 물가인지는 자리를 찾을 때 본다. */
    public static boolean trades(Land land) {
        Horses.Trade mode = ModConfig.shipTrade();
        return mode != Horses.Trade.NEVER && (mode == Horses.Trade.ALWAYS || ShipMod.present());
    }

    /** 마을 가운데에서 바다를 찾아보는 거리. */
    private static final int[] SEA_SAMPLES = {32, 64, 96};

    /**
     * 이 마을에 항구를 세울지. 가운데에서 네 방향 32, 64, 96칸 가운데 바다, 강, 해변이 있어야 하고, 땅마다 정한 85%에만 세운다.
     * 지형 생성과 게임 중이 같은 답을 내도록 여기서만 정한다. biome은 (x, z)의 생물군계를 돌려준다.
     */
    public static boolean wanted(Land land, BiFunction<Integer, Integer, Holder<Biome>> biome) {
        boolean water = false;
        for (int[] dir : DIRECTIONS) {
            for (int out : SEA_SAMPLES) {
                Holder<Biome> at = biome.apply(land.x + dir[0] * out, land.z + dir[1] * out);
                water |= at.is(BiomeTags.IS_OCEAN) || at.is(BiomeTags.IS_RIVER) || at.is(BiomeTags.IS_BEACH);
            }
        }
        return water && new Random(land.seed ^ 0x5EA).nextInt(100) < 85;
    }

    /** 마을 가운데에서 항구를 찾는 가장 먼 거리와 간격. */
    public static final int REACH = 84;
    private static final int STEP = 4;
    /** 물가를 먼저 성기게 살피는 간격. */
    private static final int COARSE = 16;
    /** 항구 땅의 높이(해수면에서)와, 그 땅에서 높이가 달라도 되는 만큼. */
    private static final int SURF_LOW = -1;
    private static final int SURF_HIGH = 6;
    private static final int UNEVEN = 4;
    /** 해안이 고르지 않으므로 잔교의 앞 열두 칸은 땅 위를 지나도 된다. 거기서 잔교 끝을 조금 지난 곳까지는 물이다. */
    private static final int LEAD = 12;
    private static final int WATER_END = 24;
    private static final int[][] DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** 판매대 뒤에 서는 배 상인의 자리(설계 좌표). */
    private static final int MERCHANT_X = 5;
    private static final int MERCHANT_Z = 2;

    private final GuildHouse.Wood wood;
    private final Map<BlockPos, BlockState> blocks = new TreeMap<>((a, b) -> a.getY() != b.getY() ? a.getY() - b.getY() : a.getZ() != b.getZ() ? a.getZ() - b.getZ() : a.getX() - b.getX());
    private final Map<BlockPos, CompoundTag> texts = new TreeMap<>();

    private Wharf(GuildHouse.Wood wood) {
        this.wood = wood;
        floor();
        walls();
        roof();
        counter();
        facade();
    }

    public static Villages.Design design(String style, int rotation) {
        Wharf wharf = new Wharf(GuildHouse.WOODS.getOrDefault(style, GuildHouse.OAK));
        GuildHouse.connect(wharf.blocks);
        Rotation turn = Rotation.values()[rotation];
        List<BlockInfo> list = new ArrayList<>();
        wharf.blocks.forEach((pos, state) -> list.add(new BlockInfo(GuildHouse.turn(pos, turn, WIDTH, DEPTH), state.rotate(turn), wharf.texts.get(pos))));
        boolean side = rotation % 2 == 1;
        return new Villages.Design(new Villages.Size(side ? DEPTH : WIDTH, side ? WIDTH : DEPTH, HEIGHT), 0, list);
    }

    /** 배 상인이 서는 자리. 판매대 뒤다. */
    public static BlockPos berth(Land.Plot plot) {
        return GuildHouse.turn(new BlockPos(MERCHANT_X, 1, MERCHANT_Z), Rotation.values()[plot.rotation], WIDTH, DEPTH).offset(plot.x, plot.y, plot.z);
    }

    /** 잔교가 다른 건물이나 마을 밖에 걸리는지. 잔교 상자가 마을 가운데에서 REACH와 잔교의 길이를 넘거나 건물과 겹치면 걸린다. */
    public static boolean pierTaken(Land land, Land.Plot plot, int sea) {
        BoundingBox box = WharfPier.box(WharfPier.at(tip(plot), sea, plot.y));
        int reach = REACH + PIER;
        return box.minX() < land.x - reach || box.maxX() > land.x + reach || box.minZ() < land.z - reach || box.maxZ() > land.z + reach
                || land.built().stream().anyMatch(b -> b.overlaps(box.minX(), box.minZ(), box.getXSpan(), box.getZSpan(), 0));
    }

    // ---- 방향 ----

    /** 회전 번호마다 앞이 향하는 방향(dx, dz). GuildHouse.turn의 회전과 같다. */
    public static int[] front(int rotation) {
        return switch (rotation) {
            case 0 -> new int[]{0, -1};
            case 1 -> new int[]{1, 0};
            case 2 -> new int[]{0, 1};
            default -> new int[]{-1, 0};
        };
    }

    /** 앞이 (dx, dz)를 향하는 회전 번호. (dx, dz)는 네 방향 가운데 하나다. */
    public static int rotationFor(int dx, int dz) {
        for (int rotation = 0; rotation < 4; rotation++) {
            int[] front = front(rotation);
            if (front[0] == dx && front[1] == dz) {
                return rotation;
            }
        }
        throw new IllegalArgumentException("Not a direction: " + dx + "," + dz);
    }

    // ---- 자리 ----

    /** 마을 가운데(cx, cz) 둘레에서 찾은 가장 가까운 자리. 잔교의 끝은 물이고 땅은 해수면 근처다. 없으면 null. */
    public static Land.Plot site(int cx, int cz, IntBinaryOperator surface, Predicate<Land.Plot> taken, int sea) {
        // 높이를 재는 일이 무거우니 물이 어디쯤 있는지 성기게 먼저 본다
        int cells = (REACH + WATER_END) / COARSE + 1;
        boolean[][] wet = new boolean[2 * cells + 1][2 * cells + 1];
        boolean any = false;
        for (int i = -cells; i <= cells; i++) {
            for (int k = -cells; k <= cells; k++) {
                boolean water = surface.applyAsInt(cx + i * COARSE, cz + k * COARSE) == WATER;
                wet[i + cells][k + cells] = water;
                any |= water;
            }
        }
        if (!any) {
            return null;
        }
        List<int[]> spots = new ArrayList<>();
        for (int dx = -REACH; dx <= REACH; dx += STEP) {
            for (int dz = -REACH; dz <= REACH; dz += STEP) {
                spots.add(new int[]{dx, dz});
            }
        }
        spots.sort(Comparator.comparingInt(s -> s[0] * s[0] + s[1] * s[1]));
        for (int[] spot : spots) {
            for (int[] dir : DIRECTIONS) {
                int i = Math.floorDiv(spot[0] + dir[0] * (PIER - 1), COARSE) + cells;
                int k = Math.floorDiv(spot[1] + dir[1] * (PIER - 1), COARSE) + cells;
                if (!wet[i][k] && !wet[i + 1][k] && !wet[i][k + 1] && !wet[i + 1][k + 1]) {
                    continue;
                }
                Land.Plot best = plotAt(cx + spot[0], cz + spot[1], dir, surface, taken, sea);
                // 잔교가 땅 위를 덜 지나도록 물 쪽으로 더 나갈 수 있으면 나간다
                for (int out = STEP; best != null && out <= LEAD; out += STEP) {
                    Land.Plot nearer = plotAt(cx + spot[0] + dir[0] * out, cz + spot[1] + dir[1] * out, dir, surface, taken, sea);
                    if (nearer == null) {
                        break;
                    }
                    best = nearer;
                }
                if (best != null) {
                    return best;
                }
            }
        }
        return null;
    }

    /** 앞 끝이 (ex, ez)이고 dir을 보는 자리. 맞지 않으면 null. */
    private static Land.Plot plotAt(int ex, int ez, int[] dir, IntBinaryOperator surface, Predicate<Land.Plot> taken, int sea) {
        int[] perp = {-dir[1], dir[0]};
        for (int along = LEAD; along <= WATER_END; along += 2) {
            int half = along >= PIER - PIER_END ? 2 * PIER_WIDE : PIER_WIDE;
            for (int side = -half; side <= half; side += half) {
                if (surface.applyAsInt(ex + dir[0] * along + perp[0] * side, ez + dir[1] * along + perp[1] * side) != WATER) {
                    return null;
                }
            }
        }
        Land.Plot plot = plotBehind(ex, ez, dir, surface);
        return level(plot, surface, sea) && open(plot, ex, ez, dir, perp, surface) && !taken.test(plot) ? plot : null;
    }

    /** 앞 끝 (ex, ez)의 뒤에 놓이는 땅. 앞이 dir을 향하고 높이는 가운데의 땅이다. */
    private static Land.Plot plotBehind(int ex, int ez, int[] dir, IntBinaryOperator surface) {
        // 땅은 앞 끝 바로 뒤에서 시작한다. 앞 끝 칸은 바다다
        int mx = ex - dir[0] * (DEPTH / 2 + 1);
        int mz = ez - dir[1] * (DEPTH / 2 + 1);
        boolean across = dir[0] != 0;
        int width = across ? DEPTH : WIDTH;
        int depth = across ? WIDTH : DEPTH;
        int rotation = rotationFor(dir[0], dir[1]);
        return new Land.Plot(KIND, mx - width / 2, surface.applyAsInt(mx, mz), mz - depth / 2, width, depth, rotation);
    }

    /** 땅의 모서리와 가운데가 해수면 근처이고 고른지. */
    private static boolean level(Land.Plot plot, IntBinaryOperator surface, int sea) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int x : new int[]{plot.x, plot.x + plot.width / 2, plot.x + plot.width - 1}) {
            for (int z : new int[]{plot.z, plot.z + plot.depth / 2, plot.z + plot.depth - 1}) {
                int y = surface.applyAsInt(x, z);
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
        }
        return low >= sea + SURF_LOW && high <= sea + SURF_HIGH && high - low <= UNEVEN;
    }

    /** 잔교가 지나는 땅이 항구보다 높지 않은지. */
    private static boolean open(Land.Plot plot, int ex, int ez, int[] dir, int[] perp, IntBinaryOperator surface) {
        for (int along = 0; along < LEAD; along += 2) {
            for (int side = -PIER_WIDE; side <= PIER_WIDE; side += PIER_WIDE) {
                int y = surface.applyAsInt(ex + dir[0] * along + perp[0] * side, ez + dir[1] * along + perp[1] * side);
                if (y == UNKNOWN || y != WATER && y > plot.y + 1) {
                    return false;
                }
            }
        }
        return true;
    }

    // ---- 잔교 ----

    /** 잔교가 시작하는 칸 {x, z, 앞의 dx, dz}. 앞 가장자리 가운데에서 바깥으로 한 칸 나간 곳이다. */
    public static int[] tip(Land.Plot plot) {
        int[] front = front(plot.rotation);
        int cx = plot.x + plot.width / 2;
        int cz = plot.z + plot.depth / 2;
        return new int[]{cx + front[0] * (DEPTH / 2 + 1), cz + front[1] * (DEPTH / 2 + 1), front[0], front[1]};
    }

    /** 잔교의 한 칸인지. along은 앞 끝에서 바다로 센 거리(0부터), side는 가운데에서 옆으로 센 거리다. 끝 네 칸은 넓다. */
    public static boolean pierCell(int along, int side) {
        if (along < 0 || along >= PIER) {
            return false;
        }
        int half = along >= PIER - PIER_END ? 2 * PIER_WIDE : PIER_WIDE;
        return Math.abs(side) <= half;
    }

    // ---- 짓기 (설계) ----

    private void set(int x, int y, int z, BlockState state) {
        blocks.put(new BlockPos(x, y, z), state);
    }

    private void set(int x, int y, int z, net.minecraft.world.level.block.Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    private void floor() {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                boolean edge = x == 0 || x == WIDTH - 1 || z == DEPTH - 1;
                set(x, 0, z, edge ? wood.base() : wood.floor());
            }
        }
    }

    private void walls() {
        for (int y = 1; y <= 3; y++) {
            for (int z = 0; z < DEPTH; z++) {
                set(0, y, z, wood.wall());
                set(WIDTH - 1, y, z, wood.wall());
            }
            for (int x = 0; x < WIDTH; x++) {
                set(x, y, DEPTH - 1, wood.floor());
            }
        }
        // 앞은 틔우고 기둥만 세운다
        for (int y = 1; y <= 3; y++) {
            set(1, y, 0, wood.post());
            set(WIDTH - 2, y, 0, wood.post());
        }
    }

    private void roof() {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                set(x, 4, z, wood.slab());
            }
        }
    }

    /** 판매대와 짐을 쌓은 통. */
    private void counter() {
        for (int x = 3; x <= 7; x++) {
            set(x, 1, 1, wood.floor());
        }
        set(MERCHANT_X, 1, MERCHANT_Z, Blocks.AIR);
        set(1, 1, DEPTH - 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        set(2, 1, DEPTH - 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        set(WIDTH - 2, 3, DEPTH - 3, Blocks.CHAIN);
        set(WIDTH - 2, 2, DEPTH - 3, Blocks.CHAIN);
    }

    private void facade() {
        set(MERCHANT_X, 3, 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // 가로보는 상인의 머리 위로 지나가고, 간판은 그 보에 북쪽을 보고 건다
        for (int x = 1; x <= WIDTH - 2; x++) {
            set(x, 3, 1, wood.floor());
        }
        set(MERCHANT_X, 3, 0, wood.sign().defaultBlockState().setValue(WallSignBlock.FACING, Direction.NORTH));
        texts.put(new BlockPos(MERCHANT_X, 3, 0), GuildHouse.writing("sign.colonydynasty.wharf"));
    }

}

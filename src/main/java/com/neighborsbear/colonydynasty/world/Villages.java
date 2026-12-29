package com.neighborsbear.colonydynasty.world;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.common.util.concurrent.UncheckedExecutionException;
import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.blueprints.v1.BlueprintTagUtils;
import com.ldtteam.structurize.placement.handlers.placement.PlacementHandlers;
import com.ldtteam.structurize.util.BlockInfo;
import com.ldtteam.structurize.util.RotationMirror;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.platform.Blueprints;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;

/** 눈에 보이는 이웃 마을. 플레이어가 가까이 있을 때만 건물을 짓고 사람을 내보낸다. */
public final class Villages {
    /** 플레이어가 이 안에 들어오면 마을이 깨어나고, FAR보다 멀어지면 잠든다. */
    private static final int NEAR = 144;
    private static final int FAR = 176;
    /** 한 틱에 놓는 블록 수. */
    private static final int SPEED = 400;
    /** 온 세계에 나와 있을 수 있는 이웃 사람의 수. */
    private static final int CROWD = 80;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** 터를 찾아볼 자리의 수. */
    static final int SITES = 160;
    /** 길드보다 먼저 서야 하는 건물의 수. */
    private static final int ENOUGH = 3;

    /** 짓는 순서. 회관 다음에 집과 가게가 번갈아 선다. */
    private static final String[] ORDER = {"hall", "house", "tavern", "house", "smith", "house", "tower", "bakery", "house", "library",
            "house", "store", "house", "barracks", "house", "tower", "house", "church", "house", "workshop"};
    private static final Map<String, String[]> PATHS = Map.of(
            "hall", new String[]{"fundamentals/townhall"},
            "house", new String[]{"fundamentals/residence", "fundamentals/residencetower", "fundamentals/residencelarge", "fundamentals/altresidence"},
            "tavern", new String[]{"fundamentals/tavern"},
            "smith", new String[]{"craftsmanship/metallurgy/blacksmith"},
            "tower", new String[]{"military/guardtower"},
            "bakery", new String[]{"craftsmanship/luxury/baker", "fundamentals/builder"},
            "library", new String[]{"education/library"},
            "store", new String[]{"craftsmanship/storage/warehouse"},
            "barracks", new String[]{"military/archery", "education/archery"},
            "church", new String[]{"fundamentals/hospital"});

    /** 아직 진짜 사람이 아닌 이웃 사람의 외형. 서버가 켜져 있는 동안만 기억한다. */
    static final Map<UUID, CompoundTag> LOOKS = new HashMap<>();
    private static final Map<UUID, List<Townsman>> AWAKE = new HashMap<>();
    private static Job job;
    /** 마을이 깨어난 뒤에 안으로 뻗은 나무를 이미 살핀 건물. */
    private static final Set<Land.Plot> PRUNED = new HashSet<>();

    /** 지금 짓거나 허무는 건물. */
    private static final class Job {
        final Land land;
        final ServerLevel level;
        final String kind;
        /** 이미 있는 자리면 그 자리, 새 자리면 null. */
        Land.Plot plot;
        final int target;
        int rotation;
        int path;
        CompletableFuture<Blueprint> loading;
        List<BlockInfo> blocks;
        int ground;
        int height;
        int at;

        Job(Land land, ServerLevel level, String kind, Land.Plot plot, int target) {
            this.land = land;
            this.level = level;
            this.kind = kind;
            this.plot = plot;
            this.target = target;
            rotation = plot != null ? plot.rotation : rotation(land);
            load();
        }

        /** 도면 파일이 아니라 코드로 짓고 다른 건물의 차례에 들지 않는 건물인지. */
        boolean landmark() {
            return Villages.landmark(kind);
        }

        private void load() {
            if (landmark()) {
                return;
            }
            String[] paths = PATHS.getOrDefault(kind, PATHS.get("house"));
            loading = path >= paths.length ? null : Blueprints.load(level, land.style, paths[path] + (target == 0 ? plot.level : target) + ".blueprint");
        }
    }

    private Villages() {
    }

    static void clear() {
        LOOKS.clear();
        AWAKE.clear();
        PRUNED.clear();
        job = null;
    }

    static List<Townsman> folk(Land land) {
        return AWAKE.getOrDefault(land.id, List.of()).stream().filter(t -> t.isAlive() && !t.isRemoved()).toList();
    }

    // ---- 깨어나고 잠들기 ----

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        if (!ModConfig.lands()) {
            return;
        }
        for (Land land : List.copyOf(data.lands.values())) {
            ServerLevel level = Lands.level(server, land);
            if (level == null) {
                continue;
            }
            double nearest = Double.MAX_VALUE;
            for (ServerPlayer player : level.players()) {
                double distance = land.distance(player.getX(), player.getZ());
                nearest = Math.min(nearest, distance);
                if (distance <= Lands.RADIUS && !player.isSpectator()) {
                    Lands.meetLand(player, land);
                }
            }
            if (nearest <= NEAR) {
                if (!AWAKE.containsKey(land.id)) {
                    AWAKE.put(land.id, new ArrayList<>());
                    Lands.grow(server, land, Stories.day(server));
                }
                wake(level, land);
            } else if (nearest > FAR) {
                List<Townsman> folk = AWAKE.remove(land.id);
                if (folk != null) {
                    land.built().forEach(PRUNED::remove);
                    folk.forEach(Townsman::discard);
                    Horses.sleep(land);
                }
            }
        }
    }

    private static void wake(ServerLevel level, Land land) {
        if (!ready(level, land.x >> 4, land.z >> 4)) {
            return;
        }
        Integer ground = ground(level, land.x, land.z);
        if (ground != null) {
            land.y = ground;
        }
        if (land.style.isEmpty()) {
            land.style = style(level, land);
        }
        AABB box = new AABB(land.x - Lands.RADIUS, land.y - 32, land.z - Lands.RADIUS, land.x + Lands.RADIUS, land.y + 64, land.z + Lands.RADIUS);
        // 이름을 붙였거나 거래한 적이 있는 주민은 플레이어의 것으로 본다
        level.getEntities(EntityType.VILLAGER, box, v -> !v.hasCustomName() && v.getVillagerXp() == 0 && !v.isPassenger() && !v.isLeashed()).forEach(Villager::discard);
        if (job == null) {
            plan(level, land);
        }
        prune(level, land);
        people(level, land);
    }

    /**
     * 집 안으로 뻗은 나무를 걷어 낸다. Dynamic Trees의 나무는 건물이 선 뒤에 가지와 잎을 벽 너머까지 뻗는다.
     * 지붕 아래의 빈칸만 비우고, 플레이어가 손댄 건물은 그대로 둔다. 한 번에 한 채만 살핀다.
     */
    private static void prune(ServerLevel level, Land land) {
        Land.Plot plot = land.built().stream().filter(p -> p.level > 0 && !p.touched && !PRUNED.contains(p) && loaded(level, p.x, p.z, p.width, p.depth)).findFirst().orElse(null);
        if (plot == null || land.ruined || job != null && job.plot == plot) {
            return;
        }
        PRUNED.add(plot);
        Design design = design(level, land.style, plot.kind, plot.level, plot.rotation);
        if (design == null) {
            return;
        }
        Map<Long, Integer> roof = new HashMap<>();
        for (BlockInfo info : design.blocks()) {
            if (placed(info.getState())) {
                roof.merge(ChunkPos.asLong(info.getPos().getX(), info.getPos().getZ()), info.getPos().getY(), Math::max);
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (BlockInfo info : design.blocks()) {
            BlockPos at = info.getPos();
            if (at.getY() > design.ground() && !placed(info.getState()) && at.getY() < roof.getOrDefault(ChunkPos.asLong(at.getX(), at.getZ()), 0)
                    && tree(level.getBlockState(pos.set(plot.x + at.getX(), plot.y + at.getY() - design.ground(), plot.z + at.getZ())))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
            }
        }
    }

    private static boolean tree(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS);
    }

    /** 땅의 기후와 겉흙에 어울리는 도면 묶음. */
    static String style(ServerLevel level, Land land) {
        BlockPos pos = new BlockPos(land.x, land.y, land.z);
        float warmth = level.getBiome(pos).value().getBaseTemperature();
        boolean sand = level.getBlockState(pos).is(BlockTags.SAND);
        return style(warmth, sand, land.seed);
    }

    static String style(float warmth, boolean sand, long seed) {
        String[] choices = sand ? new String[]{"Desert Oasis"} : warmth > 1 ? new String[]{"Urban Savanna"} : warmth < 0.2 ? new String[]{"Nordic Spruce"}
                : warmth < 0.4 ? new String[]{"Medieval Spruce", "Nordic Spruce"} : new String[]{"Medieval Oak", "Medieval Birch", "Medieval Dark Oak"};
        return choices[Math.floorMod(seed, choices.length)];
    }

    // ---- 건물 ----

    /** 지금 모습과 있어야 할 모습이 다르면 한 채를 고른다. */
    private static void plan(ServerLevel level, Land land) {
        if (!ModConfig.landBuildings() || !Blueprints.ready(land.style)) {
            return;
        }
        if (land.ruined) {
            if (!land.razed) {
                land.built().stream().filter(p -> p.level > 0 && !p.touched && free(level, p)).findFirst().ifPresentOrElse(p -> job = new Job(land, level, p.kind, p, 0),
                        () -> land.razed = land.built().stream().noneMatch(p -> p.level > 0 && !p.touched));
            }
            return;
        }
        for (int i = 0; i < land.plots.size(); i++) {
            Land.Plot plot = land.plots.get(i);
            int target = limit(plot.kind, land.level(i));
            if (!plot.touched && plot.level < target && free(level, plot)) {
                job = new Job(land, level, plot.kind, plot, target);
                return;
            }
        }
        // 서로의 차례를 막지 않게 번갈아 살핀다
        String mark = List.of(GuildHouse.KIND, Stable.KIND, ExchangeHouse.KIND, Wharf.KIND).get((int) (level.getGameTime() / PlayerService.INTERVAL % 4));
        if (mark.equals(GuildHouse.KIND) ? Guilds.grand(land) : mark.equals(Stable.KIND) ? Horses.trades(land) : mark.equals(Wharf.KIND) ? Wharf.trades(land) : Exchange.trades(land)) {
            Land.Plot plot = mark.equals(GuildHouse.KIND) ? land.guild : mark.equals(Stable.KIND) ? land.stable : mark.equals(Wharf.KIND) ? land.wharf : land.exchange;
            if (plot == null ? searched(land, mark) < SITES && land.plots.size() > ENOUGH : plot.level < 1 && !plot.touched && free(level, plot)) {
                job = new Job(land, level, mark, plot, 1);
                return;
            }
        }
        if (land.plots.size() < land.buildings() && land.searched < SITES) {
            String kind = kind(land.plots.size());
            job = new Job(land, level, kind, null, limit(kind, land.level(land.plots.size())));
        }
    }

    static boolean landmark(String kind) {
        return kind.equals(GuildHouse.KIND) || kind.equals(Stable.KIND) || kind.equals(ExchangeHouse.KIND) || kind.equals(Wharf.KIND);
    }

    private static Design landmark(String kind, String style, int rotation) {
        return kind.equals(Stable.KIND) ? Stable.design(style, rotation) : kind.equals(ExchangeHouse.KIND) ? ExchangeHouse.design(style, rotation)
                : kind.equals(Wharf.KIND) ? Wharf.design(style, rotation) : GuildHouse.design(style, rotation);
    }

    static String kind(int index) {
        return ORDER[index % ORDER.length];
    }

    static int rotation(Land land) {
        return new Random(land.seed + land.plots.size() * 31L).nextInt(4);
    }

    /** 살펴볼 자리의 가장 작은 모서리. 가운데에서 나선으로 돈다. */
    static int[] corner(Land land, int number, int width, int depth) {
        double angle = number * 2.399963 + (land.seed & 7);
        double radius = 7.2 * Math.sqrt(number);
        return new int[]{land.x + (int) Math.round(Math.cos(angle) * radius) - width / 2, land.z + (int) Math.round(Math.sin(angle) * radius) - depth / 2};
    }

    /** 도면 묶음에 없는 건물의 자리. 다음 건물의 번호를 맞추려고 남긴다. */
    static Land.Plot missing() {
        Land.Plot plot = new Land.Plot("house", 0, -999, 0, 0, 0, 0);
        plot.touched = true;
        return plot;
    }

    static int limit(String kind, int level) {
        return kind.equals("tavern") ? Math.min(3, level) : level;
    }

    /** 자리가 모두 불러와져 있고 그 안에 플레이어가 없는지. */
    private static boolean free(ServerLevel level, Land.Plot plot) {
        AABB box = new AABB(plot.x - 2, plot.y - 10, plot.z - 2, plot.x + plot.width + 2, plot.y + 40, plot.z + plot.depth + 2);
        return loaded(level, plot.x, plot.z, plot.width, plot.depth) && level.players().stream().noneMatch(p -> box.contains(p.position()));
    }

    /** 이 청크가 다 만들어졌는지. hasChunk는 만드는 중이어도 true라서, 그 말만 믿고 블록을 읽으면 다 만들어질 때까지 서버가 멈춘다. */
    static boolean ready(ServerLevel level, int chunkX, int chunkZ) {
        return level.getChunkSource().getChunkNow(chunkX, chunkZ) != null;
    }

    static boolean loaded(ServerLevel level, int x, int z, int width, int depth) {
        for (int cx = x >> 4; cx <= x + width >> 4; cx++) {
            for (int cz = z >> 4; cz <= z + depth >> 4; cz++) {
                if (!ready(level, cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** 틱마다 부른다. 한 번에 한 채만 짓는다. */
    static void build() {
        if (job == null) {
            return;
        }
        try {
            if (job.blocks == null ? !prepare() : !place()) {
                job = null;
            }
        } catch (RuntimeException error) {
            // 도면 하나가 잘못되어도 게임은 계속되어야 한다
            ColonyDynasty.LOGGER.error("Could not build {} in {}", job.kind, job.land.name, error);
            if (job.plot != null) {
                job.plot.touched = true;
            } else {
                skip(job.land, job.kind, SITES);
            }
            job = null;
        }
    }

    /** 도면을 읽고 터를 정한다. 계속할 일이 있으면 true. */
    private static boolean prepare() {
        if (job.landmark()) {
            Size size = landmark(job.kind, job.land.style, job.rotation).size();
            if (job.plot == null && !site(size.width(), size.depth())) {
                return false;
            }
            Design design = landmark(job.kind, job.land.style, job.plot.rotation);
            job.ground = design.ground();
            job.height = size.height();
            job.blocks = design.blocks();
            level(job);
            return true;
        }
        if (job.loading == null) {
            if (job.plot != null) {
                job.plot.touched = true;
            } else {
                // 이 묶음에는 없는 건물이다. 집으로 대신한다
                job.land.plots.add(missing());
            }
            return false;
        }
        if (!job.loading.isDone()) {
            return true;
        }
        Blueprint blueprint = job.loading.isCompletedExceptionally() ? null : job.loading.join();
        if (blueprint == null) {
            job.path++;
            job.load();
            return true;
        }
        blueprint.setRotationMirror(RotationMirror.NOT_MIRRORED[job.rotation], job.level);
        if (job.plot == null && !site(blueprint.getSizeX(), blueprint.getSizeZ())) {
            return false;
        }
        job.ground = ground(blueprint);
        job.height = blueprint.getSizeY();
        job.blocks = blueprint.getBlockInfoAsList();
        level(job);
        return true;
    }

    /** 도면에서 땅의 높이인 층. */
    private static int ground(Blueprint blueprint) {
        return blueprint.getPrimaryBlockOffset().getY() - BlueprintTagUtils.getGroundAnchorOffset(blueprint, 1);
    }

    // ---- 땅과 함께 만들 때 쓰는 도면. 여러 스레드에서 부른다 ----

    public record Size(int width, int depth, int height) {
    }

    public record Design(Size size, int ground, List<BlockInfo> blocks) {
    }

    /** 이 도면을 쓰는 블루프린트 경로. 읽히는 것이 없으면 null이다. */
    static String blueprintPath(ServerLevel level, String style, String kind, int stage) {
        for (String path : PATHS.getOrDefault(kind, PATHS.get("house"))) {
            String file = path + stage + ".blueprint";
            if (Blueprints.read(level, style, file) != null) {
                return file;
            }
        }
        return null;
    }

    /** 이 마을의 깨어 있던 주민 목록을 버린다. 정착지가 되어 마을이 사라질 때 쓴다. */
    static void release(Land land) {
        AWAKE.remove(land.id);
        if (job != null && job.land == land) {
            job = null;
        }
    }

    /** 크기는 작아서 계속 기억하고, 블록까지 든 도면은 최근 것만 기억한다. */
    private static final Map<String, Optional<Size>> SIZES = new ConcurrentHashMap<>();
    private static final Cache<String, Optional<Design>> DESIGNS = CacheBuilder.newBuilder().maximumSize(48).softValues().build();

    static Size size(ServerLevel level, String style, String kind, int stage, int rotation) {
        String key = style + "/" + kind + stage + "/" + rotation;
        Optional<Size> size = SIZES.get(key);
        if (size == null) {
            size = Optional.ofNullable(design(level, style, kind, stage, rotation)).map(Design::size);
            SIZES.put(key, size);
        }
        return size.orElse(null);
    }

    /** 없는 도면이면 null. */
    static Design design(ServerLevel level, String style, String kind, int stage, int rotation) {
        try {
            return DESIGNS.get(style + "/" + kind + stage + "/" + rotation, () -> {
                if (landmark(kind)) {
                    return Optional.of(landmark(kind, style, rotation));
                }
                for (String path : PATHS.getOrDefault(kind, PATHS.get("house"))) {
                    Blueprint blueprint = Blueprints.read(level, style, path + stage + ".blueprint");
                    if (blueprint != null) {
                        blueprint.setRotationMirror(RotationMirror.NOT_MIRRORED[rotation], level);
                        return Optional.of(new Design(new Size(blueprint.getSizeX(), blueprint.getSizeZ(), blueprint.getSizeY()), ground(blueprint), blueprint.getBlockInfoAsList()));
                    }
                }
                return Optional.empty();
            }).orElse(null);
        } catch (ExecutionException | UncheckedExecutionException error) {
            ColonyDynasty.LOGGER.error("Could not read the {} of {}", kind, style, error);
            return null;
        }
    }

    /** 새 터를 찾는다. 가운데에서 나선으로 돌며 고른 땅을 고른다. */
    private static boolean site(int width, int depth) {
        if (job.kind.equals(Wharf.KIND)) {
            return wharfSite();
        }
        Land land = job.land;
        for (int tries = 0; tries < 12 && searched(land, job.kind) < SITES; tries++) {
            int[] corner = corner(land, searched(land, job.kind), width, depth);
            int x = corner[0];
            int z = corner[1];
            if (!loaded(job.level, x, z, width, depth)) {
                return false; // 플레이어가 더 가까이 오면 다시 본다
            }
            skip(land, job.kind, 1);
            if (land.built().stream().anyMatch(p -> p.overlaps(x, z, width, depth, 3)) || taken(land, x, z, width, depth)) {
                continue;
            }
            Integer y = flat(x, z, width, depth);
            // 벼랑 아래위로 갈라지지 않게 마을 가운데와 높이가 비슷한 곳만 쓴다
            if (y != null && Math.abs(y - land.y) <= 14) {
                job.plot = new Land.Plot(job.kind, x, y, z, width, depth, job.rotation);
                if (free(job.level, job.plot)) {
                    if (job.landmark()) {
                        // 항구는 앞이 바다를 보도록 자리를 찾을 때 정했으므로 다시 돌리지 않는다
                        if (!job.kind.equals(Wharf.KIND)) {
                            job.plot = GuildHouse.facing(job.plot, land.x, land.z);
                        }
                        if (job.kind.equals(Stable.KIND)) {
                            land.stable = job.plot;
                        } else if (job.kind.equals(ExchangeHouse.KIND)) {
                            land.exchange = job.plot;
                        } else if (job.kind.equals(Wharf.KIND)) {
                            land.wharf = job.plot;
                        } else {
                            land.guild = job.plot;
                        }
                    } else {
                        land.plots.add(job.plot);
                    }
                    return true;
                }
                job.plot = null;
                skip(land, job.kind, -1);
                return false;
            }
        }
        WorldData.get(job.level.getServer()).setDirty();
        return false;
    }

    /**
     * 항구의 자리는 물가를 보고 고른다. 앞이 바다를 향하도록 회전도 함께 정한다. 자리는 한 번 찾으면 답이 정해진다.
     * 불려 오지 않은 청크를 만나면 그 자리는 버리고, 다 불려 온 뒤에 다시 본다(이때는 세지 않는다).
     */
    private static boolean wharfSite() {
        Land land = job.land;
        ServerLevel level = job.level;
        int sea = level.getSeaLevel();
        RandomState random = level.getChunkSource().randomState();
        if (!Wharf.wanted(land, (x, z) -> level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z), random.sampler()))) {
            land.wharfSearched = SITES;
            WorldData.get(level.getServer()).setDirty();
            return false;
        }
        boolean[] unready = {false};
        Land.Plot plot = Wharf.site(land.x, land.z, (x, z) -> {
            if (!ready(level, x >> 4, z >> 4)) {
                unready[0] = true;
                return Wharf.UNKNOWN;
            }
            // 맨 위 블록이 물이면 물이다. 땅이면 그 블록의 높이다
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            return level.getBlockState(new BlockPos(x, top, z)).getFluidState().isEmpty() ? top : Wharf.WATER;
        }, p -> taken(land, p.x, p.z, p.width, p.depth) || land.built().stream().anyMatch(b -> b.overlaps(p.x, p.z, p.width, p.depth, 3)) || Wharf.pierTaken(land, p, sea), sea);
        if (plot == null) {
            if (!unready[0]) {
                land.wharfSearched = SITES;
                WorldData.get(level.getServer()).setDirty();
            }
            return false;
        }
        land.wharf = plot;
        WorldData.get(level.getServer()).setDirty();
        job.rotation = plot.rotation;
        job.plot = plot;
        return true;
    }

    private static int searched(Land land, String kind) {
        return kind.equals(GuildHouse.KIND) ? land.guildSearched : kind.equals(Stable.KIND) ? land.stableSearched : kind.equals(ExchangeHouse.KIND) ? land.exchangeSearched
                : kind.equals(Wharf.KIND) ? land.wharfSearched : land.searched;
    }

    private static void skip(Land land, String kind, int step) {
        switch (kind) {
            case GuildHouse.KIND -> land.guildSearched += step;
            case Stable.KIND -> land.stableSearched += step;
            case ExchangeHouse.KIND -> land.exchangeSearched += step;
            case Wharf.KIND -> land.wharfSearched += step;
            default -> land.searched += step;
        }
    }

    /** 플레이어가 손댄 땅이나 플레이어의 정착지인지. */
    private static boolean taken(Land land, int x, int z, int width, int depth) {
        for (int cx = x >> 4; cx <= x + width >> 4; cx++) {
            for (int cz = z >> 4; cz <= z + depth >> 4; cz++) {
                if (land.claimed.contains(ChunkPos.asLong(cx, cz)) || Citizens.at(job.level, new BlockPos(cx * 16 + 8, land.y, cz * 16 + 8)) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 고른 땅이면 그 높이, 물이거나 비탈이면 null. */
    private static Integer flat(int x, int z, int width, int depth) {
        List<Integer> heights = new ArrayList<>();
        for (int dx = 0; dx <= width; dx += Math.max(1, width / 4)) {
            for (int dz = 0; dz <= depth; dz += Math.max(1, depth / 4)) {
                Integer y = ground(job.level, x + dx, z + dz);
                if (y == null) {
                    return null;
                }
                heights.add(y);
            }
        }
        heights.sort(null);
        return heights.get(heights.size() - 1) - heights.get(0) > 5 ? null : heights.get(heights.size() / 2);
    }

    /** 집과 나무를 걷어 낸 땅의 높이. 물이면 null. */
    static Integer ground(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        for (int i = 0; i < 48 && pos.getY() > level.getMinBuildHeight(); i++) {
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty() && !state.is(Blocks.LADDER)) {
                return null;
            }
            if (natural(state)) {
                return pos.getY();
            }
            pos.move(0, -1, 0);
        }
        return null;
    }

    private static boolean natural(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
                || state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SANDSTONE);
    }

    /** 옛 건물과 나무를 치우고 터를 고른다. */
    private static void level(Job job) {
        if (job.target > 0) {
            foundation(job.level, job.plot, new BoundingBox(job.plot.x, 0, job.plot.z, job.plot.x + job.plot.width - 1, 0, job.plot.z + job.plot.depth - 1));
        }
    }

    /** 건물 밑이 비지 않게 흙으로 메운다. box 안의 칸만 다룬다. */
    static void foundation(WorldGenLevel level, Land.Plot plot, BoundingBox box) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.max(plot.x, box.minX()); x < plot.x + plot.width && x <= box.maxX(); x++) {
            for (int z = Math.max(plot.z, box.minZ()); z < plot.z + plot.depth && z <= box.maxZ(); z++) {
                BlockState soil = level.getBlockState(pos.set(x, plot.y - 1, z));
                if (!natural(soil)) {
                    soil = Blocks.DIRT.defaultBlockState();
                }
                for (int y = plot.y; y > plot.y - 8; y--) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (natural(state) && y < plot.y) {
                        break;
                    }
                    if (!state.isSolid() || !natural(state)) {
                        level.setBlock(pos, soil, FLAGS);
                    }
                }
            }
        }
    }

    /** 몇백 블록을 놓는다. 더 놓을 것이 있으면 true. */
    private static boolean place() {
        Land.Plot plot = job.plot;
        if (!loaded(job.level, plot.x, plot.z, plot.width, plot.depth)) {
            return false;
        }
        Random random = new Random(job.land.seed + job.at);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < SPEED; i++) {
            // 허물 때는 위에서부터 없앤다
            int index = job.target == 0 ? job.blocks.size() - 1 - job.at : job.at;
            if (index < 0 || index >= job.blocks.size()) {
                finish(plot);
                return false;
            }
            job.at++;
            BlockInfo info = job.blocks.get(index);
            int y = info.getPos().getY() - job.ground;
            pos.set(plot.x + info.getPos().getX(), plot.y + y, plot.z + info.getPos().getZ());
            if (job.target == 0) {
                ruin(pos, y, random);
            } else {
                put(job.level, info, pos.immutable(), y);
            }
        }
        return true;
    }

    /** 도면의 이 블록이 마을에 그대로 놓이는지. */
    static boolean placed(BlockState state) {
        String owner = state == null ? "" : BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace();
        return state != null && !state.isAir() && !owner.equals("minecolonies") && !owner.equals("structurize") && !owner.equals("multipiston");
    }

    /** 도면의 블록 하나를 놓는다. level은 이미 있는 월드이거나 만들고 있는 땅이다. */
    static void put(WorldGenLevel level, BlockInfo info, BlockPos pos, int y) {
        BlockState state = info.getState();
        String owner = state == null ? "" : BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace();
        String name = state == null ? "" : BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (owner.equals("structurize") && name.equals("blocksolidsubstitution")) {
            if (!level.getBlockState(pos).isSolid()) {
                level.setBlock(pos, Blocks.DIRT.defaultBlockState(), FLAGS);
            }
            return;
        }
        // 정착지의 일터와 도면용 표시는 이웃 마을에 놓지 않는다
        boolean empty = !placed(state);
        if (empty) {
            boolean marker = owner.equals("structurize");
            if ((y > 0 || !marker && state != null) && !level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
            }
            return;
        }
        if (level.getBlockState(pos) != state) {
            level.setBlock(pos, state, FLAGS);
        }
        fill(level, info, pos);
    }

    /** 놓은 블록에 도면의 내용물을 넣는다. */
    static void fill(WorldGenLevel level, BlockInfo info, BlockPos pos) {
        if (info.getTileEntityData() != null) {
            CompoundTag tag = info.getTileEntityData().copy();
            tag.putInt("x", pos.getX());
            tag.putInt("y", pos.getY());
            tag.putInt("z", pos.getZ());
            if (level instanceof ServerLevel world) {
                PlacementHandlers.handleTileEntityPlacement(tag, world, pos, RotationMirror.NONE);
                world.sendBlockUpdated(pos, info.getState(), info.getState(), Block.UPDATE_CLIENTS);
            } else if (level.getBlockEntity(pos) != null) {
                Blueprints.fill(level.getBlockEntity(pos), tag, level.getLevel());
            }
        }
    }

    /** 불탄 자리. 위로 갈수록 많이 무너진다. */
    private static void ruin(BlockPos pos, int y, Random random) {
        BlockState state = job.level.getBlockState(pos);
        if (y <= 0 || state.isAir()) {
            return;
        }
        double left = state.isSolid() ? 0.55 - 0.07 * y : 0;
        if (random.nextDouble() > left) {
            job.level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        } else if (state.is(BlockTags.PLANKS) || state.is(BlockTags.LOGS)) {
            job.level.setBlock(pos, (random.nextInt(4) == 0 ? Blocks.COAL_BLOCK : Blocks.BLACKSTONE).defaultBlockState(), FLAGS);
        }
    }

    private static void finish(Land.Plot plot) {
        plot.level = job.target;
        WorldData.get(job.level.getServer()).setDirty();
        if (job.kind.equals(Wharf.KIND) && job.target > 0) {
            // 판매대가 다 지어진 뒤에 잔교를 놓는다. 이미 있는 블록은 플레이어의 것일 수 있으니 건드리지 않는다
            WharfPier.build(job.level, WharfPier.at(Wharf.tip(plot), job.level.getSeaLevel(), plot.y), null, true);
        }
        // 지붕 위나 벽 속에 갇힌 사람은 다시 내보낸다
        AABB box = new AABB(plot.x, plot.y - 8, plot.z, plot.x + plot.width, plot.y + job.height, plot.z + plot.depth);
        job.level.getEntitiesOfClass(Townsman.class, box).forEach(Townsman::discard);
        if (job.kind.equals(GuildHouse.KIND) || job.kind.equals("tavern")) {
            // 접수원이 새 접수대로 옮겨 간다
            forget(job.land, Folk.DESK);
        }
    }

    /** 플레이어가 블록을 놓거나 부쉈다. 그 건물은 이제 고치지 않는다. */
    public static void onEdit(ServerLevel level, BlockPos pos, boolean placed) {
        WorldData data = WorldData.get(level.getServer());
        Land land = Lands.at(data, level, pos, Lands.RADIUS + 16);
        if (land == null) {
            return;
        }
        if (placed) {
            land.claimed.add(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        }
        land.built().stream().filter(p -> p.overlaps(pos.getX(), pos.getZ(), 1, 1, 0) && pos.getY() > p.y - 10).forEach(p -> p.touched = true);
        data.setDirty();
    }

    // ---- 사람 ----

    private static void people(ServerLevel level, Land land) {
        List<Townsman> folk = AWAKE.get(land.id);
        folk.removeIf(t -> t.isRemoved() || !t.isAlive());
        if (land.ruined) {
            folk.forEach(Townsman::discard);
            Horses.sleep(land);
            return;
        }
        int all = AWAKE.values().stream().mapToInt(List::size).sum();
        int wanted = Math.min(ModConfig.landCrowd(), (int) Math.round(land.scale.visible * (0.6 + 0.4 * land.people / land.scale.people)));
        Random random = new Random();
        guild(level, land, folk, random);
        watch(level, land, folk, random);
        wrangler(level, land, folk);
        banker(level, land, folk);
        shipwright(level, land, folk);
        for (int slot = 0, added = 0; slot < wanted && all + added < CROWD && added < 3; slot++) {
            int index = slot;
            // 배 상인의 자리는 항구의 몫이라 보통 주민은 그 번호를 받지 않는다
            if (index != Folk.BERTH && folk.stream().noneMatch(t -> t.slot == index) && !Secrets.hidden(level.getServer(), land.slot(index))) {
                BlockPos pos = spot(level, land, slot == 0 ? 14 : 34, random);
                if (pos == null) {
                    continue;
                }
                Townsman person = ModEntities.TOWNSMAN.get().create(level);
                if (person != null) {
                    folk.add(enter(level, land, slot, pos, person));
                    added++;
                }
            }
        }
    }

    /** 무슨 일이 있었던 마을에는 며칠 동안 경비병이 한 명 더 선다. */
    private static void watch(ServerLevel level, Land land, List<Townsman> folk, Random random) {
        boolean needed = Secrets.hushed(level.getServer(), land);
        if (!needed) {
            folk.stream().filter(t -> t.slot == Folk.WATCH).forEach(Townsman::discard);
        } else if (folk.stream().noneMatch(t -> t.slot == Folk.WATCH)) {
            BlockPos pos = spot(level, land, 20, random);
            Townsman guard = pos == null ? null : ModEntities.TOWNSMAN.get().create(level);
            if (guard != null) {
                folk.add(enter(level, land, Folk.WATCH, pos, guard));
            }
        }
    }

    /** 마구간의 말과 말 상인. */
    private static void wrangler(ServerLevel level, Land land, List<Townsman> folk) {
        Horses.tick(level, land);
        if (folk.stream().noneMatch(t -> t.slot == Folk.YARD) && !Secrets.hidden(level.getServer(), land.slot(Folk.YARD))) {
            BlockPos pos = Horses.desk(level, land);
            Townsman trader = pos == null ? null : ModEntities.TOWNSMAN.get().create(level);
            if (trader != null) {
                folk.add(enter(level, land, Folk.YARD, pos, trader));
                trader.settleAt(pos, 1);
            }
        }
    }

    /** 환전소의 환전상. */
    private static void banker(ServerLevel level, Land land, List<Townsman> folk) {
        if (folk.stream().noneMatch(t -> t.slot == Folk.TILL)) {
            BlockPos pos = Exchange.desk(level, land);
            Townsman banker = pos == null ? null : ModEntities.TOWNSMAN.get().create(level);
            if (banker != null) {
                folk.add(enter(level, land, Folk.TILL, pos, banker));
                banker.settleAt(pos, 1);
            }
        }
    }

    /** 항구의 배 상인. 지어진 항구나 시작 왕국의 부두에 선다. 항구가 없으면 없다. */
    private static void shipwright(ServerLevel level, Land land, List<Townsman> folk) {
        if (!Wharf.trades(land) || folk.stream().anyMatch(t -> t.slot == Folk.BERTH) || Secrets.hidden(level.getServer(), land.slot(Folk.BERTH))) {
            return;
        }
        Kingdom.Harbor harbor = Kingdom.harbor();
        BlockPos pos = land.wharf != null && land.wharf.level > 0 ? Wharf.berth(land.wharf) : land.start && harbor != null ? harbor.at(-4, 3, 1) : null;
        Townsman trader = pos == null ? null : ModEntities.TOWNSMAN.get().create(level);
        if (trader != null) {
            folk.add(enter(level, land, Folk.BERTH, pos, trader));
            trader.settleAt(pos, 1);
        }
    }

    /** 접수원과 길드에 머무는 모험가. 마을 사람보다 먼저 나온다. */
    private static void guild(ServerLevel level, Land land, List<Townsman> folk, Random random) {
        if (folk.stream().noneMatch(t -> t.slot == Folk.DESK)) {
            BlockPos pos = Guilds.desk(level, land);
            Townsman clerk = pos == null ? null : ModEntities.TOWNSMAN.get().create(level);
            if (clerk != null) {
                folk.add(enter(level, land, Folk.DESK, pos, clerk));
                clerk.settleAt(pos, 1);
            }
        }
        List<UUID> guests = Wanderers.guests(level.getServer(), land);
        folk.stream().filter(t -> t.guise != null && !guests.contains(t.guise)).forEach(Townsman::discard);
        for (UUID guest : guests) {
            if (folk.stream().noneMatch(t -> guest.equals(t.guise))) {
                BlockPos pos = Guilds.seat(level, land, random);
                if (pos != null) {
                    lodge(level, land, guest, pos, 6);
                }
            }
        }
    }

    /** 마을에 머무는 모험가를 이 자리에 내보낸다. 마을이 깨어 있지 않으면 아무 일도 없다. */
    static void lodge(ServerLevel level, Land land, UUID guest, BlockPos pos, int radius) {
        List<Townsman> folk = AWAKE.get(land.id);
        Townsman person = folk == null ? null : ModEntities.TOWNSMAN.get().create(level);
        if (person != null) {
            person.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            person.lodge(land.id, guest);
            person.settleAt(pos, radius);
            person.setCustomName(Wanderers.title(level.getServer(), guest));
            level.addFreshEntity(person);
            folk.add(person);
        }
    }

    /** 자리의 사람을 월드에 내보낸다. */
    static Townsman enter(ServerLevel level, Land land, int slot, BlockPos pos, Townsman person) {
        person.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        person.employ(land.id, slot, Folk.of(slot));
        person.settleAt(new BlockPos(land.x, pos.getY(), land.z), 44);
        String name = nameOf(level.getServer(), land, slot);
        person.setCustomName(Component.translatable("folk.colonydynasty.named", Component.translatable("folk.colonydynasty." + person.job.key()), name));
        if (person.job == Folk.GUARD) {
            person.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            person.setDropChance(EquipmentSlot.MAINHAND, 0);
        }
        level.addFreshEntity(person);
        return person;
    }

    public static String nameOf(MinecraftServer server, Land land, int slot) {
        Person known = DynastyData.get(server).state.person(land.slot(slot));
        return known == null ? land.nameOf(slot) : known.name;
    }

    /** 바깥의 고른 땅. 찾지 못하면 null. */
    static BlockPos spot(ServerLevel level, Land land, int radius, Random random) {
        for (int i = 0; i < 12; i++) {
            BlockPos pos = open(level, land.x + random.nextInt(2 * radius + 1) - radius, land.z + random.nextInt(2 * radius + 1) - radius);
            if (pos != null) {
                return pos;
            }
        }
        return null;
    }

    /** 이 칸이 하늘이 보이는 땅이면 서 있을 자리, 아니면 null. */
    static BlockPos open(ServerLevel level, int x, int z) {
        if (!ready(level, x >> 4, z >> 4)) {
            return null;
        }
        Integer y = ground(level, x, z);
        BlockPos pos = y == null ? null : new BlockPos(x, y + 1, z);
        return pos != null && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) <= y + 2 ? pos : null;
    }

    /** 자리의 사람이 바뀌었으니 지금 나와 있는 사람은 들어가게 한다. */
    static void forget(Land land, int slot) {
        AWAKE.getOrDefault(land.id, List.of()).stream().filter(t -> t.slot == slot).forEach(Townsman::discard);
    }

    /** 이웃 사람의 외형. 만난 사람은 가계도의 외형이고, 아니면 지금만 쓰는 외형이다. */
    static CompoundTag look(ServerLevel level, Townsman townsman) {
        MinecraftServer server = level.getServer();
        if (townsman.lodger && townsman.guise != null) {
            DynastyData data = DynastyData.get(server);
            Person child = data.state.person(townsman.guise);
            if (child != null && !child.adult) {
                // 정착지 없는 아이는 아이 옷을 입는다
                return Looks.dress(level, Looks.of(data, level, child), child.female, "minecraft:none");
            }
        }
        if (townsman.job == Folk.ADVENTURER) {
            Person known = DynastyData.get(server).state.person(townsman.guise);
            return look(level, townsman.guise, known == null ? Wanderers.female(townsman.guise) : known.female, townsman.job);
        }
        if (townsman.guise != null) {
            DynastyData data = DynastyData.get(server);
            Person traveler = data.state.person(townsman.guise);
            return traveler != null ? Looks.of(data, level, traveler) : look(level, townsman.guise, (townsman.guise.hashCode() & 1) == 0, townsman.job);
        }
        Land land = WorldData.get(server).lands.get(townsman.land);
        if (land == null) {
            return null;
        }
        // 쳐들어온 병사는 자리가 없다
        UUID id = townsman instanceof Soldier ? townsman.getUUID() : land.slot(townsman.slot);
        boolean female = townsman instanceof Soldier ? (id.hashCode() & 3) == 0 : land.female(townsman.slot);
        return look(level, id, female, townsman.job);
    }

    static CompoundTag look(ServerLevel level, UUID id, boolean female, Folk job) {
        DynastyData data = DynastyData.get(level.getServer());
        Person person = data.state.person(id);
        CompoundTag look = person != null ? Looks.of(data, level, person) : LOOKS.get(id);
        CompoundTag dressed = Looks.dress(level, look, female, job.outfit);
        if (dressed != look) {
            if (person == null) {
                LOOKS.put(id, dressed);
            } else {
                data.looks.put(id, dressed);
                data.setDirty();
            }
        }
        return dressed;
    }

    // ---- 다치고 죽기 ----

    static void onHurt(Townsman victim, ServerPlayer player) {
        WorldData data = WorldData.get(player.server);
        Land land = data.lands.get(victim.land);
        if (land == null) {
            return;
        }
        if (Secrets.onHurt(victim, land, player)) {
            return;
        }
        Relation relation = land.relation(player.getUUID());
        if (relation.war == null) {
            relation.change(-4);
            data.setDirty();
        }
        // 둘레의 경비병이 달려온다
        folk(land).stream().filter(t -> t.job == Folk.GUARD && t.distanceToSqr(victim) < 32 * 32).forEach(t -> t.setTarget(player));
    }

    static void onDeath(Townsman victim, ServerPlayer killer) {
        MinecraftServer server = victim.level().getServer();
        WorldData data = WorldData.get(server);
        Land land = data.lands.get(victim.land);
        if (land == null) {
            return;
        }
        if (victim.guise != null) {
            Wanderers.die(server, victim.guise);
            return;
        }
        if (victim instanceof Soldier soldier) {
            Wars.onSoldierDeath(server, land, soldier);
            return;
        }
        String name = nameOf(server, land, victim.slot);
        boolean ruler = victim.slot == 0;
        land.people = Math.max(1, land.people - 1);
        if (victim.job == Folk.GUARD) {
            land.army = Math.max(0, land.army - 1);
        }
        boolean secret = killer != null && Secrets.marked(victim, killer);
        Lands.vacate(server, land, victim.slot, true);
        if (secret && Secrets.onDeath(victim, land, killer, name)) {
            data.setDirty();
            return;
        }
        if (killer != null) {
            Relation relation = land.relation(killer.getUUID());
            relation.change(ruler ? -80 : -25);
            Residents.crime(killer, land);
            if (ruler) {
                relation.remember(Relation.Memory.MURDER);
                Lands.gossip(data, killer.getUUID(), land, -15, null);
                Stories.tell(server, "ruler_slain", land.name, name, PlayerService.nameOf(killer));
            }
            killer.sendSystemMessage(Component.translatable("message.colonydynasty.land_grieves", land.name, name).withStyle(ChatFormatting.RED));
        }
        data.setDirty();
    }
}

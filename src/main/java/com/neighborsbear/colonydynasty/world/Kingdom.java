package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.compat.WaystoneBridge;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.storage.ServerLevelData;

import java.util.ArrayList;
import java.util.List;

/**
 * 새 월드에 저절로 서는 시작 왕국. 설정(start.kingdom)을 켰을 때만 생긴다.
 * 월드가 처음 만들어질 때 자리만 정해 두고, 마을은 그 청크의 땅과 함께 만들어진다.
 */
public final class Kingdom {
    /** 부두의 크기. 물가를 0으로 보고 바다 쪽이 +다. */
    static final int INLAND = 22;
    static final int PIER = 18;
    static final int HALF = 7;
    /** 마을 가운데에서 물가까지의 거리. 부두의 끝도 구조물의 한계 안에 있어야 한다. */
    private static final int SHORE_MIN = 48;
    private static final int SHORE_MAX = 92;
    /** 이 안에는 다른 구조물이 서지 않는다(청크). */
    private static final int CLEAR = 14;

    /** 물가의 부두. (dx, dz)는 바다 쪽이고 y는 널빤지의 높이다. */
    record Harbor(int x, int y, int z, int dx, int dz) {
        BlockPos at(int along, int side, int up) {
            return new BlockPos(x + dx * along - dz * side, y + up, z + dz * along + dx * side);
        }

        BoundingBox box() {
            return BoundingBox.fromCorners(at(-INLAND, -HALF, -24), at(PIER, HALF, 16));
        }
    }

    /** 왕국의 자리. 바닷가가 아니면 harbor가 null이다. */
    record Site(ChunkPos chunk, Scale scale, Harbor harbor) {
        boolean covers(int x, int z, int margin) {
            return Math.hypot(chunk.getMiddleBlockX() - x, chunk.getMiddleBlockZ() - z) <= Lands.RADIUS + margin
                    || harbor != null && harbor.box().inflatedBy(margin).intersects(x, z, x, z);
        }
    }

    /** 땅을 만드는 스레드에서도 읽으므로 통째로 바꾼다. */
    private static volatile Site site;

    /** 시작 왕국의 부두. 왕국이 없으면 null. */
    public static Harbor harbor() {
        Site current = site;
        return current == null ? null : current.harbor();
    }

    private Kingdom() {
    }

    static void clear() {
        site = null;
    }

    /** 오버월드를 불러왔다. 왕국이 있는 월드면 자리를 기억해 낸다. */
    public static void load(ServerLevel level) {
        CompoundTag tag = WorldData.get(level.getServer()).kingdom;
        site = tag.isEmpty() ? null : read(tag);
    }

    /** 왕국의 땅인지. 왕국이 없는 월드면 언제나 false다. */
    public static boolean holds(Level level, BlockPos pos) {
        Site here = site;
        return here != null && level.dimension() == Level.OVERWORLD && here.covers(pos.getX(), pos.getZ(), 16);
    }

    // ---- 새 월드 ----

    /** 월드 시작점을 정할 차례다. 왕국의 자리를 정했으면 true, 바닐라에 맡기면 false. */
    public static boolean create(ServerLevel level, ServerLevelData world) {
        if (!ModConfig.startKingdom()) {
            return false;
        }
        MinecraftServer server = level.getServer();
        if (!ModConfig.lands() || !ModConfig.landBuildings() || !server.getWorldData().worldGenOptions().generateStructures()) {
            ColonyDynasty.LOGGER.warn("start.kingdom needs lands.enabled, lands.buildings and the world option to generate structures. No starting kingdom was made.");
            return false;
        }
        long began = System.currentTimeMillis();
        Site found = null;
        try {
            found = new Search(level).run();
        } catch (RuntimeException error) {
            // 왕국이 없어도 월드는 열려야 한다
            ColonyDynasty.LOGGER.error("Could not find a place for the starting kingdom", error);
        }
        if (found == null) {
            ColonyDynasty.LOGGER.warn("Found no place for the starting kingdom");
            return false;
        }
        WorldData data = WorldData.get(server);
        data.kingdom = write(found);
        data.setDirty();
        site = found;
        BlockPos spawn = found.harbor == null ? outskirts(level, found) : found.harbor.at(-5, 0, 1);
        // 시작점은 부두의 광장이고, 마을 쪽을 바라본다
        float angle = found.harbor == null ? 0 : (float) Math.toDegrees(Math.atan2(found.harbor.dx, -found.harbor.dz));
        world.setSpawn(spawn, angle);
        if (found.harbor != null) {
            // 물이나 지붕에서 시작하지 않게 한자리에서 시작한다
            level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, server);
        }
        if (ModConfig.startBorder() > 0) {
            WorldBorder border = new WorldBorder();
            border.setCenter(found.chunk.getMiddleBlockX(), found.chunk.getMiddleBlockZ());
            border.setSize(ModConfig.startBorder());
            world.setWorldBorder(border.createSettings());
        }
        ColonyDynasty.LOGGER.info("Chose a place for the starting kingdom in {} ms", System.currentTimeMillis() - began);
        return true;
    }

    /** 바닷가가 아닐 때의 시작점. 건물이 서지 않는 마을 바깥이다. */
    private static BlockPos outskirts(ServerLevel level, Site site) {
        Settlements.Terrain terrain = Settlements.terrain(level);
        for (int step = 0; step < 32; step++) {
            double angle = step * Math.PI / 16;
            int x = site.chunk.getMiddleBlockX() + (int) (Math.cos(angle) * (Lands.RADIUS + 8));
            int z = site.chunk.getMiddleBlockZ() + (int) (Math.sin(angle) * (Lands.RADIUS + 8));
            Integer y = terrain.ground(x, z);
            if (y != null) {
                return new BlockPos(x, y + 1, z);
            }
        }
        return site.chunk.getMiddleBlockPosition(level.getSeaLevel() + 1);
    }

    /** 월드 가운데에서 가까운 곳부터 왕국이 설 만한 자리를 찾는다. */
    private static final class Search {
        /** 한 단계에서 찾는 시간(밀리초). 넘으면 덜 까다로운 단계로 넘어간다. */
        private static final long PATIENCE = 25_000;
        private static final int STEP = 64;
        private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

        private final ServerLevel level;
        private final ChunkGenerator generator;
        private final RandomState random;
        private final Settlements.Terrain terrain;
        private final int sea;
        private final Scale scale = ModConfig.startScale();

        /** @param coast 0이면 바닷가, 1이면 강과 호숫가도, 2면 물이 없어도 된다 */
        private record Stage(int coast, int from, int to, double dry, double even, boolean warm) {
        }

        private static final List<Stage> STAGES = List.of(
                new Stage(0, 0, 2048, 0.6, 0.8, true),
                new Stage(0, 2048, 6144, 0.6, 0.8, true),
                new Stage(0, 0, 3072, 0.5, 0.65, false),
                new Stage(1, 0, 3072, 0.6, 0.7, false),
                new Stage(2, 0, 4096, 0.6, 0.6, false));

        Search(ServerLevel level) {
            this.level = level;
            generator = level.getChunkSource().getGenerator();
            random = level.getChunkSource().randomState();
            terrain = Settlements.terrain(level);
            sea = generator.getSeaLevel();
        }

        Site run() {
            for (Stage stage : STAGES) {
                long end = System.currentTimeMillis() + PATIENCE;
                for (int ring = stage.from / STEP; ring <= stage.to / STEP && System.currentTimeMillis() < end; ring++) {
                    for (int[] cell : ring(ring)) {
                        Site found = look(stage, new ChunkPos(cell[0] * STEP >> 4, cell[1] * STEP >> 4));
                        if (found != null) {
                            return found;
                        }
                    }
                }
            }
            return null;
        }

        /** 한 변이 2r인 네모의 둘레. */
        private static List<int[]> ring(int r) {
            List<int[]> cells = new ArrayList<>();
            for (int i = -r; i <= r; i++) {
                cells.add(new int[]{i, -r});
                if (r > 0) {
                    cells.add(new int[]{i, r});
                }
                if (Math.abs(i) < r) {
                    cells.add(new int[]{-r, i});
                    cells.add(new int[]{r, i});
                }
            }
            return cells;
        }

        private Site look(Stage stage, ChunkPos chunk) {
            int x = chunk.getMiddleBlockX();
            int z = chunk.getMiddleBlockZ();
            // 생물군계는 땅의 높이보다 훨씬 빨리 알 수 있으므로 먼저 거른다
            Holder<Biome> biome = biome(x, z);
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || stage.warm && biome.value().getBaseTemperature() < 0.3F) {
                return null;
            }
            if (stage.coast == 0 && !beside(x, z)) {
                return null;
            }
            // 드문드문 재어 거른 뒤에 촘촘히 잰다
            if (!level(stage, x, z, 36) || !level(stage, x, z, 18)) {
                return null;
            }
            Harbor harbor = stage.coast == 2 ? null : harbor(stage, x, z);
            if (harbor == null && stage.coast < 2) {
                return null;
            }
            Site found = new Site(chunk, scale, harbor);
            List<StructurePiece> pieces = Settlements.plan(level, generator, random, level.getSeed(), chunk, level, scale, null, found);
            long houses = pieces == null ? 0 : pieces.stream().filter(VillageHouse.class::isInstance).count();
            return houses >= Math.max(4, scale.buildings / 2) ? found : null;
        }

        private Holder<Biome> biome(int x, int z) {
            return generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z), random.sampler());
        }

        private boolean beside(int x, int z) {
            for (int[] side : SIDES) {
                for (int offset = -64; offset <= 64; offset += 64) {
                    if (biome(x + side[0] * 128 + side[1] * offset, z + side[1] * 128 + side[0] * offset).is(BiomeTags.IS_OCEAN)) {
                        return true;
                    }
                }
            }
            return false;
        }

        /** 마른 땅이 넓고 높이가 고른지. */
        private boolean level(Stage stage, int x, int z, int gap) {
            Integer middle = terrain.ground(x, z);
            if (middle == null || middle < sea || middle > sea + 14) {
                return false;
            }
            List<Integer> dry = new ArrayList<>();
            int all = 0;
            for (int dx = -72; dx <= 72; dx += gap) {
                for (int dz = -72; dz <= 72; dz += gap) {
                    all++;
                    Integer y = terrain.ground(x + dx, z + dz);
                    if (y != null) {
                        dry.add(y);
                    }
                }
            }
            return dry.size() >= all * stage.dry && dry.stream().filter(y -> Math.abs(y - middle) <= 5).count() >= dry.size() * stage.even;
        }

        /** 마을 가운데에서 가장 가까운, 부두를 놓을 만한 물가. */
        private Harbor harbor(Stage stage, int x, int z) {
            Harbor best = null;
            int near = Integer.MAX_VALUE;
            for (int[] side : SIDES) {
                for (int i = 0; i < 9; i++) {
                    int offset = (i + 1) / 2 * (i % 2 == 0 ? 16 : -16);
                    if (Math.abs(offset) + SHORE_MIN >= near) {
                        break;
                    }
                    int sx = x - side[1] * offset;
                    int sz = z + side[0] * offset;
                    int far = SHORE_MIN - 4;
                    while (far <= SHORE_MAX && terrain.ground(sx + side[0] * far, sz + side[1] * far) != null) {
                        far += 4;
                    }
                    Harbor harbor = new Harbor(sx + side[0] * far, sea, sz + side[1] * far, side[0], side[1]);
                    if (far >= SHORE_MIN && far <= SHORE_MAX && far + Math.abs(offset) < near && fits(harbor, stage.coast == 0 ? 72 : PIER + 4)) {
                        best = harbor;
                        near = far + Math.abs(offset);
                    }
                }
            }
            return best;
        }

        /** 뒤는 낮고 고른 땅이고 앞은 트인 물인지. */
        private boolean fits(Harbor harbor, int open) {
            for (int along = -INLAND; along <= -4; along += 6) {
                for (int side = -6; side <= 6; side += 6) {
                    BlockPos pos = harbor.at(along, side, 0);
                    Integer y = terrain.ground(pos.getX(), pos.getZ());
                    if (y == null || y > sea + 4) {
                        return false;
                    }
                }
            }
            for (int along = 6; along <= open; along += 6) {
                for (int side = -6; side <= 6; side += 6) {
                    BlockPos pos = harbor.at(along, side, 0);
                    if (terrain.ground(pos.getX(), pos.getZ()) != null) {
                        return false;
                    }
                }
            }
            return true;
        }
    }

    // ---- 땅을 만들 때. 여러 스레드에서 부른다 ----

    /** 왕국이 설 청크면 마을을 넣는다. */
    public static void settle(ChunkGenerator generator, RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk) {
        Site here = site;
        if (here == null || !here.chunk.equals(chunk.getPos()) || !ours(generator)) {
            return;
        }
        Registry<Structure> registry = registries.registryOrThrow(Registries.STRUCTURE);
        // 땅을 고르게 하고 장부에 올리는 일은 바닐라 마을의 자리를 빌린다
        Structure village = registry.get(BuiltinStructures.VILLAGE_PLAINS);
        if (village == null || !registry.wrapAsHolder(village).is(StructureTags.VILLAGE)) {
            village = registry.getTag(StructureTags.VILLAGE).flatMap(tag -> tag.stream().findFirst()).map(Holder::value).orElse(null);
        }
        if (village == null) {
            ColonyDynasty.LOGGER.error("There is no village structure to carry the starting kingdom");
            return;
        }
        ServerLevel level = server().overworld();
        List<StructurePiece> pieces = Settlements.plan(level, generator, state.randomState(), state.getLevelSeed(), here.chunk, level, here.scale,
                Settlements.market(registries, village, state.getLevelSeed()), here);
        if (pieces != null && !pieces.isEmpty()) {
            structures.setStartForStructure(SectionPos.bottomOf(chunk), village, new StructureStart(village, here.chunk, 0, new PiecesContainer(pieces)), chunk);
        }
    }

    /** 왕국의 터와 겹칠 다른 땅 위 구조물인지. */
    public static boolean crowds(ChunkGenerator generator, Structure structure, ChunkPos chunk) {
        Site here = site;
        return here != null && structure.step() == GenerationStep.Decoration.SURFACE_STRUCTURES
                && Math.max(Math.abs(here.chunk.x - chunk.x), Math.abs(here.chunk.z - chunk.z)) <= CLEAR && ours(generator);
    }

    private static boolean ours(ChunkGenerator generator) {
        MinecraftServer server = server();
        return server != null && server.overworld() != null && server.overworld().getChunkSource().getGenerator() == generator;
    }

    private static MinecraftServer server() {
        return Settlements.server();
    }

    // ---- 만들어진 뒤 ----

    /** PlayerService.INTERVAL마다 부른다. 왕국을 장부에 올리고, Waystones가 있으면 광장에 비석을 하나 세워 모두에게 알린다. */
    static void tick(MinecraftServer server) {
        Site here = site;
        WorldData data = WorldData.get(server);
        if (here == null) {
            return;
        }
        Land land = data.lands.values().stream().filter(l -> l.start).findFirst().orElse(null);
        if (land == null) {
            // 부두에서는 마을 가운데가 멀 수 있다. 한 번 불러와 장부에 올린다
            server.overworld().getChunk(here.chunk.x, here.chunk.z);
            return;
        }
        if (here.harbor == null || data.kingdom.getBoolean("stone") || !WaystoneBridge.loaded()) {
            return;
        }
        BlockPos pos = here.harbor.at(-9, -4, 1);
        if (Villages.ready(server.overworld(), pos.getX() >> 4, pos.getZ() >> 4)) {
            data.kingdom.putBoolean("stone", true);
            data.setDirty();
            WaystoneBridge.place(server.overworld(), pos, land.name);
        }
    }

    // ---- 저장 ----

    private static CompoundTag write(Site site) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("x", site.chunk.x);
        tag.putInt("z", site.chunk.z);
        tag.putString("scale", site.scale.key());
        if (site.harbor != null) {
            tag.putIntArray("harbor", new int[]{site.harbor.x, site.harbor.y, site.harbor.z, site.harbor.dx, site.harbor.dz});
        }
        return tag;
    }

    private static Site read(CompoundTag tag) {
        int[] h = tag.getIntArray("harbor");
        return new Site(new ChunkPos(tag.getInt("x"), tag.getInt("z")), Scale.byKey(tag.getString("scale")), h.length == 5 ? new Harbor(h[0], h[1], h[2], h[3], h[4]) : null);
    }
}

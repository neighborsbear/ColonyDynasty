package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.platform.Blueprints;
import com.neighborsbear.colonydynasty.platform.Ids;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 땅이 만들어질 때 바닐라 마을이 설 자리에 콜로니 마을을 배치한다.
 * 땅을 만드는 스레드에서 불리므로 월드와 장부를 건드리지 않는다. 장부에는 청크가 다 만들어진 뒤에 올린다.
 */
public final class Settlements {
    /** 구조물의 조각은 시작한 청크에서 8청크 안에 있어야 한다. */
    private static final int REACH = 108;
    /** 집터 안의 높낮이가 이보다 크면 비탈로 본다. */
    private static final int SLOPE = 7;
    /** 건물이 이보다 적으면 더 비탈진 곳에서도 터를 찾는다. */
    private static final int ENOUGH = 4;
    /** 도면 묶음이 아직 준비되지 않았을 때 기다리는 시간(밀리초). */
    private static final long PATIENCE = 20_000;

    private Settlements() {
    }

    /** 이 구조물을 콜로니 마을로 바꿀지. */
    public static boolean replaces(RegistryAccess registries, Structure structure) {
        return ModConfig.lands() && ModConfig.landBuildings() && registries.registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure).is(StructureTags.VILLAGE);
    }

    /** 바닐라 마을 대신 들어갈 콜로니 마을. 지을 수 없으면 바닐라 마을을 그대로 돌려준다. */
    public static StructureStart replace(RegistryAccess registries, StructureStart vanilla, ChunkGenerator generator, RandomState random, long seed, ChunkPos chunk, int references, LevelHeightAccessor heights) {
        MinecraftServer server = server();
        if (server == null || server.overworld() == null) {
            return vanilla;
        }
        try {
            List<StructurePiece> pieces = plan(server.overworld(), generator, random, seed, chunk, heights, null,
                    market(registries, vanilla.getStructure(), chunk.toLong() ^ seed));
            return pieces == null ? vanilla : pieces.isEmpty() ? StructureStart.INVALID_START
                    : new StructureStart(vanilla.getStructure(), chunk, references, new PiecesContainer(pieces));
        } catch (RuntimeException error) {
            // 마을 하나가 잘못되어도 땅은 만들어져야 한다
            ColonyDynasty.LOGGER.error("Could not lay out the settlement at {}", chunk, error);
            return vanilla;
        }
    }

    /** Rural Routes가 바닐라 마을에 넣는 무역소 가운데 이 마을에 어울리는 것. 그 모드가 없으면 null. */
    public static StructurePoolElement market(RegistryAccess registries, Structure village, long seed) {
        ResourceLocation id = registries.registryOrThrow(Registries.STRUCTURE).getKey(village);
        String kind = id == null || !id.getPath().startsWith("village_") ? "plains" : id.getPath().substring("village_".length());
        Registry<StructureTemplatePool> pools = registries.registryOrThrow(Registries.TEMPLATE_POOL);
        StructureTemplatePool pool = pools.get(Ids.of("ruralroutes", "village/" + kind + "/trade_stations"));
        if (pool == null) {
            pool = pools.get(Ids.of("ruralroutes", "village/plains/trade_stations"));
        }
        return pool == null ? null : pool.getRandomTemplate(RandomSource.create(seed));
    }

    /** 무역소를 마을 한가운데와 가까운 빈터에 세운다. 터가 없으면 null. */
    private static StructurePiece post(ServerLevel level, Land land, BoundingBox harbor, Terrain terrain, StructurePoolElement element) {
        StructureTemplateManager templates = level.getStructureManager();
        Rotation rotation = Rotation.values()[(int) Math.floorMod(land.seed >> 7, 4L)];
        BoundingBox box = element.getBoundingBox(templates, BlockPos.ZERO, rotation);
        for (int slope = SLOPE; slope <= 2 * SLOPE; slope += SLOPE) {
            for (int number = 0; number < Villages.SITES; number++) {
                int[] corner = Villages.corner(land, number, box.getXSpan(), box.getZSpan());
                Integer y = free(land, harbor, corner, box.getXSpan(), box.getZSpan()) ? terrain.flat(corner[0], corner[1], box.getXSpan(), box.getZSpan(), slope) : null;
                if (y != null && Math.abs(y - land.y) <= 2 * slope) {
                    BlockPos pos = new BlockPos(corner[0] - box.minX(), y - box.minY(), corner[1] - box.minZ());
                    return new PoolElementStructurePiece(templates, element, pos, element.getGroundLevelDelta(), rotation, box.moved(pos.getX(), pos.getY(), pos.getZ()), LiquidSettings.APPLY_WATERLOGGING);
                }
            }
        }
        return null;
    }

    /** 모험가 길드, 마구간, 환전소를 plaza 옆이나 마을 한가운데와 가까운 빈터에 세운다. 터가 없으면 null이고, 길드라면 그때는 선술집이 겸한다. */
    private static VillageHouse landmark(String kind, ServerLevel level, Land land, BoundingBox harbor, BlockPos plaza, Terrain terrain, int rotation) {
        Villages.Size size = Villages.size(level, land.style, kind, 1, rotation);
        Land.Plot plot = plaza == null ? null : beside(land, harbor, plaza, terrain, kind, size, rotation);
        for (int number = 0; plot == null && number < 2 * Villages.SITES; number++) {
            int slope = number < Villages.SITES ? SLOPE : 2 * SLOPE;
            int[] corner = Villages.corner(land, number % Villages.SITES, size.width(), size.depth());
            Integer y = free(land, harbor, corner, size.width(), size.depth()) ? terrain.flat(corner[0], corner[1], size.width(), size.depth(), slope) : null;
            if (y != null && Math.abs(y - land.y) <= 2 * slope) {
                plot = new Land.Plot(kind, corner[0], y, corner[1], size.width(), size.depth(), rotation);
            }
        }
        if (plot == null) {
            return null;
        }
        plot = GuildHouse.facing(plot, plaza == null ? land.x : plaza.getX(), plaza == null ? land.z : plaza.getZ());
        plot.level = 1;
        if (kind.equals(Stable.KIND)) {
            land.stable = plot;
        } else if (kind.equals(ExchangeHouse.KIND)) {
            land.exchange = plot;
        } else {
            land.guild = plot;
        }
        return new VillageHouse(plot, land.style, size.height());
    }

    /** 규모를 줄여 다시 짜야 한다는 표시. */
    private static final List<StructurePiece> CRAMPED = new ArrayList<>();

    private static boolean free(Land land, BoundingBox harbor, int[] corner, int width, int depth) {
        int x = corner[0];
        int z = corner[1];
        return x >= land.x - REACH && z >= land.z - REACH && x + width <= land.x + REACH && z + depth <= land.z + REACH
                && (harbor == null || !harbor.intersects(x - 2, z - 2, x + width + 2, z + depth + 2))
                && land.built().stream().noneMatch(p -> p.overlaps(x, z, width, depth, 3));
    }

    /**
     * 마을의 조각들. 첫 조각은 VillagePlan이다. 도면이 없으면 null, 건물 세울 땅이 없으면 빈 목록이다.
     *
     * @param scale  null이면 거리에 따라 정한다
     * @param market 함께 세울 무역소. 없으면 null
     */
    public static List<StructurePiece> plan(ServerLevel level, ChunkGenerator generator, RandomState random, long worldSeed, ChunkPos chunk, LevelHeightAccessor heights, Scale scale,
                                            StructurePoolElement market) {
        return plan(level, generator, random, worldSeed, chunk, heights, scale, market, null);
    }

    /** @param kingdom 시작 왕국이면 그 자리, 보통 마을이면 null */
    static List<StructurePiece> plan(ServerLevel level, ChunkGenerator generator, RandomState random, long worldSeed, ChunkPos chunk, LevelHeightAccessor heights, Scale scale,
                                            StructurePoolElement market, Kingdom.Site kingdom) {
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        Terrain terrain = new Terrain(generator, random, heights, new HashMap<>());
        if (scale != null) {
            return plan(level, generator, random, worldSeed, chunk, terrain, scale, market, kingdom, false);
        }
        long seed = worldSeed * 31 + BlockPos.asLong(x >> 4, 0, z >> 4);
        scale = Scale.roll(Lands.safety(level, x, z), ModConfig.safeDistance(), new Random(seed ^ 0x5CA1E));
        List<StructurePiece> pieces = plan(level, generator, random, worldSeed, chunk, terrain, scale, market, kingdom, true);
        while (pieces == CRAMPED) {
            // 산이 가팔라 건물 몇 채밖에 못 서는 곳은 그만큼 작은 마을이다
            scale = Scale.values()[scale.ordinal() - 1];
            pieces = plan(level, generator, random, worldSeed, chunk, terrain, scale, market, kingdom, true);
        }
        return pieces;
    }

    /** @param shrink 터가 규모에 견주어 너무 모자라면 CRAMPED를 돌려줄지 */
    private static List<StructurePiece> plan(ServerLevel level, ChunkGenerator generator, RandomState random, long worldSeed, ChunkPos chunk, Terrain terrain, Scale scale,
                                             StructurePoolElement market, Kingdom.Site kingdom, boolean shrink) {
        BoundingBox harbor = kingdom == null || kingdom.harbor() == null ? null : kingdom.harbor().box();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        Integer middle = terrain.ground(x, z);
        int y = middle != null ? middle : generator.getSeaLevel();
        long seed = worldSeed * 31 + BlockPos.asLong(x >> 4, 0, z >> 4);
        Land land = new Land(new UUID(seed, 0), "", x, z, seed, scale);
        land.settle(0);
        land.start = kingdom != null;
        land.y = y;
        Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), random.sampler());
        land.style = Villages.style(biome.value().getBaseTemperature(), biome.is(BiomeTags.HAS_VILLAGE_DESERT), seed);
        if (!ready(land.style)) {
            ColonyDynasty.LOGGER.warn("The structure pack {} is not available, keeping the vanilla village at {}", land.style, chunk);
            return null;
        }
        List<StructurePiece> houses = new ArrayList<>();
        int slope = SLOPE;
        while (land.plots.size() < land.buildings()) {
            if (land.searched >= Villages.SITES) {
                if (slope > SLOPE || houses.size() >= ENOUGH) {
                    break;
                }
                // 산골이다. 더 비탈진 곳도 터로 쓴다
                slope = 2 * SLOPE;
                land.searched = 0;
            }
            int index = land.plots.size();
            String kind = Villages.kind(index);
            int stage = Villages.limit(kind, land.level(index));
            int rotation = Villages.rotation(land);
            Villages.Size size = Villages.size(level, land.style, kind, stage, rotation);
            if (size == null) {
                land.plots.add(Villages.missing());
                continue;
            }
            // 시작 왕국의 선술집은 배에서 내린 사람들이 모이는 곳이므로 광장 옆에 둔다
            Land.Plot plot = harbor != null && kind.equals("tavern") ? beside(land, harbor, kingdom.harbor().at(-Kingdom.INLAND, 0, 0), terrain, kind, size, rotation)
                    : site(land, harbor, terrain, kind, size, rotation, slope);
            if (plot == null && kind.equals("tavern") && harbor != null) {
                return List.of();
            }
            if (plot != null) {
                plot.level = stage;
                land.plots.add(plot);
                houses.add(new VillageHouse(plot, land.style, size.height()));
            }
            if (kind.equals("tavern") && land.guild == null && Guilds.grand(land)) {
                BlockPos plaza = harbor == null ? null : kingdom.harbor().at(-Kingdom.INLAND, 0, 0);
                VillageHouse guild = landmark(GuildHouse.KIND, level, land, harbor, plaza, terrain, rotation);
                if (guild != null) {
                    houses.add(guild);
                } else if (harbor != null) {
                    return List.of();
                }
            }
        }
        if (shrink && !houses.isEmpty() && scale != Scale.HAMLET && land.plots.stream().filter(p -> !VillagePlan.missing(p)).count() < 0.4 * land.buildings()) {
            return CRAMPED;
        }
        if (!houses.isEmpty() && Exchange.trades(land)) {
            VillageHouse exchange = landmark(ExchangeHouse.KIND, level, land, harbor, null, terrain, Villages.rotation(land));
            if (exchange != null) {
                houses.add(exchange);
            }
        }
        if (!houses.isEmpty() && Horses.trades(land)) {
            // 없어도 되는 건물이라 다른 건물이 모두 선 뒤에 남은 터를 쓴다. 터가 없으면 마을이 깨어난 뒤에 다시 찾는다
            VillageHouse stable = landmark(Stable.KIND, level, land, harbor, null, terrain, Villages.rotation(land));
            if (stable != null) {
                houses.add(stable);
            }
        }
        if (!houses.isEmpty() && harbor == null && Wharf.trades(land)) {
            // 항구는 물가에서만 서므로 건물이 다 선 뒤에 남은 터에서 찾는다. 시작 왕국은 이미 부두가 있다
            wharf(generator, random, land, harbor, terrain, houses);
        }
        ColonyDynasty.LOGGER.debug("Laid out a {} at {}: {}", land.scale, chunk, land.plots.stream().map(p -> p.kind + p.level + "@" + p.x + "," + p.y + "," + p.z + " " + p.width + "x" + p.depth).toList());
        if (!houses.isEmpty()) {
            StructurePiece post = market == null ? null : post(level, land, harbor, terrain, market);
            houses.add(0, new VillagePlan(land, post == null ? null : post.getBoundingBox(), harbor));
            if (harbor != null) {
                houses.add(new VillageHarbor(kingdom.harbor()));
            }
            if (post != null) {
                houses.add(post);
            }
        }
        return houses;
    }

    /** 물가 마을의 항구와 잔교. 조건에 맞지 않거나 자리가 없으면 표시만 남기고 다시 찾지 않는다. */
    private static void wharf(ChunkGenerator generator, RandomState random, Land land, BoundingBox harbor, Terrain terrain, List<StructurePiece> houses) {
        int sea = generator.getSeaLevel();
        if (!Wharf.wanted(land, (x, z) -> generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z), random.sampler()))) {
            land.wharfSearched = Villages.SITES;
            return;
        }
        Land.Plot plot = Wharf.site(land.x, land.z, (x, z) -> {
            Integer ground = terrain.ground(x, z);
            return ground == null ? Wharf.WATER : ground;
        }, p -> !free(land, harbor, new int[]{p.x, p.z}, p.width, p.depth) || Wharf.pierTaken(land, p, sea) || pierHits(houses, harbor, Wharf.tip(p), sea, p.y), sea);
        if (plot == null) {
            land.wharfSearched = Villages.SITES;
            return;
        }
        plot.level = 1;
        land.wharf = plot;
        houses.add(new VillageHouse(plot, land.style, Wharf.HEIGHT));
        houses.add(new WharfPier(WharfPier.at(Wharf.tip(plot), sea, plot.y)));
    }

    /** 잔교 상자가 이미 정한 건물이나 부두와 겹치는지. */
    private static boolean pierHits(List<StructurePiece> houses, BoundingBox harbor, int[] tip, int sea, int top) {
        BoundingBox box = WharfPier.box(WharfPier.at(tip, sea, top));
        return harbor != null && harbor.intersects(box) || houses.stream().anyMatch(h -> h.getBoundingBox().intersects(box));
    }

    private static Land.Plot site(Land land, BoundingBox harbor, Terrain terrain, String kind, Villages.Size size, int rotation, int slope) {
        while (land.searched < Villages.SITES) {
            int[] corner = Villages.corner(land, land.searched++, size.width(), size.depth());
            int x = corner[0];
            int z = corner[1];
            if (!free(land, harbor, corner, size.width(), size.depth())) {
                continue;
            }
            Integer y = terrain.flat(x, z, size.width(), size.depth(), slope);
            if (y != null && Math.abs(y - land.y) <= 2 * slope) {
                return new Land.Plot(kind, x, y, z, size.width(), size.depth(), rotation);
            }
        }
        return null;
    }

    /** 광장에서 가장 가까운 터. 없으면 null. */
    private static Land.Plot beside(Land land, BoundingBox harbor, BlockPos plaza, Terrain terrain, String kind, Villages.Size size, int rotation) {
        for (int slope = SLOPE; slope <= 2 * SLOPE; slope += SLOPE) {
            Land.Plot best = null;
            double near = Double.MAX_VALUE;
            for (int x = plaza.getX() - 60; x <= plaza.getX() + 60; x += 4) {
                for (int z = plaza.getZ() - 60; z <= plaza.getZ() + 60; z += 4) {
                    int[] corner = {x - size.width() / 2, z - size.depth() / 2};
                    double distance = Math.hypot(x - plaza.getX(), z - plaza.getZ());
                    if (distance >= near || !free(land, harbor, corner, size.width(), size.depth())) {
                        continue;
                    }
                    Integer y = terrain.flat(corner[0], corner[1], size.width(), size.depth(), slope);
                    if (y != null && Math.abs(y - land.y) <= 2 * slope) {
                        best = new Land.Plot(kind, corner[0], y, corner[1], size.width(), size.depth(), rotation);
                        near = distance;
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    private static boolean ready(String style) {
        long end = System.currentTimeMillis() + PATIENCE;
        while (!Blueprints.ready(style)) {
            if (System.currentTimeMillis() > end) {
                return false;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return true;
    }

    static Terrain terrain(ServerLevel level) {
        return new Terrain(level.getChunkSource().getGenerator(), level.getChunkSource().randomState(), level, new HashMap<>());
    }

    static MinecraftServer server() {
        return ServerLifecycleHooks.getCurrentServer();
    }

    /** 아직 만들어지지 않은 땅의 높이. 계산이 무거워 4칸마다 한 번만 재고 기억한다. */
    record Terrain(ChunkGenerator generator, RandomState random, LevelHeightAccessor heights, Map<Long, Integer> known) {
        /** 맨 위 땅 블록의 높이. 물이면 null. */
        Integer ground(int x, int z) {
            int gx = x & ~3;
            int gz = z & ~3;
            int y = known.computeIfAbsent(ChunkPos.asLong(gx, gz), key -> {
                int surface = generator.getFirstOccupiedHeight(gx, gz, Heightmap.Types.WORLD_SURFACE_WG, heights, random);
                // 바다와 강은 해수면까지만 찬다. 그보다 높은 땅은 물 밑을 다시 재지 않는다
                return surface < generator.getSeaLevel() && surface > generator.getFirstOccupiedHeight(gx, gz, Heightmap.Types.OCEAN_FLOOR_WG, heights, random)
                        ? Integer.MIN_VALUE : surface;
            });
            return y == Integer.MIN_VALUE ? null : y;
        }

        /** 고른 땅이면 그 높이, 물이거나 비탈이면 null. */
        Integer flat(int x, int z, int width, int depth, int slope) {
            List<Integer> all = new ArrayList<>();
            for (int[] at : new int[][]{{x + width / 2, z + depth / 2}, {x, z}, {x + width, z + depth}, {x + width, z}, {x, z + depth}}) {
                Integer y = ground(at[0], at[1]);
                if (y == null) {
                    return null;
                }
                all.add(y);
            }
            all.sort(null);
            // 집터 둘레는 땅이 함께 고르게 만들어지므로 조금 비탈져도 된다
            return all.get(4) - all.get(0) > slope ? null : all.get(2);
        }
    }
}

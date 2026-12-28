package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Route;
import com.neighborsbear.colonydynasty.core.Voyage;
import com.neighborsbear.colonydynasty.core.Wanderer;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * 길 위의 상단과 원정대. 어디쯤 있는지는 떠난 시각에서 계산하고, 플레이어가 가까이 있을 때만 모습을 보인다.
 * 보이는 것은 모습뿐이라, 사라지거나 막혀도 결과는 달라지지 않는다.
 */
public final class Travelers {
    static final int INTERVAL = 20;
    /** 이보다 가까운 플레이어가 있으면 나타난다. */
    private static final double SIGHT = 64;
    private static final double GONE = 88;
    /** 한 틱에 걷는 칸 수. */
    private static final double PACE = Wanderers.PACE;
    /** 있어야 할 곳에서 이만큼 벗어나면 옮겨 준다. */
    private static final double STRAY = 14;

    private static final Map<UUID, Party> OUT = new HashMap<>();
    private static final Map<UUID, Double> HEADINGS = new HashMap<>();

    private Travelers() {
    }

    /** 지금 나와 있는 한 무리. ship이 있으면 물 위에 있다. */
    private static final class Party {
        Townsman lead;
        final List<Mob> pack = new ArrayList<>();
        TradeShip ship;

        boolean gone() {
            return lead == null || lead.isRemoved() || ship != null && ship.isRemoved();
        }

        void discard() {
            pack.forEach(Entity::discard);
            if (lead != null) {
                lead.discard();
            }
            if (ship != null) {
                ship.discard();
            }
        }
    }

    static void clear() {
        OUT.clear();
        HEADINGS.clear();
    }

    /** INTERVAL마다 부른다. */
    static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        Set<UUID> seen = new HashSet<>();
        if (ModConfig.travelers()) {
            data.routes.forEach(route -> caravan(server, data, route, seen));
            data.voyages.forEach(voyage -> voyage(server, voyage, seen));
            data.wanderers.forEach(wanderer -> wanderer(server, data, wanderer, seen));
        }
        OUT.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().discard();
            return true;
        });
        HEADINGS.keySet().removeIf(id -> data.voyages.stream().noneMatch(v -> v.id().equals(id)));
    }

    private static void caravan(MinecraftServer server, WorldData data, Route route, Set<UUID> seen) {
        IColony home = Citizens.byKey(route.home);
        ServerLevel level = home == null ? null : DynastyService.level(home);
        if (level == null || level.players().isEmpty()) {
            return;
        }
        List<double[]> points = new ArrayList<>();
        points.add(new double[]{home.getCenter().getX(), home.getCenter().getZ()});
        String last = "?";
        for (UUID stop : route.stops) {
            Land land = data.lands.get(stop);
            if (land != null) {
                points.add(new double[]{land.x, land.z});
                last = land.name;
            }
        }
        double length = Trade.length(data, route);
        double total = Route.days(length) * (double) Life.DAY;
        double elapsed = server.overworld().getGameTime() - (route.due * (double) Life.DAY - total);
        if (elapsed <= 0 || elapsed >= total) {
            return;
        }
        // 3초 앞을 바라보고 걷는다
        double[] at = Route.along(points, Route.out(elapsed, total, length, PACE));
        double[] ahead = Route.along(points, Route.out(elapsed + 3 * INTERVAL, total, length, PACE));
        Component words = Component.translatable("say.colonydynasty.caravan_" + (elapsed * 2 < total ? "out" : "back"), last, home.getName());
        show(level, route.id, route.id, Folk.TRADER, words, Math.min(3, route.stops.size()), at, ahead, seen);
    }

    /** 다음 마을로 걸어가는 모험가. */
    private static void wanderer(MinecraftServer server, WorldData data, Wanderer wanderer, Set<UUID> seen) {
        long now = server.overworld().getGameTime();
        Land from = data.lands.get(wanderer.from);
        Land to = data.lands.get(wanderer.to);
        if (!wanderer.walks(now) || from == null || to == null) {
            return;
        }
        double length = wanderer.arrive - wanderer.depart;
        double[] at = between(from, to, (now - wanderer.depart) / length);
        double[] ahead = between(from, to, Math.min(1, (now + 3 * INTERVAL - wanderer.depart) / length));
        UUID id = Wanderers.id(server, wanderer);
        Component words = Component.translatable("say.colonydynasty.adventurer_road", Wanderers.nameOf(server, id), to.name);
        show(server.overworld(), id, id, Folk.ADVENTURER, words, 0, at, ahead, seen);
        Party party = OUT.get(id);
        if (party != null && party.lead != null) {
            party.lead.setCustomName(Wanderers.title(server, id));
        }
    }

    private static double[] between(Land from, Land to, double share) {
        return new double[]{from.x + (to.x - from.x) * share, from.z + (to.z - from.z) * share};
    }

    private static void voyage(MinecraftServer server, Voyage voyage, Set<UUID> seen) {
        IColony home = Citizens.byKey(voyage.colony());
        ServerLevel level = home == null ? null : DynastyService.level(home);
        Person person = voyage.people().isEmpty() ? null : DynastyData.get(server).state.person(voyage.people().get(0));
        if (level == null || person == null || voyage.kind() == Voyage.Kind.FOSTER) {
            return;
        }
        long now = server.overworld().getGameTime();
        double far = PACE * Math.min(now - voyage.start(), voyage.end() - now);
        double x = home.getCenter().getX();
        double z = home.getCenter().getZ();
        if (far <= 0 || !near(level, x, z, far + GONE)) {
            return;
        }
        double heading = HEADINGS.computeIfAbsent(voyage.id(), id -> heading(level, home.getCenter(), voyage));
        double next = Math.max(0, far + (now - voyage.start() < voyage.end() - now ? 3 : -3) * PACE * INTERVAL);
        double[] at = {x + Math.cos(heading) * far, z + Math.sin(heading) * far};
        double[] ahead = {x + Math.cos(heading) * next, z + Math.sin(heading) * next};
        Component words = Component.translatable("say.colonydynasty.voyager_" + (next > far ? "out" : "back"), home.getName());
        show(level, voyage.id(), person.id, Folk.CARTOGRAPHER, words, voyage.kind() == Voyage.Kind.TREK ? 1 : 0, at, ahead, seen);
    }

    /** 떠난 방향. 항해는 가까운 물 쪽으로 간다. 불러오지 않은 청크는 보지 않는다. */
    private static double heading(ServerLevel level, BlockPos center, Voyage voyage) {
        double start = new Random(voyage.seed()).nextDouble() * Math.PI * 2;
        double best = start;
        int most = 0;
        for (int i = 0; i < 16 && voyage.kind() == Voyage.Kind.SAIL; i++) {
            double angle = start + i * Math.PI / 8;
            int water = 0;
            for (int distance = 24; distance <= 120; distance += 12) {
                int x = center.getX() + (int) (Math.cos(angle) * distance);
                int z = center.getZ() + (int) (Math.sin(angle) * distance);
                // 정착지에서 가까운 물일수록 좋은 항구다
                water += level.hasChunk(x >> 4, z >> 4) && water(level, x, z) != null ? 132 - distance : 0;
            }
            if (water > most) {
                most = water;
                best = angle;
            }
        }
        return best;
    }

    private static boolean near(ServerLevel level, double x, double z, double range) {
        return level.players().stream().anyMatch(p -> square(p.getX() - x, p.getZ() - z) < range * range);
    }

    private static double square(double dx, double dz) {
        return dx * dx + dz * dz;
    }

    /** 맨 위가 물이면 배가 뜰 자리. */
    private static BlockPos water(ServerLevel level, int x, int z) {
        BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        return level.getFluidState(top).is(FluidTags.WATER) ? top.above() : null;
    }

    private static void show(ServerLevel level, UUID id, UUID guise, Folk job, Component words, int pack, double[] at, double[] ahead, Set<UUID> seen) {
        Party party = OUT.get(id);
        if (!near(level, at[0], at[1], party == null ? SIGHT : GONE)) {
            return;
        }
        int x = (int) Math.floor(at[0]);
        int z = (int) Math.floor(at[1]);
        if (!level.isPositionEntityTicking(new BlockPos(x, 0, z))) {
            return;
        }
        BlockPos sea = water(level, x, z);
        BlockPos spot = sea != null ? sea : land(level, x, z);
        if (party != null && (party.gone() || party.lead.level() != level || spot != null && (party.ship != null) != (sea != null))) {
            party.discard();
            OUT.remove(id);
            party = null;
        }
        if (party == null) {
            if (spot == null) {
                return;
            }
            party = appear(level, guise, job, spot, sea != null, pack);
            if (party == null) {
                return;
            }
            OUT.put(id, party);
        }
        seen.add(id);
        party.lead.words = words;
        Entity body = party.ship != null ? party.ship : party.lead;
        if (spot != null && square(body.getX() - at[0], body.getZ() - at[1]) > STRAY * STRAY) {
            body.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        }
        if (party.ship != null) {
            party.ship.sail(ahead[0], ahead[1], Math.min(0.25, Math.hypot(ahead[0] - body.getX(), ahead[1] - body.getZ()) / (3 * INTERVAL)));
            return;
        }
        BlockPos goal = land(level, (int) Math.floor(ahead[0]), (int) Math.floor(ahead[1]));
        if (goal != null) {
            party.lead.getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 0.6);
        }
        for (Mob beast : party.pack) {
            if (beast.distanceToSqr(party.lead) > 64) {
                beast.moveTo(party.lead.getX(), party.lead.getY(), party.lead.getZ());
            }
            if (!beast.isLeashed()) {
                beast.setLeashedTo(party.lead, true);
            }
        }
    }

    /** 설 수 있는 자리. 나무나 건물이 막고 있으면 그 둘레에서 찾는다. */
    private static BlockPos land(ServerLevel level, int x, int z) {
        for (int[] move : new int[][]{{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}, {4, 4}, {-4, 4}, {4, -4}, {-4, -4}}) {
            BlockPos pos = Villages.open(level, x + move[0], z + move[1]);
            if (pos != null) {
                return pos;
            }
        }
        return null;
    }

    private static Party appear(ServerLevel level, UUID guise, Folk job, BlockPos pos, boolean sea, int pack) {
        Party party = new Party();
        party.lead = ModEntities.TOWNSMAN.get().create(level);
        if (party.lead == null) {
            return null;
        }
        party.lead.travel(guise, job, Component.empty());
        enter(level, party.lead, pos, 0);
        if (sea) {
            party.ship = ModEntities.TRADE_SHIP.get().create(level);
            party.ship.setVariant(Boat.Type.DARK_OAK);
            enter(level, party.ship, pos, 0);
            party.lead.startRiding(party.ship, true);
            return party;
        }
        for (int i = 0; i < pack; i++) {
            PackLlama llama = ModEntities.PACK_LLAMA.get().create(level);
            llama.setChest(true);
            llama.setVariant(Llama.Variant.values()[Math.floorMod(guise.hashCode() + i, Llama.Variant.values().length)]);
            enter(level, llama, pos, i + 1);
            llama.setLeashedTo(party.lead, true);
            party.pack.add(llama);
        }
        return party;
    }

    private static void enter(ServerLevel level, Entity entity, BlockPos pos, int behind) {
        entity.moveTo(pos.getX() + 0.5 + behind * 0.4, pos.getY(), pos.getZ() + 0.5 + behind * 0.4, 0, 0);
        entity.setInvulnerable(true);
        level.addFreshEntity(entity);
    }
}

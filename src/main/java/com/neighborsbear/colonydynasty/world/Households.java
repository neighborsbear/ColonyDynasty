package com.neighborsbear.colonydynasty.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.core.Kin;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Lines;
import com.neighborsbear.colonydynasty.core.Lodger;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Spot;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;

/** 정착지 없이 이웃에서 사는 사람들. 배우자, 자녀, 플레이어가 정한 집에서 함께 산다. */
public final class Households {
    /** 집에 사는 사람이 머무는 범위. */
    private static final int HOME_RANGE = 10;
    /** 기다리는 사람이 머무는 범위. */
    private static final int WAIT_RANGE = 2;
    /** 따라다니는 사람이 플레이어에게서 이만큼 떨어지면 걸어서 따라간다. */
    private static final double NEAR = 4;
    /** 따라다니는 사람이 이만큼 멀어지면 곁으로 옮긴다. */
    private static final double TELEPORT = 24;
    /** 그 밖의 사람이 이만큼 멀어지면 없앤다. 다음에 자리에 다시 나타난다. */
    private static final double FAR = 48;
    /** 집을 정할 때 침대가 있어야 하는 거리. */
    private static final int BED_RANGE = 8;
    /** 자리를 찾을 때 한 방향으로 보는 칸 수. */
    private static final int SEARCH = 4;
    private static final Random RANDOM = new Random();
    /** 지금 세계에 나와 있는 사람의 몸. 사람마다 하나다. */
    private static final Map<UUID, Townsman> LIVE = new HashMap<>();

    private Households() {
    }

    static void clear() {
        LIVE.clear();
    }

    static String dimension(ServerLevel level) {
        return level.dimension().location().toString();
    }

    static Spot here(ServerPlayer player) {
        return new Spot(dimension(player.serverLevel()), player.blockPosition());
    }

    static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    static Folk folk(String key) {
        for (Folk job : Folk.values()) {
            if (job.key().equals(key)) {
                return job;
            }
        }
        return Folk.FARMER;
    }

    /** 이웃 사람이 정착지 없이 플레이어와 혼인한다. 살던 자리를 비우고, 그 자리에 같은 사람의 몸으로 남는다. */
    public static void wed(ServerPlayer player, Land land, Townsman townsman, Person person) {
        MinecraftServer server = player.server;
        Spot origin = new Spot(dimension((ServerLevel) townsman.level()), townsman.blockPosition());
        if (townsman.guise != null) {
            Wanderers.settle(server, townsman.guise);
        } else {
            Lands.vacate(server, land, townsman.slot, false);
            land.people = Math.max(1, land.people - 1);
        }
        person.colony = null;
        Lodger lodger = new Lodger(person.id, land.id, player.getUUID(), origin, origin, townsman.job.key());
        WorldData world = WorldData.get(server);
        world.lodgers.put(person.id, lodger);
        world.setDirty();
        townsman.discard();
        appear(server, lodger, person, (ServerLevel) townsman.level(), townsman.blockPosition());
    }

    /** 사람의 몸을 세운다. 자리가 맞지 않으면 나중에 다시 나타난다. */
    private static void appear(MinecraftServer server, Lodger lodger, Person person, ServerLevel level, BlockPos near) {
        BlockPos pos = ground(level, near);
        if (pos == null) {
            return;
        }
        Townsman live = ModEntities.TOWNSMAN.get().create(level);
        if (live == null) {
            return;
        }
        live.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        live.live(lodger.land, person.id, folk(lodger.job));
        live.setChild(!person.adult);
        live.setCustomName(Component.literal(person.name));
        level.addFreshEntity(live);
        LIVE.put(person.id, live);
    }

    /** 가까운 곳에서 두 칸이 비어 있고 발 밑이 단단한 자리. 가로 2칸, 세로 1칸을 먼저 보고, 없으면 가로 4칸까지 넓힌다. 같은 높이를 먼저 쓴다. */
    static BlockPos ground(ServerLevel level, BlockPos near) {
        for (int[] pass : PASSES) {
            List<BlockPos> spots = new ArrayList<>();
            for (int dx = -pass[0]; dx <= pass[0]; dx++) {
                for (int dz = -pass[0]; dz <= pass[0]; dz++) {
                    for (int dy = -pass[1]; dy <= 1; dy++) {
                        spots.add(near.offset(dx, dy, dz));
                    }
                }
            }
            spots.sort(Comparator.comparingInt(pos -> distance(near, pos)));
            for (BlockPos pos : spots) {
                if (fits(level, pos)) {
                    return pos;
                }
            }
        }
        return null;
    }

    /** 가로 거리가 같으면 높이 차이가 작은 쪽이 먼저다. */
    private static int distance(BlockPos near, BlockPos pos) {
        int dx = pos.getX() - near.getX();
        int dz = pos.getZ() - near.getZ();
        return (dx * dx + dz * dz) * 4 + Math.abs(pos.getY() - near.getY());
    }

    private static boolean fits(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !clear(level, pos) || !clear(level, pos.above())) {
            return false;
        }
        BlockPos floor = pos.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP) && level.getFluidState(pos).isEmpty();
    }

    /** 가로 2칸 세로 1칸, 다음은 가로 4칸 세로 2칸. */
    private static final int[][] PASSES = {{2, 1}, {SEARCH, 2}};

    private static boolean clear(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
    }

    /** 사람이 있을 자리. 따라다니면 플레이어 곁, 기다리면 기다리는 자리, 아니면 집이다. */
    private static Spot anchor(Lodger lodger, ServerPlayer keeper) {
        if (lodger.mode == Lodger.FOLLOW && keeper != null) {
            return here(keeper);
        }
        if (lodger.mode == Lodger.WAIT && lodger.wait != null) {
            return lodger.wait;
        }
        return lodger.home;
    }

    /** PlayerService.tick마다 부른다. 나와 있어야 할 사람은 나타나게 하고, 자리를 벗어난 사람은 조정한다. */
    public static void tick(MinecraftServer server) {
        WorldData world = WorldData.get(server);
        DynastyData data = DynastyData.get(server);
        for (Lodger lodger : List.copyOf(world.lodgers.values())) {
            Person person = data.state.person(lodger.person);
            if (person == null || !person.alive || person.player) {
                remove(server, lodger.person);
                continue;
            }
            ServerPlayer keeper = lodger.keeper == null ? null : server.getPlayerList().getPlayer(lodger.keeper);
            Spot spot = anchor(lodger, keeper);
            ServerLevel level = level(server, spot.dimension());
            Townsman live = LIVE.get(person.id);
            if (live != null && (!live.isAlive() || level == null || live.level() != level)) {
                live.discard();
                LIVE.remove(person.id);
                live = null;
            }
            if (live == null) {
                if (level != null && near(server, level, spot.pos())) {
                    appear(server, lodger, person, level, spot.pos());
                }
                continue;
            }
            live.setChild(!person.adult);
            if (lodger.mode == Lodger.FOLLOW && keeper != null) {
                // 걷기와 순간 이동은 follow가 맡는다
                continue;
            }
            if (live.distanceToSqr(spot.pos().getX() + 0.5, spot.pos().getY(), spot.pos().getZ() + 0.5) > FAR * FAR) {
                live.discard();
                LIVE.remove(person.id);
                continue;
            }
            live.settleAt(spot.pos(), lodger.mode == Lodger.WAIT ? WAIT_RANGE : HOME_RANGE);
        }
    }

    /** 10틱마다 부른다. 따라다니는 사람은 플레이어를 따라 걷고, 너무 멀면 곁으로 옮긴다. */
    public static void follow(MinecraftServer server) {
        for (Lodger lodger : List.copyOf(WorldData.get(server).lodgers.values())) {
            ServerPlayer keeper = lodger.keeper == null ? null : server.getPlayerList().getPlayer(lodger.keeper);
            Townsman live = LIVE.get(lodger.person);
            if (lodger.mode != Lodger.FOLLOW || keeper == null || live == null) {
                continue;
            }
            live.clearRestriction();
            double far = live.distanceToSqr(keeper);
            if (far > TELEPORT * TELEPORT) {
                teleport(live, keeper);
            } else if (far > NEAR * NEAR) {
                live.getNavigation().moveTo(keeper, 1.0);
            }
        }
    }

    /** 이 사람이 다음 대가 되면 정착지 없는 기록과 몸을 치우고, 플레이어를 그 몸이 있던 자리로 옮긴다. */
    static void takeOver(ServerPlayer player, Person heir) {
        MinecraftServer server = player.server;
        Lodger lodger = WorldData.get(server).lodgers.get(heir.id);
        if (lodger == null) {
            return;
        }
        Townsman live = LIVE.get(heir.id);
        ServerLevel level = live != null ? (ServerLevel) live.level() : level(server, lodger.home.dimension());
        BlockPos pos = live != null ? live.blockPosition() : lodger.home.pos();
        remove(server, heir.id);
        if (level != null && level.hasChunkAt(pos)) {
            player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0);
        }
    }

    /** 플레이어 곁의 빈자리로 옮긴다. 플레이어가 날거나 물에 있거나 탈것에 있으면 옮기지 않는다. */
    private static void teleport(Townsman live, ServerPlayer keeper) {
        if (keeper.isPassenger() || keeper.isInWater() || keeper.isFallFlying()) {
            return;
        }
        BlockPos pos = ground(keeper.serverLevel(), keeper.blockPosition());
        if (pos != null) {
            live.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        }
    }

    /** 플레이어 가까이에 있을 때만 사람을 나타나게 한다. */
    private static boolean near(MinecraftServer server, ServerLevel level, BlockPos pos) {
        return server.getPlayerList().getPlayers().stream().anyMatch(p -> p.level() == level && p.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) < 64 * 64);
    }

    /** 세계에서 이 사람을 치운다. 몸도 같이 없앤다. */
    static void remove(MinecraftServer server, UUID person) {
        WorldData.get(server).lodgers.remove(person);
        WorldData.get(server).setDirty();
        Townsman live = LIVE.remove(person);
        if (live != null) {
            live.discard();
        }
    }

    /** 몸이 죽었다. 사람도 죽은 것으로 적고 곁의 플레이어에게 알린다. */
    static void onDeath(Townsman townsman, MinecraftServer server) {
        if (townsman.guise == null) {
            return;
        }
        Lodger lodger = WorldData.get(server).lodgers.get(townsman.guise);
        DynastyData data = DynastyData.get(server);
        Person person = data.state.person(townsman.guise);
        LIVE.remove(townsman.guise);
        if (lodger == null) {
            return;
        }
        WorldData.get(server).lodgers.remove(townsman.guise);
        WorldData.get(server).setDirty();
        if (person != null) {
            data.state.die(person, ModConfig.rules());
            data.setDirty();
            notify(server, lodger, Component.translatable("message.colonydynasty.lodger_died", person.name));
        }
    }

    private static void notify(MinecraftServer server, Lodger lodger, Component text) {
        ServerPlayer keeper = lodger.keeper == null ? null : server.getPlayerList().getPlayer(lodger.keeper);
        if (keeper != null) {
            keeper.sendSystemMessage(text);
        }
    }

    /** 하루에 한 번. 어른은 시민과 같은 규칙으로 나이를 먹고, 수명이 다하면 죽는다. */
    static void newDay(MinecraftServer server) {
        DynastyData data = DynastyData.get(server);
        if (ModConfig.citizenDays() <= 0) {
            return;
        }
        for (Lodger lodger : List.copyOf(WorldData.get(server).lodgers.values())) {
            Person person = data.state.person(lodger.person);
            if (person == null || !person.adult) {
                continue;
            }
            person.age += Life.DAY;
            if (Life.over(person, ModConfig.citizenDays(), ModConfig.lifeSpread())) {
                notify(server, lodger, Component.translatable("message.colonydynasty.lodger_old_age", person.name));
                remove(server, person.id);
                data.state.die(person, ModConfig.rules());
            }
            data.setDirty();
        }
    }

    // ---- 대화 ----

    /** 이 사람과 플레이어가 가족인가. 배우자, 부모와 자식, 함께 사는 플레이어다. */
    private static boolean kin(DynastyData data, Person me, Person other, Lodger lodger, ServerPlayer player) {
        return player.getUUID().equals(lodger.keeper) || me.spouses.contains(other.id) || other.id.equals(me.partner) || data.state.direct(me, other);
    }

    /** 대화창에 보이는 버튼. 집을 옮기는 버튼은 이미 그 집이면 보이지 않는다. */
    public static List<Act> acts(ServerPlayer player, Lodger lodger) {
        List<Act> acts = new ArrayList<>();
        DynastyData data = DynastyData.get(player.server);
        Person me = SocialService.personOf(data, player);
        Person other = data.state.person(lodger.person);
        if (other == null) {
            return acts;
        }
        Bond bond = SocialService.bond(data, me, other);
        boolean kin = kin(data, me, other, lodger, player);
        bond.today(Stories.day(player.server));
        for (Deed deed : List.of(Deed.CHAT, Deed.JOKE, Deed.STORY, Deed.PRAISE, Deed.HUG)) {
            acts.add(Act.of(deed.key(), null));
        }
        // 선물은 시민과 같은 규칙이다
        acts.add(Act.of(Deed.GIFT.key(), bond.gifted ? Act.why("gifted") : player.getMainHandItem().isEmpty() ? Act.why("empty_hand") : null));
        boolean minor = !me.adult || !other.adult;
        boolean married = other.id.equals(me.partner) || me.spouses.contains(other.id);
        boolean direct = data.state.direct(me, other);
        boolean tired = bond.tired(other.personality());
        if (!minor && !kin) {
            acts.add(Act.of(Deed.FLIRT.key(), bond.opinion >= Bond.FLIRT ? null : Act.why("opinion", Bond.FLIRT)));
            double kinship = data.state.closeness(me, other);
            int wanted = (other.id.equals(me.betrothed) ? Bond.ENGAGE : Bond.PROPOSE) + Kin.aversion(kinship, ModConfig.kinAversion());
            Person theirs = data.state.person(other.partner);
            acts.add(Act.of(Deed.PROPOSE.key(), theirs != null && theirs.alive ? Act.why("they_married")
                    : bond.opinion < wanted ? Act.why(kinship > 0 ? "opinion_kin" : "opinion", wanted) : SocialService.contract(player).isEmpty() ? Act.why("contract") : null));
        }
        // 키스와 아이 갖기는 SocialService와 같은 조건이다. 직계는 안 되고, 혼인한 어른끼리만 된다
        if (!minor && !direct && married) {
            acts.add(Act.of(Deed.KISS.key(), tired ? Act.why("tired") : bond.opinion < Bond.FLIRT ? Act.why("opinion", Bond.FLIRT) : null));
        }
        if (!minor && married && me.female != other.female) {
            Component block = SocialService.childBlock(data, player, me, other);
            acts.add(Act.of(Deed.CHILD.key(), block));
        }
        if (kin) {
            if (lodger.mode != Lodger.FOLLOW) {
                acts.add(Act.of(Deed.FOLLOW.key(), null));
            }
            if (lodger.mode != Lodger.WAIT) {
                acts.add(Act.of(Deed.STAY.key(), null));
            }
            if (lodger.mode != Lodger.HOME) {
                acts.add(Act.of(Deed.RELEASE.key(), null));
            }
            if (player.getUUID().equals(lodger.keeper)) {
                Spot hearth = WorldData.get(player.server).hearths.get(player.getUUID());
                if (hearth == null || !hearth.equals(lodger.home)) {
                    acts.add(Act.of("move_in", hearth == null ? Act.why("no_hearth") : null));
                }
            }
            // 정착지가 있을 때만 데려갈 수 있다
            IColony colony = Residents.colony(player);
            if (colony != null) {
                acts.add(Act.of("recruit", Residents.room(colony)));
            }
            if (married) {
                acts.add(Act.of(Deed.DIVORCE.key(), null));
            }
        }
        return acts;
    }

    /** 침대가 가까이 있는가. 집을 정하는 조건이다. */
    private static boolean nearBed(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos center = player.blockPosition();
        return BlockPos.betweenClosedStream(center.offset(-BED_RANGE, -BED_RANGE, -BED_RANGE), center.offset(BED_RANGE, BED_RANGE, BED_RANGE))
                .anyMatch(pos -> level.getBlockState(pos).is(BlockTags.BEDS));
    }

    /** 이곳을 우리 집으로 하는 버튼. 침대가 없으면 이유가 붙는다. */
    static Act hearthAct(ServerPlayer player) {
        return Act.of("home_here", nearBed(player) ? null : Act.why("no_bed"));
    }

    /** 집을 정한다. 지금 선 자리가 집이 된다. */
    static Component hearth(ServerPlayer player) {
        if (!nearBed(player)) {
            return Act.why("no_bed");
        }
        WorldData world = WorldData.get(player.server);
        Spot spot = here(player);
        world.hearths.put(player.getUUID(), spot);
        world.setDirty();
        return Component.translatable("text.colonydynasty.hearth_line", spot.pos().getX(), spot.pos().getY(), spot.pos().getZ());
    }

    /** 대화창에서 한 일. 그 사람의 대답을 돌려준다. 할 일이 없으면 null이다. */
    public static Component act(ServerPlayer player, Land land, Townsman townsman, Lodger lodger, String act) {
        // 화면에 없는 행동이나 이유가 있는 행동은 받지 않는다
        if (acts(player, lodger).stream().noneMatch(a -> a.key().equals(act) && a.why() == null)) {
            return null;
        }
        MinecraftServer server = player.server;
        DynastyData data = DynastyData.get(server);
        WorldData world = WorldData.get(server);
        Person me = SocialService.personOf(data, player);
        Person other = data.state.person(lodger.person);
        if (other == null) {
            return null;
        }
        Bond bond = SocialService.bond(data, me, other);
        data.setDirty();
        switch (act) {
            case "move_in" -> {
                Spot hearth = world.hearths.get(player.getUUID());
                if (hearth == null) {
                    return Act.why("no_hearth");
                }
                lodger.home = hearth;
                lodger.mode = Lodger.HOME;
                lodger.wait = null;
                for (Person child : data.state.childrenOf(other.id)) {
                    Lodger kid = world.lodgers.get(child.id);
                    if (kid != null && !child.adult) {
                        kid.home = hearth;
                    }
                }
                world.setDirty();
                return SocialService.say("move_in.yes", RANDOM, 0);
            }
            case "follow" -> {
                lodger.mode = Lodger.FOLLOW;
                lodger.keeper = player.getUUID();
                world.setDirty();
                return SocialService.say("follow", RANDOM, 0);
            }
            case "stay" -> {
                Townsman live = LIVE.get(other.id);
                lodger.wait = live == null ? lodger.home : new Spot(dimension((ServerLevel) live.level()), live.blockPosition());
                lodger.mode = Lodger.WAIT;
                world.setDirty();
                return SocialService.say("stay", RANDOM, 0);
            }
            case "release" -> {
                lodger.mode = Lodger.HOME;
                lodger.wait = null;
                world.setDirty();
                return SocialService.say("release", RANDOM, 0);
            }
            case "recruit" -> {
                IColony colony = Residents.colony(player);
                if (colony == null) {
                    return Act.why("no_colony");
                }
                Component full = Residents.room(colony);
                if (full != null) {
                    return full;
                }
                Residents.settle(server, colony, other);
                remove(server, other.id);
                if (townsman != null) {
                    townsman.discard();
                }
                // 자리가 남는 만큼 두 사람의 정착지 없는 아이도 함께 간다
                for (Person child : kinChildren(data, world, me, other)) {
                    if (Residents.room(colony) != null) {
                        break;
                    }
                    Residents.settle(server, colony, child);
                    remove(server, child.id);
                }
                return SocialService.say("recruit", RANDOM, 0);
            }
            case "divorce" -> {
                SocialService.divorce(data, me, other, bond);
                lodger.home = lodger.origin;
                lodger.mode = Lodger.HOME;
                lodger.keeper = null;
                lodger.wait = null;
                world.setDirty();
                return SocialService.say(Deed.DIVORCE.key(), RANDOM, -60);
            }
            case "propose" -> {
                SocialService.contract(player).shrink(1);
                bond.change(20, "deed.colonydynasty.propose");
                SocialService.jilt(data, me, other);
                SocialService.wed(data, me, other);
                lodger.keeper = player.getUUID();
                world.setDirty();
                player.sendSystemMessage(Component.translatable("message.colonydynasty.married", me.name, other.name));
                return SocialService.say("propose", RANDOM, 20);
            }
            case "gift" -> {
                SocialService.Gifted gift = SocialService.gift(player, data, other, bond, other.personality());
                if (gift.avoids() != null) {
                    return SocialService.say("diet_" + gift.avoids().key(), RANDOM, gift.change());
                }
                return SocialService.say(gift.change() > 4 ? "gift.good" : "gift.bad", RANDOM, gift.change());
            }
            case "child" -> {
                data.pregnancies.add(new DynastyData.Pregnancy(me.id, other.id, SocialService.now(server) + ModConfig.pregnancyDays() * Life.DAY));
                data.setDirty();
                return SocialService.say(Deed.CHILD.key(), RANDOM, 0);
            }
            default -> {
                Deed deed = Deed.byKey(act);
                if (deed == null) {
                    return null;
                }
                int change = bond.talk(deed, other.personality(), 6, RANDOM);
                return SocialService.say(act + (change > 0 ? ".good" : ".bad"), Lines.Speaker.CITIZEN, RANDOM, change);
            }
        }
    }

    /** 두 사람의 정착지 없는 어린 자녀. */
    private static List<Person> kinChildren(DynastyData data, WorldData world, Person me, Person other) {
        List<Person> kids = new ArrayList<>();
        for (Person parent : List.of(me, other)) {
            for (Person child : data.state.childrenOf(parent.id)) {
                if (!child.adult && world.lodgers.containsKey(child.id) && !kids.contains(child)) {
                    kids.add(child);
                }
            }
        }
        return kids;
    }

    /** 이 사람이 정착지 없이 사는 사람이면 그 기록. 아니면 null. */
    static Lodger lodgerOf(MinecraftServer server, UUID person) {
        return WorldData.get(server).lodgers.get(person);
    }
}

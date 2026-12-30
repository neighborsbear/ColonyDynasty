package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.compat.Photos;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.Secret;
import com.neighborsbear.colonydynasty.core.Wanderer;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** 비밀 의뢰. 알림도 목록도 없고, 거절하거나 잊어도 손해가 없다. */
public final class Secrets {
    private static final double ALONE = 24;
    private static final double GUARD_SIGHT = 32;
    private static final int REACH = 5000;
    private static final Random RANDOM = new Random();

    private Secrets() {
    }

    public static Secret of(MinecraftServer server, UUID player) {
        return WorldData.get(server).secrets.computeIfAbsent(player, id -> new Secret());
    }

    private static Secret.Quest quest(ServerPlayer player) {
        Secret secret = WorldData.get(player.server).secrets.get(player.getUUID());
        return secret == null || !ModConfig.secrets() ? null : secret.quest;
    }

    /** 이웃이 정착지가 되어 장부에서 빠졌다. 그곳과 얽힌 의뢰를 바로 정리한다. */
    static void turned(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Secret secret = of(server, player.getUUID());
            if (secret.quest != null) {
                keep(player, secret);
            }
        }
    }

    private static long today(MinecraftServer server) {
        return Stories.day(server);
    }

    // ---- 나타나고 사라지기 ----

    /** PlayerService.INTERVAL마다 부른다. */
    public static void tick(MinecraftServer server) {
        WorldData data = WorldData.get(server);
        long today = today(server);
        data.hiding.values().removeIf(until -> until <= today);
        data.secrets.values().forEach(secret -> List.copyOf(secret.later).stream().filter(l -> l.day() <= today).forEach(l -> {
            secret.later.remove(l);
            result(server, l);
            data.setDirty();
        }));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Secret secret = of(server, player.getUUID());
            Land here = Lands.at(data, player.serverLevel(), player.blockPosition(), Lands.RADIUS);
            if (here != null && !player.isSpectator() && secret.met.putIfAbsent(here.id, today) == null) {
                data.setDirty();
            }
            if (secret.quest == null) {
                if (here != null && ModConfig.secrets() && !player.isSpectator() && ready(player, secret, here)) {
                    offer(player, secret, here);
                }
            } else {
                keep(player, secret);
            }
        }
    }

    private static boolean ready(ServerPlayer player, Secret secret, Land here) {
        long today = today(player.server);
        Relation relation = here.relation(player.getUUID());
        return player.level().isNight() && today >= secret.next && secret.met.getOrDefault(here.id, today) < today
                && !here.ruined && !safe(here) && here.scale != Scale.HAMLET && !relation.hostile()
                && (Guilds.renown(player).ordinal() >= 2 || relation.helped > 3)
                && player.level().players().stream().noneMatch(p -> p != player && !p.isSpectator() && p.distanceTo(player) < ALONE)
                && Secret.tonight(player.getUUID(), today, player.level().isRaining());
    }

    /** 보호가 켜진 시작 왕국인지. */
    private static boolean safe(Land land) {
        return land.start && ModConfig.startProtection();
    }

    /** 오늘 밤의 의뢰를 만든다. 마땅한 사람이나 자리가 없으면 아무 일도 없다. */
    private static void offer(ServerPlayer player, Secret secret, Land here) {
        long today = today(player.server);
        Random random = Secret.roll(player.getUUID(), today, 3);
        boolean grave = ModConfig.secretKillings() && secret.grave(player.getUUID(), today) && wanderer(player.server, secret.contact) != null;
        offer(player, secret, here, grave, random);
    }

    public static boolean offer(ServerPlayer player, Secret secret, Land here, boolean grave, Random random) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        List<UUID> guests = Wanderers.guests(server, here);
        UUID contact = grave ? secret.contact : guests.isEmpty() ? null : guests.contains(secret.contact) ? secret.contact : guests.get(random.nextInt(guests.size()));
        BlockPos place = contact == null ? null : place(player.serverLevel(), here, grave, random);
        if (place == null) {
            return false;
        }
        Secret.Quest quest = new Secret.Quest();
        quest.grave = grave;
        quest.motive = Secret.Motive.values()[random.nextInt(grave ? 2 : 3)];
        if (!target(player, here, quest, random)) {
            return false;
        }
        quest.contact = contact;
        quest.host = here.id;
        quest.x = place.getX();
        quest.y = place.getY();
        quest.z = place.getZ();
        quest.day = today(server);
        secret.quest = quest;
        Wanderer one = wanderer(server, contact);
        if (!here.id.equals(one.to) || !one.stays(here.id, server.overworld().getGameTime())) {
            one.from = one.to;
            one.to = here.id;
            one.arrive = server.overworld().getGameTime();
        }
        stay(server, contact, 1);
        data.setDirty();
        return true;
    }

    /** 만날 자리. 건물의 뒤편이거나, 위험한 일이면 마을 바깥이다. */
    private static BlockPos place(ServerLevel level, Land land, boolean grave, Random random) {
        if (grave) {
            double start = random.nextDouble() * Math.PI * 2;
            for (int i = 0; i < 16; i++) {
                BlockPos pos = Villages.open(level, land.x + (int) (Math.cos(start + i) * (Lands.RADIUS + 6)), land.z + (int) (Math.sin(start + i) * (Lands.RADIUS + 6)));
                if (pos != null) {
                    return pos;
                }
            }
            return null;
        }
        Land.Plot house = Guilds.house(land);
        if (house == null) {
            return null;
        }
        // 입구는 마을 가운데를 보고 있으므로 거기서 가장 먼 모서리가 뒤편이다
        boolean east = house.x + house.width / 2 >= land.x;
        boolean south = house.z + house.depth / 2 >= land.z;
        int x = east ? house.x + house.width + 1 : house.x - 2;
        int z = south ? house.z + house.depth + 1 : house.z - 2;
        for (int step = 0; step < 6; step++) {
            for (int side = 0; side <= step; side++) {
                BlockPos pos = Villages.open(level, x + (east ? 1 : -1) * (step - side), z + (south ? 1 : -1) * side);
                if (pos != null && Math.abs(pos.getY() - house.y) < 8) {
                    return pos;
                }
            }
        }
        return null;
    }

    private static boolean target(ServerPlayer player, Land here, Secret.Quest quest, Random random) {
        MinecraftServer server = player.server;
        DynastyData dynasty = DynastyData.get(server);
        Person me = SocialService.personOf(dynasty, player);
        List<Land> lands = WorldData.get(server).lands.values().stream().filter(l -> l != here && l.known && !l.ruined && !safe(l) && !own(player, l)
                && l.dimension.equals(here.dimension) && l.distance(here.x, here.z) <= REACH && l.relation(player.getUUID()).war == null).toList();
        for (int tries = 0; tries < 12 && !lands.isEmpty(); tries++) {
            Land land = lands.get(random.nextInt(lands.size()));
            boolean ruler = random.nextInt(quest.grave ? 6 : 12) == 0 && !(quest.grave && land.scale.compareTo(Scale.CITY) >= 0);
            int most = Math.max(2, Math.min(ModConfig.landCrowd(), (int) (land.scale.visible * 0.6)));
            int slot = ruler ? 0 : 1 + random.nextInt(most - 1);
            Person known = dynasty.state.person(land.slot(slot));
            if (known != null && (known.player || known.id.equals(me.partner) || dynasty.state.kinship(me, known) > 0)) {
                continue;
            }
            quest.land = land.id;
            quest.slot = slot;
            quest.target = land.slot(slot);
            return true;
        }
        return false;
    }

    /** 플레이어가 다스리는 마을이거나 그 신하인지. */
    private static boolean own(ServerPlayer player, Land land) {
        Land liege = land.liege == null ? null : WorldData.get(player.server).lands.get(land.liege);
        return player.getUUID().equals(land.owner) || liege != null && player.getUUID().equals(liege.owner);
    }

    private static Wanderer wanderer(MinecraftServer server, UUID id) {
        return WorldData.get(server).wanderers.stream().filter(w -> Wanderers.id(server, w).equals(id)).findFirst().orElse(null);
    }

    /** 며칠 더 머물게 한다. 0이면 곧 떠난다. */
    private static void stay(MinecraftServer server, UUID contact, int days) {
        Wanderer one = wanderer(server, contact);
        if (one != null) {
            long now = server.overworld().getGameTime();
            one.leave = days == 0 ? now : Math.max(one.leave, now + days * Life.DAY);
        }
    }

    /** 의뢰가 아직 살아 있는지 보고, 밤이면 만날 자리에 나와 있게 한다. */
    private static void keep(ServerPlayer player, Secret secret) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        Secret.Quest quest = secret.quest;
        Land land = data.lands.get(quest.land);
        Land host = data.lands.get(quest.host);
        boolean there = land != null && !land.ruined && (quest.done || quest.warned || land.slot(quest.slot).equals(quest.target));
        if (!ModConfig.secrets() || quest.grave && !ModConfig.secretKillings() || !there || host == null || host.ruined
                || wanderer(server, quest.contact) == null || quest.over(today(server))) {
            // 맡은 적이 없으면 쉬는 날도 없다
            if (quest.taken) {
                secret.close(today(server));
            }
            secret.quest = null;
            home(host, quest);
            data.setDirty();
            return;
        }
        boolean night = player.level().isNight();
        BlockPos place = new BlockPos(quest.x, quest.y, quest.z);
        // 만날 자리가 마을 가운데에서 멀면 마을은 로드되지 않았을 수 있다. 그때는 그 자리에 바로 나온다
        ServerLevel level = player.serverLevel();
        if (night && Wanderers.guests(server, host).contains(quest.contact) && Villages.folk(host).stream().noneMatch(t -> quest.contact.equals(t.guise))
                && level.dimension().location().toString().equals(host.dimension) && level.isPositionEntityTicking(place) && !watched(level, Vec3.atBottomCenterOf(place).add(0, 1.6, 0))) {
            Villages.lodge(level, host, quest.contact, place, 1);
        }
        for (Townsman one : Villages.folk(host)) {
            if (quest.contact.equals(one.guise)) {
                if (!night) {
                    if (place.equals(one.getRestrictCenter())) {
                        one.discard();
                    }
                } else if (!place.equals(one.getRestrictCenter())) {
                    one.settleAt(place, 1);
                }
                // 건물 안에서 길을 못 찾을 수도 있으므로, 보는 사람이 없으면 바로 가 있는다
                Vec3 spot = new Vec3(quest.x + 0.5, quest.y, quest.z + 0.5);
                if (night && one.distanceToSqr(spot) > 25 && !watched(one.level(), one.getEyePosition()) && !watched(one.level(), spot.add(0, 1.6, 0))) {
                    // 멀리 옮기면 클라이언트에는 옛 자리에 남아 보이므로 새로 나온다
                    one.discard();
                    Villages.lodge(level, host, quest.contact, place, 1);
                }
            }
        }
        if (quest.grave && quest.taken && !quest.done && !quest.warned) {
            habit(land, quest, night);
        }
    }

    /** 가까운 플레이어의 눈에 이 자리가 보이는지. 바로 그 자리에 선 사람은 세지 않는다. */
    private static boolean watched(Level level, Vec3 spot) {
        return level.players().stream().anyMatch(p -> !p.isSpectator() && p.getEyePosition().distanceTo(spot) < 32 && p.getEyePosition().distanceTo(spot) > 1.5
                && p.getLookAngle().dot(spot.subtract(p.getEyePosition()).normalize()) > 0.4
                && level.clip(new ClipContext(p.getEyePosition(), spot, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS);
    }

    private static void home(Land host, Secret.Quest quest) {
        if (host != null) {
            Villages.folk(host).stream().filter(t -> quest.contact.equals(t.guise)).forEach(Townsman::discard);
        }
    }

    /** 대상이 밤마다 나오는 건물. 없으면 null. */
    private static Land.Plot haunt(Land land, Secret.Quest quest) {
        List<Land.Plot> plots = land.plots.stream().filter(p -> p.level > 0).toList();
        return plots.isEmpty() ? null : plots.get(Math.floorMod(quest.target.hashCode(), plots.size()));
    }

    private static void habit(Land land, Secret.Quest quest, boolean night) {
        Land.Plot plot = haunt(land, quest);
        for (Townsman one : Villages.folk(land)) {
            if (plot != null && one.slot == quest.slot && one.guise == null) {
                BlockPos door = new BlockPos(plot.x + plot.width / 2, one.blockPosition().getY(), plot.z - 2);
                BlockPos center = night ? door : new BlockPos(land.x, one.blockPosition().getY(), land.z);
                BlockPos now = one.getRestrictCenter();
                if (now.getX() != center.getX() || now.getZ() != center.getZ()) {
                    one.settleAt(center, night ? 5 : 44);
                }
            }
        }
    }

    // ---- 이야기 ----

    /** 이 사람이 지금 의뢰를 전하러 나와 있는지. */
    private static boolean meeting(ServerPlayer player, Townsman townsman) {
        Secret.Quest quest = quest(player);
        return quest != null && quest.contact.equals(townsman.guise) && player.level().isNight() && townsman.distanceToSqr(quest.x + 0.5, quest.y, quest.z + 0.5) < 36;
    }

    private static boolean targeted(ServerPlayer player, Townsman townsman) {
        Secret.Quest quest = quest(player);
        return quest != null && quest.taken && !quest.done && !quest.warned && townsman.guise == null && quest.land.equals(townsman.land) && quest.slot == townsman.slot;
    }

    /** 대화 화면에 더하는 글. 없으면 null. */
    static Component line(ServerPlayer player, Townsman townsman) {
        if (!meeting(player, townsman)) {
            return null;
        }
        Secret.Quest quest = quest(player);
        Land land = WorldData.get(player.server).lands.get(quest.land);
        if (quest.done) {
            return text("done");
        }
        Component name = Component.literal(quest.warned ? "?" : Villages.nameOf(player.server, land, quest.slot));
        if (quest.taken) {
            return text(quest.grave ? "wait_grave" : "wait", name);
        }
        Component job = Component.translatable("folk.colonydynasty." + Folk.of(quest.slot).key());
        String key = (quest.grave ? "grave_" : "info_") + quest.motive.key();
        Land.Plot plot = haunt(land, quest);
        Component habit = !quest.grave ? Component.empty() : plot == null ? text("habit_none") : text("habit", Component.translatable("building.colonydynasty." + plot.kind));
        return text(key, name, job, land.name, Board.where(player, land), habit);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("secret.colonydynasty." + key, args).withStyle(ChatFormatting.DARK_PURPLE);
    }

    static List<Act> acts(ServerPlayer player, Townsman townsman) {
        List<Act> acts = new ArrayList<>();
        Secret.Quest quest = quest(player);
        if (meeting(player, townsman)) {
            if (!quest.taken) {
                acts.add(quest.grave ? Act.grave("secret_take", null) : Act.of("secret_take", null));
                acts.add(Act.of("secret_refuse", null));
            } else if (quest.grave) {
                if (quest.done) {
                    acts.add(Act.of("secret_done", null));
                } else {
                    acts.add(Act.of("secret_lie", null));
                }
                if (!quest.done) {
                    acts.add(Act.of("secret_quit", null));
                }
            } else {
                boolean known = proof(player, quest) != null || !Photos.loaded() && quest.seen;
                acts.add(Act.of("secret_give", Act.need(known, Photos.loaded() ? "secret_photo" : "secret_look")));
                if (other(player, quest) != null) {
                    acts.add(Act.of("secret_fake", null));
                }
                acts.add(Act.of("secret_quit", null));
            }
        } else if (targeted(player, townsman) && (quest.grave || quest.seen || player.getInventory().items.stream().anyMatch(s -> !s.isEmpty() && Portraits.people(s).contains(quest.target)))) {
            acts.add(Act.of("secret_warn", null));
        }
        return acts;
    }

    /** 들키지 않고 대상을 찍은 사진. 없으면 null. */
    private static ItemStack proof(ServerPlayer player, Secret.Quest quest) {
        return player.getInventory().items.stream().filter(s -> !s.isEmpty() && Portraits.secret(s, quest.target)).findFirst().orElse(null);
    }

    /** 다른 사람만 찍힌 사진. 없으면 null. */
    private static ItemStack other(ServerPlayer player, Secret.Quest quest) {
        return player.getInventory().items.stream().filter(s -> !s.isEmpty() && !Portraits.people(s).isEmpty() && !Portraits.people(s).contains(quest.target)).findFirst().orElse(null);
    }

    static Component act(ServerPlayer player, Townsman townsman, String act) {
        MinecraftServer server = player.server;
        Secret secret = of(server, player.getUUID());
        Secret.Quest quest = secret.quest;
        long today = today(server);
        WorldData.get(server).setDirty();
        switch (act) {
            case "secret_take" -> {
                quest.taken = true;
                quest.day = today;
                secret.contact = quest.contact;
                stay(server, quest.contact, (quest.grave ? Secret.WAIT_GRAVE : Secret.WAIT) + 1);
                return text(quest.grave ? "taken_grave" : Photos.loaded() ? "taken" : "taken_look");
            }
            case "secret_give" -> {
                ItemStack photo = proof(player, quest);
                if (photo != null) {
                    photo.shrink(1);
                }
                secret.later.add(new Secret.Later(today + Secret.LATER, quest.motive, quest.land, quest.target, quest.slot));
                secret.told++;
                return pay(player, secret, townsman, 16 + RANDOM.nextInt(9), 4);
            }
            case "secret_fake", "secret_lie" -> {
                if (act.equals("secret_fake")) {
                    other(player, quest).shrink(1);
                }
                int wit = SocialService.personOf(DynastyData.get(server), player).effective(Aptitude.WIT);
                if (RANDOM.nextDouble() < Secret.bluff(wit)) {
                    return quest.grave ? pay(player, secret, townsman, 40 + RANDOM.nextInt(17), 6) : pay(player, secret, townsman, 16 + RANDOM.nextInt(9), 0);
                }
                part(player, secret, townsman);
                return text("caught_lie");
            }
            case "secret_done" -> {
                return pay(player, secret, townsman, 40 + RANDOM.nextInt(17), 6);
            }
            case "secret_warn" -> {
                return warn(player, secret, townsman);
            }
            default -> {
                part(player, secret, townsman);
                return text("refused");
            }
        }
    }

    /** 의뢰인이 어둠 속으로 사라진다. */
    private static void part(ServerPlayer player, Secret secret, Townsman contact) {
        stay(player.server, secret.quest.contact, 0);
        secret.close(today(player.server));
        contact.discard();
    }

    /** @param rumor 이만큼에 한 번은 이야기도 들려준다. 0이면 없다 */
    private static Component pay(ServerPlayer player, Secret secret, Townsman contact, int emeralds, int rumor) {
        Money.give(player, Money.emeralds(emeralds));
        Component said = text("paid", Money.any(player).text(Money.emeralds(emeralds)));
        if (rumor > 0 && RANDOM.nextInt(rumor) == 0) {
            said = said.copy().append(" ").append(Rumors.pick(player, RANDOM));
        }
        part(player, secret, contact);
        return said;
    }

    private static Component warn(ServerPlayer player, Secret secret, Townsman target) {
        MinecraftServer server = player.server;
        WorldData data = WorldData.get(server);
        DynastyData dynasty = DynastyData.get(server);
        Secret.Quest quest = secret.quest;
        Land land = data.lands.get(quest.land);
        Person person = Lands.meet(server, land, quest.slot);
        Bond bond = SocialService.bond(dynasty, SocialService.personOf(dynasty, player), person);
        bond.change(30, "reason.colonydynasty.quest");
        dynasty.setDirty();
        if (!quest.grave) {
            data.hiding.put(quest.target, today(server) + 4);
            Land host = data.lands.get(quest.host);
            stay(server, quest.contact, 0);
            secret.close(today(server));
            home(host, quest);
            target.discard();
            return text("warned", person.name);
        }
        quest.warned = true;
        if (quest.slot == 0) {
            // 통치자는 자리를 버리지 않고 몸을 숨긴다
            data.hiding.put(quest.target, today(server) + 8);
            target.discard();
            return text("warned", person.name);
        }
        // 마을을 떠나 떠돌이 모험가가 된다
        Land far = data.lands.values().stream().filter(l -> l != land && !l.ruined && l.dimension.equals(land.dimension))
                .max(java.util.Comparator.comparingDouble(l -> l.distance(land.x, land.z))).orElse(land);
        Lands.vacate(server, land, quest.slot, false);
        land.people = Math.max(1, land.people - 1);
        land.met.remove(person.id);
        person.colony = null;
        Wanderer one = new Wanderer(data.wanderers.stream().mapToInt(w -> w.index + 1).max().orElse(0));
        one.person = person.id;
        one.from = land.id;
        one.to = far.id;
        one.depart = server.overworld().getGameTime();
        one.arrive = one.depart + (long) (land.distance(far.x, far.z) / Wanderers.PACE);
        one.leave = one.arrive + 5 * Life.DAY;
        data.wanderers.add(one);
        return text("warned_grave", person.name);
    }

    // ---- 그 뒤 ----

    private static void result(MinecraftServer server, Secret.Later later) {
        Land land = WorldData.get(server).lands.get(later.land());
        if (land == null || land.ruined || !land.slot(later.slot()).equals(later.target())) {
            return;
        }
        if (later.motive() == Secret.Motive.FAMILY) {
            Stories.tell(server, "secret_family", land.name);
            return;
        }
        Lands.vacate(server, land, later.slot(), later.motive() == Secret.Motive.RIVAL);
        land.people = Math.max(1, land.people - 1);
        Stories.tell(server, "secret_" + later.motive().key(), land.name);
    }

    /** 마을 사람들이 무언가를 알고 수군거리는지. */
    static boolean hushed(MinecraftServer server, Land land) {
        return land.hush > today(server);
    }

    /** 이 사람이 며칠 몸을 숨겼는지. */
    static boolean hidden(MinecraftServer server, UUID person) {
        return WorldData.get(server).hiding.getOrDefault(person, -1L) > today(server);
    }

    /** 이 마을의 길드가 받아 주지 않는지. */
    static boolean shut(ServerPlayer player, Land land) {
        Secret secret = WorldData.get(player.server).secrets.get(player.getUUID());
        return secret != null && secret.shut.getOrDefault(land.id, -1L) > today(player.server);
    }

    // ---- 살피기와 들키기 ----

    /** 지금 살피고 있는 사람. 없으면 null. */
    static UUID target(ServerPlayer player) {
        Secret.Quest quest = quest(player);
        return quest == null || !quest.taken ? null : quest.target;
    }

    /** 대상을 살피는 것을 알아챈 사람. 대상이 먼저이고, 아니면 경비병이다. 없으면 null. */
    private static LivingEntity spotter(ServerPlayer player, LivingEntity one) {
        Secret.Quest quest = quest(player);
        Land land = WorldData.get(player.server).lands.get(quest.land);
        return Portraits.notices(player, one) ? one : Villages.folk(land).stream().filter(t -> t.job == Folk.GUARD && t.slot != quest.slot && Portraits.sees(t, player, 2.0 * ModConfig.photoDistance())).findFirst().orElse(null);
    }

    /** 대상을 찍었다. 알아챈 사람이 있으면 그 사진은 쓸 수 없다. 경비병에게 거듭 띄면 의심을 산다. */
    static LivingEntity onPhoto(ServerPlayer player, LivingEntity one) {
        Secret.Quest quest = quest(player);
        LivingEntity spotter = spotter(player, one);
        if (spotter != null) {
            player.displayClientMessage(text("spotted"), true);
        }
        if (spotter instanceof Townsman guard && guard != one && ++quest.noticed > 1) {
            Land land = WorldData.get(player.server).lands.get(quest.land);
            land.relation(player.getUUID()).change(-3);
            player.sendSystemMessage(Component.translatable("rumor.colonydynasty.said", Villages.nameOf(player.server, land, guard.slot), text("suspicious")));
        }
        WorldData.get(player.server).setDirty();
        return spotter;
    }

    /** Wants.INTERVAL마다 부른다. 사진기가 없는 곳에서는 망원경으로 얼굴을 익힌다. */
    static void look(ServerPlayer player) {
        Secret.Quest quest = Photos.loaded() || !player.isScoping() ? null : quest(player);
        if (quest != null && !quest.grave && !quest.seen && Wants.scoped(player) instanceof Townsman one && targeted(player, one)) {
            if (spotter(player, one) != null) {
                player.displayClientMessage(text("spotted"), true);
                return;
            }
            quest.seen = true;
            WorldData.get(player.server).setDirty();
            player.displayClientMessage(text("seen"), true);
        }
    }

    private static boolean quarry(Townsman victim, ServerPlayer player) {
        Secret.Quest quest = quest(player);
        return quest != null && quest.grave && targeted(player, victim) && WorldData.get(player.server).lands.get(quest.land).slot(quest.slot).equals(quest.target);
    }

    private static boolean witnessed(Land land, Townsman victim) {
        return Villages.folk(land).stream().anyMatch(t -> t != victim && t.distanceTo(victim) < (t.job == Folk.GUARD ? GUARD_SIGHT : ALONE) && t.hasLineOfSight(victim));
    }

    /** 의뢰의 대상을 다치게 했다. 본 사람이 없으면 true이고, 비명을 들은 경비병이 살피러 온다. */
    static boolean onHurt(Townsman victim, Land land, ServerPlayer player) {
        if (!quarry(victim, player) || victim.isAlive() && witnessed(land, victim)) {
            return false;
        }
        if (victim.isAlive()) {
            Villages.folk(land).stream().filter(t -> t.job == Folk.GUARD && t != victim && t.distanceTo(victim) < 48)
                    .forEach(t -> t.getNavigation().moveTo(victim, 0.8));
        }
        return true;
    }

    /** 의뢰의 대상이 플레이어의 손에 죽었다. 뒷일을 여기서 모두 했으면 true. 자리는 이미 비웠다. */
    static boolean onDeath(Townsman victim, Land land, ServerPlayer player, String name) {
        MinecraftServer server = player.server;
        Secret secret = of(server, player.getUUID());
        Secret.Quest quest = secret.quest;
        boolean ruler = victim.slot == 0;
        long today = today(server);
        land.hush = today + 5;
        if (ruler) {
            land.wealth *= 0.5;
            if (land.liege != null && RANDOM.nextBoolean()) {
                land.liege = null;
            }
        }
        if (!witnessed(land, victim)) {
            quest.done = true;
            Stories.tell(server, ruler ? "secret_ruler" : "secret_rival", land.name);
            return true;
        }
        secret.exposed = true;
        secret.shut.put(land.id, today + Secret.SHUT);
        Land host = WorldData.get(server).lands.get(quest.host);
        stay(server, quest.contact, 0);
        secret.close(today);
        home(host, quest);
        if (ruler) {
            return false; // 통치자를 죽인 벌은 이미 크다
        }
        land.relation(player.getUUID()).change(-40);
        Residents.crime(player, land);
        Lands.gossip(WorldData.get(server), player.getUUID(), land, -10, null);
        player.sendSystemMessage(Component.translatable("message.colonydynasty.land_grieves", land.name, name).withStyle(ChatFormatting.RED));
        return true;
    }

    static boolean marked(Townsman victim, ServerPlayer player) {
        return quarry(victim, player);
    }

    // ---- 저장 ----

    static CompoundTag write(UUID player, Secret secret, CompoundTag t) {
        t.putUUID("player", player);
        t.putLong("next", secret.next);
        t.putLong("nextGrave", secret.nextGrave);
        t.putInt("told", secret.told);
        t.putBoolean("exposed", secret.exposed);
        if (secret.contact != null) {
            t.putUUID("contact", secret.contact);
        }
        t.put("met", days(secret.met));
        t.put("shut", days(secret.shut));
        t.put("later", WorldData.list(secret.later, (l, e) -> {
            e.putLong("day", l.day());
            e.putString("motive", l.motive().key());
            e.putUUID("land", l.land());
            e.putUUID("target", l.target());
            e.putInt("slot", l.slot());
            return e;
        }));
        Secret.Quest quest = secret.quest;
        if (quest != null) {
            CompoundTag q = new CompoundTag();
            q.putBoolean("grave", quest.grave);
            q.putString("motive", quest.motive.key());
            q.putUUID("contact", quest.contact);
            q.putUUID("host", quest.host);
            q.putIntArray("place", new int[]{quest.x, quest.y, quest.z});
            q.putUUID("land", quest.land);
            q.putUUID("target", quest.target);
            q.putInt("slot", quest.slot);
            q.putLong("day", quest.day);
            q.putBoolean("taken", quest.taken);
            q.putBoolean("seen", quest.seen);
            q.putBoolean("done", quest.done);
            q.putBoolean("warned", quest.warned);
            q.putInt("noticed", quest.noticed);
            t.put("quest", q);
        }
        return t;
    }

    static Secret read(CompoundTag t) {
        Secret secret = new Secret();
        secret.next = t.getLong("next");
        secret.nextGrave = t.getLong("nextGrave");
        secret.told = t.getInt("told");
        secret.exposed = t.getBoolean("exposed");
        secret.contact = t.hasUUID("contact") ? t.getUUID("contact") : null;
        CompoundTag met = t.getCompound("met");
        met.getAllKeys().forEach(key -> secret.met.put(UUID.fromString(key), met.getLong(key)));
        CompoundTag shut = t.getCompound("shut");
        shut.getAllKeys().forEach(key -> secret.shut.put(UUID.fromString(key), shut.getLong(key)));
        WorldData.each(t, "later", e -> secret.later.add(new Secret.Later(e.getLong("day"), Secret.Motive.byKey(e.getString("motive")), e.getUUID("land"), e.getUUID("target"), e.getInt("slot"))));
        if (t.contains("quest")) {
            CompoundTag q = t.getCompound("quest");
            Secret.Quest quest = new Secret.Quest();
            quest.grave = q.getBoolean("grave");
            quest.motive = Secret.Motive.byKey(q.getString("motive"));
            quest.contact = q.getUUID("contact");
            quest.host = q.getUUID("host");
            int[] place = q.getIntArray("place");
            quest.x = place[0];
            quest.y = place[1];
            quest.z = place[2];
            quest.land = q.getUUID("land");
            quest.target = q.getUUID("target");
            quest.slot = q.getInt("slot");
            quest.day = q.getLong("day");
            quest.taken = q.getBoolean("taken");
            quest.seen = q.getBoolean("seen");
            quest.done = q.getBoolean("done");
            quest.warned = q.getBoolean("warned");
            quest.noticed = q.getInt("noticed");
            secret.quest = quest;
        }
        return secret;
    }

    static CompoundTag days(java.util.Map<UUID, Long> days) {
        CompoundTag tag = new CompoundTag();
        days.forEach((id, day) -> tag.putLong(id.toString(), day));
        return tag;
    }
}

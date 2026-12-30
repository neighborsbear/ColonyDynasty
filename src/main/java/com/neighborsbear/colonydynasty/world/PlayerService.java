package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Adventurer;
import net.minecraft.nbt.CompoundTag;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.compat.McaBridge;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.DynastyState;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Youth;
import com.neighborsbear.colonydynasty.platform.Body;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyData.Pregnancy;
import com.neighborsbear.colonydynasty.world.DynastyData.Role;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 플레이어의 역할: 죽지 않는 시조이거나, 늙어 죽고 다음 대를 이어받는 통치자. 시간의 흐름도 여기서 다룬다. */
public final class PlayerService {
    /** 나이와 출산을 확인하는 간격(틱). */
    public static final int INTERVAL = 100;
    public static final int MAX_NAME = 32;
    /** 처음 들어온 플레이어가 MCA의 모습을 고를 때까지 기다리는 틱. */
    private static final int CHOOSING = 600;

    private PlayerService() {
    }

    // ---- 왕조 창건과 방식 ----

    /** 플레이어가 자기 정착지에 왕조를 연다. */
    public static Result found(ServerPlayer player, String name, boolean female, boolean mortal) {
        DynastyData data = DynastyData.get(player.server);
        IColony here = Citizens.colonyFor(player);
        if (here == null) {
            return Result.fail("no_colony");
        }
        // 왕은 정착지의 왕조를, 시민 플레이어는 자기 귀족 가문을 연다
        IColony home = Citizens.home(player);
        IColony colony = Realm.isKing(player, here) || home == null ? here : home;
        boolean king = Realm.isKing(player, colony);
        if (!king && !Realm.member(data, player.getUUID(), colony)) {
            return Result.fail("join_first");
        }
        name = name.trim();
        if (name.isEmpty() || name.length() > MAX_NAME) {
            return Result.fail("bad_name", MAX_NAME);
        }
        String key = Citizens.key(colony);
        House current = data.state.houseOf(key);
        if (king && DynastyService.canNotReplace(data, current)) {
            return Result.fail("already_founded", current.name);
        }
        Person person = data.played(player.getUUID());
        if (person != null && data.state.house(person.house) != null) {
            return Result.fail("already_leading", data.state.house(person.house).name);
        }
        if (person == null) {
            UUID id = UUID.randomUUID();
            person = data.state.addWild(id, McaBridge.playerName(player), female, true,
                    Heredity.wild(new Random(), ModConfig.playerMean()));
            Role role = new Role();
            role.person = id;
            data.roles.put(player.getUUID(), role);
        }
        data.roles.get(player.getUUID()).mortal = mortal;
        person.female = female;
        person.colony = key;
        Looks.adopt(data, player, person);
        House house = king ? data.state.foundAsPlayer(UUID.randomUUID(), key, person, name, mortal)
                : data.state.foundNoble(UUID.randomUUID(), key, person, name, mortal, player.getUUID());
        data.setDirty();
        refresh(player);
        Stories.tell(player.server, king ? "founded" : "founded_noble", colony.getName(), person.name, house.name);
        DynastyService.announce(colony, Component.translatable("message.colonydynasty." + (king ? "founded" : "founded_noble"), person.name, house.name).withStyle(ChatFormatting.LIGHT_PURPLE));
        return Result.ok(!king ? "founded_noble_self" : mortal ? "founded_mortal" : "founded_immortal", house.name);
    }

    /** 수명이 있는지를 바꾼다. */
    public static Result setMortal(ServerPlayer player, boolean mortal) {
        DynastyData data = DynastyData.get(player.server);
        Role role = data.roles.get(player.getUUID());
        Person person = data.played(player.getUUID());
        if (role == null || person == null) {
            return Result.fail("no_role");
        }
        role.mortal = mortal;
        role.dead = false;
        House house = data.state.house(person.house);
        if (house != null) {
            if (mortal && house.ruler == null && Realm.leads(data, player.getUUID(), house)) {
                house.ruler = person.id;
                house.reigns++;
            } else if (!mortal && person.id.equals(house.ruler)) {
                house.ruler = null;
                IColony colony = Citizens.byKey(house.colony);
                if (colony != null) {
                    DynastyService.fillThrone(colony, data, house);
                }
            }
        }
        data.setDirty();
        refresh(player);
        return Result.ok(mortal ? "now_mortal" : "now_immortal");
    }

    /** 능력치 보정과 표시 이름을 지금의 역할에 맞춘다. */
    public static void refresh(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        Role role = data.roles.get(player.getUUID());
        Person person = data.played(player.getUUID());
        Body.apply(player, role != null && role.mortal ? person : null, person == null ? 0 : Skills.trained(person, Aptitude.MIGHT));
        Body.nature(player, role == null ? Set.of() : role.mortal ? Looks.traits(data, person) : person.traits(), null);
        player.refreshDisplayName();
        player.refreshTabListName();
        Views.sendRole(player);
        // 머리 위 이름은 각자의 클라이언트가 그리므로 모두에게 알린다
        player.server.getPlayerList().getPlayers().forEach(p -> Views.sendName(p, player));
    }

    /** 이야기에 적을 이름. */
    static String nameOf(ServerPlayer player) {
        String name = displayName(player);
        return name == null ? McaBridge.playerName(player) : name;
    }

    /** 이어받은 사람의 이름. 자기 이름 그대로면 null. */
    public static String displayName(ServerPlayer player) {
        Person person = DynastyData.get(player.server).played(player.getUUID());
        return person == null || person.name.equals(McaBridge.playerName(player)) ? null : person.name;
    }

    // ---- 플레이어의 죽음 ----

    /** 보통의 죽음. 설정이 켜져 있으면 되살아날 때 다음 대를 이어받는다. */
    public static void onDeath(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        Role role = data.roles.get(player.getUUID());
        if (role != null && role.mortal && ModConfig.deathIsFinal()) {
            role.dead = true;
            data.setDirty();
        }
    }

    public static void onRespawn(ServerPlayer player) {
        player.server.getPlayerList().getPlayers().forEach(p -> Views.sendName(player, p));
        Role role = DynastyData.get(player.server).roles.get(player.getUUID());
        if (role != null && role.dead && player.isAlive()) {
            succeed(player);
        } else {
            refresh(player);
        }
    }

    /** 플레이어의 지금 삶이 끝나고 다음 대로 이어진다. */
    public static void succeed(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        Role role = data.roles.get(player.getUUID());
        Person old = data.played(player.getUUID());
        if (role == null || old == null) {
            return;
        }
        role.dead = false;
        role.nextChild = 0;
        Realm.inherit(data, player);
        House house = data.state.house(old.house);
        boolean leads = Realm.leads(data, player.getUUID(), house);
        Person next = data.state.nextLife(old, leads);
        IColony colony = next != null && next.colony != null ? Citizens.byKey(next.colony)
                : house == null ? Citizens.colonyFor(player) : Citizens.byKey(house.colony);
        ICitizenData citizen = next == null || colony == null ? null : Citizens.find(colony, next.id);

        if (colony != null && DynastyService.level(colony) != null) {
            Looks.adopt(data, player, old);
            Graves.onDeath(data, colony, old, player.blockPosition());
            DynastyService.meetAll(data, colony);
        }
        UUID relativeId = UUID.randomUUID();
        String relativeName = McaBridge.playerName(player) + (house == null ? "" : " " + house.name);
        DynastyState.Succession succession = data.state.passOn(old, next, leads, relativeId, relativeName,
                Heredity.wild(new Random(), ModConfig.commonerMean()), ModConfig.rules());
        if (succession.allFamily()) {
            Families.grant(player.server, data, player.getUUID());
        }
        Person now = next == null ? data.state.person(relativeId) : next;
        role.person = now.id;
        data.setDirty();

        ServerLevel level = player.serverLevel();
        if (citizen != null) {
            replace(player, data, colony, citizen);
        } else {
            McaBridge.wear(player, Looks.of(data, level, now), grown(now, data.state.now));
            Households.takeOver(player, now);
        }
        refresh(player);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        Body.title(player, Component.literal(now.name), Component.translatable("message.colonydynasty.new_life", old.name));
        if (colony != null && house != null) {
            DynastyService.announce(colony, Component.translatable("message.colonydynasty." + (!leads ? "continued" : (next == null ? "relative" : "succession") + (house.noble ? "_noble" : "")),
                    old.name, house.name, Texts.person(now), house.reigns, succession.prestigeLost()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** 플레이어가 시민의 모습과 자리를 넘겨받고, 그 시민은 정착지에서 빠진다. */
    private static void replace(ServerPlayer player, DynastyData data, IColony colony, ICitizenData citizen) {
        ServerLevel home = DynastyService.level(colony);
        BlockPos pos = citizen.getEntity().map(LivingEntity::blockPosition).orElse(citizen.getLastPosition());
        McaBridge.wear(player, Looks.of(data, home, citizen), grown(Citizens.person(data, citizen), data.state.now));
        Skills.take(Citizens.person(data, citizen), citizen);
        Citizens.remove(citizen, home, pos);
        player.stopRiding();
        player.teleportTo(home, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0);
    }

    /** 죽지 않고 자손의 삶으로 옮겨 간다. 지금까지의 사람은 시민으로 남아 계속 산다. */
    public static void handOver(ServerPlayer player, ICitizenData citizen) {
        DynastyData data = DynastyData.get(player.server);
        Role role = data.roles.get(player.getUUID());
        Person old = data.played(player.getUUID());
        Person next = Citizens.person(data, citizen);
        IColony colony = citizen.getColony();
        House house = data.state.house(old.house);
        Followers.release(next.id);
        Looks.adopt(data, player, old);
        if (house != null && !old.name.contains(" ")) {
            old.name += " " + house.name;
        }
        BlockPos place = player.blockPosition();
        // 시민 id가 재사용되므로 자손을 빼기 전에 만든다
        ICitizenData left = Citizens.create(colony, old.name, old.female, false, old.id);
        Skills.give(old, left);
        ICitizenData partner = Citizens.find(colony, old.partner);
        if (partner != null) {
            left.setPartner(partner.getId());
            partner.setPartner(left.getId());
        }
        for (Person child : data.state.raisedBy(old.id)) {
            ICitizenData known = child == next ? null : Citizens.find(colony, child.id);
            if (known != null) {
                left.addChildren(known.getId());
            }
        }
        data.state.handOver(old, next, role.mortal, Realm.leads(data, player.getUUID(), house));
        role.person = next.id;
        role.nextChild = 0;
        role.dead = false;
        data.setDirty();
        replace(player, data, colony, citizen);
        Citizens.spawn(colony, left, place);
        refresh(player);
        Body.title(player, Component.literal(next.name), Component.translatable("message.colonydynasty.other_life", old.name));
        if (next.youth != null && next.youth.lesson == null) {
            askToLearn(player);
        }
        DynastyService.announce(colony, Component.translatable("message.colonydynasty.handed_over", Texts.person(old), Texts.person(next)).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (house != null) {
            DynastyService.fillThrone(colony, data, house);
        }
    }

    // ---- 불로초 ----

    public static Result rejuvenate(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        return rejuvenate(SocialService.personOf(data, player), data);
    }

    /** 평균 수명의 4분의 1만큼 젊어진다. 여러 번 먹어도 되지만 갓 어른이 된 나이보다 어려지지는 않는다. */
    public static Result rejuvenate(Person person, DynastyData data) {
        long years = Math.max(1, ModConfig.citizenDays()) * Life.DAY / 4;
        if (!person.adult || person.age < Life.DAY) {
            return Result.fail("too_young", person.name);
        }
        long gained = Math.min(person.age, years);
        person.age -= gained;
        data.setDirty();
        return Result.ok("rejuvenated", person.name, gained / Life.DAY);
    }

    // ---- 시간 ----

    /** 틱마다 부른다. */
    public static void everyTick(MinecraftServer server) {
        Lands.discover();
        Villages.build();
        if (server.getTickCount() % Travelers.INTERVAL == 0) {
            Travelers.tick(server);
        }
        if (server.getTickCount() % Wants.INTERVAL == 0) {
            Wants.tick(server);
        }
        if (server.getTickCount() % 10 == 0) {
            Households.follow(server);
        }
        if (server.getTickCount() % Battles.STEP == 0) {
            Battles.tick(server);
            Downing.tick(server);
            Commands.tick(server);
        }
        if (server.getTickCount() % INTERVAL == 0) {
            tick(server);
        }
    }

    /** 서버가 꺼졌다. 싱글플레이에서는 다음에 다른 월드를 열 수 있다. */
    public static void clear() {
        Commands.clear();
        Battles.clear();
        Downing.clear();
        Trade.clear();
        Followers.clear();
        Whims.clear();
        Skills.clear();
        Lifestyle.clear();
        Adoptions.clear();
        Cradles.clear();
        Nursery.clear();
        Servants.clear();
        Graves.clear();
        Lands.clear();
        Kingdom.clear();
        Villages.clear();
        Horses.clear();
        StableCare.clear();
        Market.clear();
        Nations.clear();
        Travelers.clear();
        Rumors.clear();
        Wanderers.clear();
        Households.clear();
        Goods.clear();
    }

    /** INTERVAL마다 부른다. */
    public static void tick(MinecraftServer server) {
        DynastyData data = DynastyData.get(server);
        Skills.tick(data);
        Lifestyle.tick(data, server);
        Signets.sync(server);
        Signets.dress(server);
        Treaties.check(server);
        Promises.tick(server);
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            Signets.tickPlayer(server, player);
            Role role = data.roles.get(player.getUUID());
            Person person = data.played(player.getUUID());
            show(data, player, person);
            if (person != null) {
                person.renown = Guilds.renown(player).ordinal() / (Adventurer.Renown.values().length - 1.0);
                // 낮밤과 날씨에 따라 달라지는 특성이 있다
                Body.nature(player, role.mortal ? Looks.traits(data, person) : person.traits(), null);
            }
            if (role == null || person == null || !player.isAlive()) {
                continue;
            }
            if (!person.adult) {
                // 어린 플레이어는 수명이 있든 없든 자란다
                childhood(data, player, person);
                continue;
            }
            if (!role.mortal) {
                continue;
            }
            if (Life.grow(person, ModConfig.playerDays(), ModConfig.lifeSpread(), INTERVAL)) {
                player.sendSystemMessage(Component.translatable("message.colonydynasty.you_are_old").withStyle(ChatFormatting.GRAY));
            }
            data.setDirty();
            if (Life.over(person, ModConfig.playerDays(), ModConfig.lifeSpread())) {
                succeed(player);
            }
        }
        for (IColony colony : List.copyOf(IColonyManager.getInstance().getAllColonies())) {
            if (DynastyService.level(colony) != null) {
                age(data, colony);
                growUp(data, colony);
                Schooling.tick(data, colony);
                Adoptions.tick(data, colony);
                Cradles.tick(data, colony);
                Nursery.tick(data, colony);
                Servants.tick(data, colony);
                Graves.tick(data, colony);
                Whims.tick(data, colony);
                CourtService.tick(data, colony);
                Realm.tick(data, colony);
            }
        }
        Villages.tick(server);
        Kingdom.tick(server);
        Wanderers.tick(server);
        Households.tick(server);
        Guilds.tick(server);
        Secrets.tick(server);
        Nations.tick(server);
        Lands.mark();
        Wars.tick(server);
        Rivals.tick(server);
        Trade.tick(server);
        Omens.tick(server);
        long now = server.overworld().getGameTime();
        if (now % Life.DAY < INTERVAL) {
            Archive.run(data, now, ModConfig.archiveDays());
            Lands.newDay(server);
            Lifestyle.newDay(data);
            Servants.newDay(server);
            Wanderers.newDay(server);
            Households.newDay(server);
            Wars.newDay(server);
            Suitors.newDay(server);
        }
        if (server.getTickCount() % INTERVAL == 0) {
            growOutside(data);
        }
        for (Pregnancy pregnancy : List.copyOf(data.pregnancies)) {
            if (now >= pregnancy.due()) {
                SocialService.birth(data, server, pregnancy);
            }
        }
    }

    /** 자란 정도(1이면 어른). 아기는 하루 동안 0.25까지, 배우는 동안 0.25에서 1로 자란다. 1/40 단위로 내린다. */
    static double grown(Person person, long now) {
        if (person.adult) {
            return 1;
        }
        long total = Math.max(1, ModConfig.youthDays()) * Life.DAY;
        double value;
        if (person.youth == null) {
            person.days(now); // 태어난 때를 정한다
            value = 0.25 * Math.min(1, Math.max(0, now - person.born) / (double) Life.DAY);
        } else {
            value = 0.25 + 0.75 * person.youth.time / (double) total;
        }
        return Math.min(0.999, Math.floor(value * 40) / 40);
    }

    /** 잠으로 건너뛴 시간(틱)만큼 접속한 아이가 자란다. 배우는 아이는 배우기가 진행되고, 아기는 태어난 때가 당겨진다. */
    public static void slept(MinecraftServer server, long skipped) {
        if (skipped <= 0) {
            return;
        }
        DynastyData data = DynastyData.get(server);
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            Person person = data.played(player.getUUID());
            if (person == null || person.adult) {
                continue;
            }
            data.setDirty();
            if (person.youth == null) {
                person.days(data.state.now);
                person.born -= skipped;
            } else {
                Schooling.self(data, person, skipped);
                if (person.adult) {
                    grewUp(data, player, person);
                }
            }
        }
    }

    /** 빙의한 사람의 모습을 지금 자란 만큼 맞춘다. tick이 하는 일 가운데 이 사람 것이다. */
    public static void showLook(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        show(data, player, data.played(player.getUUID()));
    }

    /** 플레이어를 늘 MCA의 모습으로 보이게 하고, 아이면 자란 만큼 작게 보이게 한다. */
    private static void show(DynastyData data, ServerPlayer player, Person person) {
        // 첫 화면에서 정한 이름이나 고친 이름을 사람의 이름으로 옮긴다. 자기 몸일 때만이다
        CompoundTag own = McaBridge.playerLook(player);
        Role role = data.roles.get(player.getUUID());
        String chosen = McaBridge.chosenName(own);
        if (person != null && role != null && person.id.equals(role.person) && !chosen.isEmpty() && !chosen.equals(person.name)) {
            person.name = chosen;
            person.female = McaBridge.isFemale(player);
            Looks.adopt(data, player, person);
            data.setDirty();
        }
        double grown = person == null ? 1 : grown(person, data.state.now);
        if (McaBridge.shown(player, grown)) {
            return;
        }
        CompoundTag look = null;
        if (McaBridge.playerLook(player) == null) {
            if (player.tickCount < CHOOSING) {
                return; // MCA의 첫 화면에서 모습을 고를 틈을 준다
            }
            look = person != null ? Looks.of(data, player.serverLevel(), person) : McaBridge.newLook(player.serverLevel(), false, null, null);
        }
        McaBridge.wear(player, look, grown);
    }

    /** 빙의한 아이에게 교육 탭을 알린다. 누르면 교육 탭이 열린다. */
    static void askToLearn(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("message.colonydynasty.self_childhood").withStyle(style -> style
                .withColor(ChatFormatting.GOLD).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty youth"))));
    }

    /** 아이인 플레이어의 하루하루. 아기로 하루를 지내고, 스스로 배우다가 어른이 된다. */
    private static void childhood(DynastyData data, ServerPlayer player, Person person) {
        data.setDirty();
        if (person.youth == null) {
            if (person.days(data.state.now) < 1) {
                return;
            }
            person.youth = new Youth();
            askToLearn(player);
            player.stopRiding(); // 안겨 있었다면 이제 배우는 아이라 내려온다
        }
        Schooling.self(data, person, INTERVAL);
        if (person.adult) {
            grewUp(data, player, person);
        }
    }

    /** 어른이 되었다: 사회적 자리를 정하고, 어른의 모습으로 바꾸고, 알린다. */
    private static void grewUp(DynastyData data, ServerPlayer player, Person person) {
        SocialService.grownUp(data, person);
        CompoundTag look = Looks.dress(player.serverLevel(), Looks.of(data, player.serverLevel(), person), person.female, "minecraft:none");
        data.looks.put(person.id, look);
        McaBridge.wear(player, look, 1);
        refresh(player);
        Body.title(player, Component.literal(person.name), Component.translatable("message.colonydynasty.you_grew_up", Texts.epithet(person.epithet)));
    }

    /** 정착지 밖의 아이, 곧 플레이어끼리 낳은 아이가 자란다. */
    private static void growOutside(DynastyData data) {
        for (Person person : List.copyOf(data.state.people())) {
            if (person.alive && !person.adult && !person.player && person.colony == null && person.days(data.state.now) > ModConfig.youthDays()) {
                person.adult = true;
                data.setDirty();
            }
        }
    }

    /** 자란 아이를 어른으로 표시한다. */
    private static void growUp(DynastyData data, IColony colony) {
        for (ICitizenData citizen : List.copyOf(colony.getCitizenManager().getCitizens())) {
            Person person = data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
            if (person == null || person.adult || citizen.isChild()) {
                continue;
            }
            SocialService.grownUp(data, person);
        }
    }

    /** 왕조 사람과 그 배우자가 나이를 먹는다. */
    private static void age(DynastyData data, IColony colony) {
        int days = ModConfig.citizenDays();
        if (days <= 0) {
            return;
        }
        for (ICitizenData citizen : List.copyOf(colony.getCitizenManager().getCitizens())) {
            AbstractEntityCitizen entity = citizen.getEntity().orElse(null);
            Person person = data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
            if (entity == null || !entity.isAlive() || person == null || citizen.isChild() || !ages(data, person)) {
                continue;
            }
            data.setDirty();
            if (Life.grow(person, days, ModConfig.lifeSpread(), INTERVAL)) {
                DynastyService.announce(colony, Component.translatable("message.colonydynasty.grown_old", Texts.person(person)).withStyle(ChatFormatting.GRAY));
            }
            if (Life.over(person, days, ModConfig.lifeSpread())) {
                DynastyService.announce(colony, Component.translatable("message.colonydynasty.old_age", Texts.person(person)).withStyle(ChatFormatting.GRAY));
                entity.setHealth(0);
                entity.die(entity.damageSources().genericKill());
            }
        }
    }

    private static boolean ages(DynastyData data, Person person) {
        Person partner = data.state.person(person.partner);
        return ModConfig.everyoneAges() || person.house != null || partner != null && partner.house != null;
    }

    /** 플레이어가 아이에게 물려주는 숙련. 경험치 레벨로 정한다. */
    static double[] training(ServerPlayer player) {
        double[] result = new double[Aptitude.COUNT];
        java.util.Arrays.fill(result, player == null ? 0 : Math.min(1, player.experienceLevel / 50.0));
        return result;
    }
}

package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.entity.citizen.Skill;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Court;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.CourtEvent.Choice;
import com.neighborsbear.colonydynasty.core.CourtEvent.Effect;
import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Kin;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Names;
import com.neighborsbear.colonydynasty.core.Office;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.Net;
import net.minecraft.nbt.CompoundTag;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/** 궁정 사건: 가끔 정착지에서 일이 벌어지고, 왕이 답을 고른다. 왕이 접속해 있지 않으면 대신이 고른다. */
public final class CourtService {
    private static final Random RANDOM = new Random();

    private CourtService() {
    }

    // ---- 시간 ----

    /** PlayerService.INTERVAL마다 부른다. 답할 사람이 접속해 있을 때만 시간이 흐른다. */
    static void tick(DynastyData data, IColony colony) {
        House house = data.state.houseOf(Citizens.key(colony));
        if (house == null || house.court == null && ModConfig.courtDays() <= 0) {
            return;
        }
        if (judges(colony).isEmpty()) {
            return;
        }
        data.setDirty();
        if (house.court != null && !stands(data, colony, house)) {
            close(data, colony, house);
            return;
        }
        if (house.court == null && house.courtTicks <= 0) {
            house.courtTicks = pause();
        }
        house.courtTicks -= PlayerService.INTERVAL;
        if (house.courtTicks > 0) {
            return;
        }
        if (house.court == null) {
            if (!open(data, colony, house, null)) {
                house.courtTicks = Life.DAY / 2; // 아직 사건이 될 사람이 없다
            }
        } else {
            CourtEvent event = house.court.event();
            Choice choice = event.choices.get(event.choices.size() - 1);
            DynastyService.announce(colony, Component.translatable("message.colonydynasty.court_ignored", title(event)).withStyle(ChatFormatting.GRAY));
            settle(data, colony, house, null, choice, RANDOM.nextDouble() < choice.chance());
        }
    }

    /** 다음 사건까지의 틱. 평균의 60~140%다. */
    private static long pause() {
        return Math.max(1, (long) (Math.max(1, ModConfig.courtDays()) * Life.DAY * (0.6 + 0.8 * RANDOM.nextDouble())));
    }

    private static void close(DynastyData data, IColony colony, House house) {
        if (house.court != null && house.court.event().guest) {
            // 정착지 없이 사는 사람의 기록은 지우지 않는다
            ServerLevel level = DynastyService.level(colony);
            MinecraftServer server = level == null ? null : level.getServer();
            house.court.people().stream().map(data.state::person).filter(p -> p != null && p.colony == null && (server == null || Households.lodgerOf(server, p.id) == null)).forEach(data.state::forget);
        }
        house.court = null;
        house.courtTicks = pause();
    }

    // ---- 사건을 연다 ----

    /** event가 null이면 지난번과 다른 것 가운데 하나를 고른다. 일어날 수 있는 사건이 없으면 false. */
    public static boolean open(DynastyData data, IColony colony, House house, CourtEvent event) {
        List<Court> possible = new ArrayList<>();
        for (CourtEvent kind : event == null ? CourtEvent.values() : new CourtEvent[]{event}) {
            if (event == null && (kind.youth || kind.recent)) {
                continue;
            }
            List<List<UUID>> casts = kind.guest ? guests(data, colony, house, kind) : casts(data, colony, house, kind, colony.getCitizenManager().getCitizens());
            if (!casts.isEmpty()) {
                possible.add(new Court(UUID.randomUUID(), kind, casts.get(RANDOM.nextInt(casts.size()))));
            }
        }
        if (possible.size() > 1) {
            possible.removeIf(court -> court.event() == house.lastCourt);
        }
        if (possible.isEmpty()) {
            return false;
        }
        house.court = possible.get(RANDOM.nextInt(possible.size()));
        if (house.court.event().guest) {
            house.court = new Court(house.court.id(), house.court.event(), List.of(arrive(data, house, house.court.event()).id));
        }
        begin(data, colony, house);
        return true;
    }

    /** 일이 일어났으면 그 사람들로 사건을 연다. 답할 사람이 접속해 있고 확률에 들어야 하며, 나머지 조건은 raise가 본다. */
    public static void happened(DynastyData data, IColony colony, CourtEvent event, Person... people) {
        if (colony != null && !judges(colony).isEmpty() && RANDOM.nextDouble() < (event == CourtEvent.FEUD ? 0.15 : 0.4)) {
            raise(data, colony, event, people);
        }
    }

    /** 확률을 뺀 판정: 왕조가 있고 법정 날이 켜져 있으며, 열린 사건이 없고, 어른 조건이 맞으면 연다. */
    public static boolean raise(DynastyData data, IColony colony, CourtEvent event, Person... people) {
        House house = colony == null ? null : data.state.houseOf(Citizens.key(colony));
        if (house == null || house.court != null || ModConfig.courtDays() <= 0 || people.length < event.people) {
            return false;
        }
        boolean adults = event == CourtEvent.WEDDING || event == CourtEvent.PARTING || event == CourtEvent.FEUD;
        for (int i = 0; i < event.people; i++) {
            if ((adults || event == CourtEvent.MOURNING && i == 0) && !people[i].adult) {
                return false;
            }
        }
        List<UUID> cast = Arrays.stream(people).limit(event.people).map(p -> p.id).toList();
        if (!recentStands(data, colony, event, cast)) {
            return false;
        }
        house.court = new Court(UUID.randomUUID(), event, cast);
        begin(data, colony, house);
        return true;
    }

    /** 사람이 사는 정착지. 정착지 없이 사는 사람이거나 모르면 null. */
    static IColony home(Person person) {
        if (person.colony == null) {
            return null;
        }
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            if (Citizens.key(colony).equals(person.colony)) {
                return colony;
            }
        }
        return null;
    }

    /** 이 아이에게 일이 생긴다. */
    static void open(DynastyData data, IColony colony, House house, CourtEvent event, Person child) {
        house.court = new Court(UUID.randomUUID(), event, List.of(child.id));
        begin(data, colony, house);
    }

    private static void begin(DynastyData data, IColony colony, House house) {
        house.lastCourt = house.court.event();
        house.courtTicks = Math.max(1, ModConfig.courtAnswerDays()) * Life.DAY;
        data.setDirty();
        judges(colony).forEach(player -> notify(player, house));
    }

    /** 밖에서 온 사람의 사건이 일어날 수 있는지. 누구일지는 고른 뒤에 정한다. */
    private static List<List<UUID>> guests(DynastyData data, IColony colony, House house, CourtEvent event) {
        boolean room = colony.getCitizenManager().getCurrentCitizenCount() < colony.getCitizenManager().getMaxCitizens();
        return room && (event != CourtEvent.CLAIMANT || !forgotten(data, house).isEmpty()) ? List.of(List.of()) : List.of();
    }

    /** 세상을 떠난 가문 사람 가운데 자손이 알려지지 않은 사람들. */
    private static List<Person> forgotten(DynastyData data, House house) {
        return data.state.members(house).stream().filter(p -> !p.alive && p.adult && data.state.childrenOf(p.id).isEmpty()).toList();
    }

    /** 밖에서 온 사람을 만든다. 시민으로 받아들이지 않으면 사건이 끝날 때 지운다. */
    private static Person arrive(DynastyData data, House house, CourtEvent event) {
        if (event == CourtEvent.REFUGEE) {
            // 나라를 잃은 사람 중에는 뛰어난 혈통이 섞여 있다
            return Trade.stranger(data, RANDOM, ModConfig.commonerMean() + RANDOM.nextInt(16));
        }
        List<Person> lost = forgotten(data, house);
        Person parent = lost.get(RANDOM.nextInt(lost.size()));
        boolean female = RANDOM.nextBoolean();
        Person person = data.state.addChild(UUID.randomUUID(), Names.person(RANDOM.nextLong(), female, house.name), female,
                Heredity.child(parent.genome, Heredity.wild(RANDOM, ModConfig.commonerMean()), new double[Aptitude.COUNT], new double[Aptitude.COUNT], 0, ModConfig.rules(), RANDOM), parent, null);
        data.setDirty();
        return person;
    }

    /** citizens 가운데 이 사건의 주인공이 될 수 있는 사람들. */
    private static List<List<UUID>> casts(DynastyData data, IColony colony, House house, CourtEvent event, List<ICitizenData> citizens) {
        List<List<UUID>> casts = new ArrayList<>();
        Person heir = data.state.heir(house);
        if (event == CourtEvent.FACTION) {
            Faction faction = Offices.faction(data, colony);
            if (faction != null && faction.share() >= Faction.DEMAND && (citizens.size() > 1 || citizens.stream().anyMatch(c -> Citizens.person(data, c) == faction.leader()))) {
                casts.add(List.of(faction.leader().id));
            }
            return casts;
        }
        for (ICitizenData citizen : citizens) {
            Person person = Citizens.person(data, citizen);
            if (event.youth) {
                if (person.youth != null && house.id.equals(person.house)) {
                    casts.add(List.of(person.id));
                }
                continue;
            }
            switch (event) {
                case ILLNESS -> {
                    if (house.id.equals(person.house)) {
                        casts.add(List.of(person.id));
                    }
                }
                case PATRONAGE -> {
                    if (!citizen.isChild()) {
                        casts.add(List.of(person.id));
                    }
                }
                case INHERITANCE -> {
                    if (heir != null && heir != person && !citizen.isChild() && house.id.equals(person.house)
                            && !person.id.equals(house.ruler) && Citizens.find(colony, heir.id) != null) {
                        casts.add(List.of(person.id, heir.id));
                    }
                }
                case AFFAIR -> {
                    ICitizenData partner = citizen.getPartner();
                    if (partner == null || citizen.isChild() || partner.isChild()) {
                        continue;
                    }
                    Person spouse = Citizens.person(data, partner);
                    if (!house.id.equals(person.house) && !house.id.equals(spouse.house)) {
                        continue;
                    }
                    for (ICitizenData other : citizens) {
                        Person lover = Citizens.person(data, other);
                        if (other != citizen && !other.isChild() && other.isFemale() == partner.isFemale()
                                && !DynastyService.taken(data, other, lover) && data.state.closeness(person, lover) < Kin.NEAR && !data.state.direct(person, lover)) {
                            casts.add(List.of(person.id, spouse.id, lover.id));
                        }
                    }
                }
                default -> {
                }
            }
        }
        if (event == CourtEvent.AFFAIR) {
            affairs(data, house, casts);
        }
        return casts;
    }

    /** 배우자가 있는 사람이 애인을 둔 일. 정착지 사람이든 플레이어든 같다. 배우자와 애인이 둘 다 어른이고 살아 있어야 한다. */
    private static void affairs(DynastyData data, House house, List<List<UUID>> casts) {
        for (Person person : data.state.people()) {
            if (!person.alive || !person.adult || person.dating.isEmpty()) {
                continue;
            }
            for (Person spouse : data.state.spouses(person)) {
                if (!spouse.alive || !spouse.adult || !house.id.equals(person.house) && !house.id.equals(spouse.house)) {
                    continue;
                }
                for (UUID id : person.dating) {
                    Person lover = data.state.person(id);
                    if (lover != null && lover.alive && lover.adult && !lover.id.equals(spouse.id) && !person.spouses.contains(id) && !id.equals(person.partner)) {
                        casts.add(List.of(person.id, spouse.id, lover.id));
                    }
                }
            }
        }
    }

    /** 그사이 죽거나 떠나거나 사정이 바뀌면 사건은 없던 일이 된다. */
    public static boolean stands(DynastyData data, IColony colony, House house) {
        List<UUID> people = house.court.people();
        if (house.court.event().recent) {
            return recentStands(data, colony, house.court.event(), people);
        }
        if (house.court.event().guest) {
            return people.stream().allMatch(id -> data.state.person(id) != null);
        }
        List<ICitizenData> citizens = people.stream().map(id -> Citizens.find(colony, id)).filter(Objects::nonNull).toList();
        return citizens.size() == people.size() && casts(data, colony, house, house.court.event(), citizens).contains(people);
    }

    /** 혼인이나 출생 같은 일의 사건은 사람들이 아직 살아 있고 이 정착지의 시민이거나 플레이어가 맡은 사람일 때 선다. 죽은 사람이 둘째인 애도는 예외다. */
    private static boolean recentStands(DynastyData data, IColony colony, CourtEvent event, List<UUID> people) {
        for (int i = 0; i < people.size(); i++) {
            Person person = data.state.person(people.get(i));
            if (person == null) {
                return false;
            }
            if (event == CourtEvent.MOURNING && i == 1) {
                continue;
            }
            if (!person.alive || Citizens.find(colony, person.id) == null && data.roleOf(person) == null) {
                return false;
            }
        }
        return true;
    }

    // ---- 답 ----

    /** 플레이어의 답. */
    public static void choose(ServerPlayer player, UUID id, int index) {
        DynastyData data = DynastyData.get(player.server);
        for (IColony colony : List.copyOf(IColonyManager.getInstance().getAllColonies())) {
            House house = DynastyService.level(colony) == null ? null : data.state.houseOf(Citizens.key(colony));
            if (house == null || house.court == null || !house.court.id().equals(id)) {
                continue;
            }
            Result result = answer(data, colony, house, player, index, RANDOM.nextDouble());
            if (!result.success()) {
                player.sendSystemMessage(result.message());
            }
            return;
        }
        player.sendSystemMessage(Result.fail("court_over").message());
    }

    /** luck이 답의 성공 확률보다 작으면 잘 풀린다. */
    public static Result answer(DynastyData data, IColony colony, House house, ServerPlayer player, int index, double luck) {
        return answer(data, colony, house, player, index, luck, true);
    }

    /** window면 결과를 사건 창으로 보여 주고, 아니면 결과의 글을 돌려준다. */
    static Result answer(DynastyData data, IColony colony, House house, ServerPlayer player, int index, double luck, boolean window) {
        if (!Realm.judges(player, colony)) {
            return Result.fail("no_permission");
        }
        Court court = house.court;
        if (court == null) {
            return Result.fail("court_over");
        }
        if (!stands(data, colony, house)) {
            close(data, colony, house);
            data.setDirty();
            return Result.fail("court_over");
        }
        if (index < 0 || index >= court.event().choices.size()) {
            return Result.fail("court_over");
        }
        Choice choice = court.event().choices.get(index);
        if (gold(player) < choice.gold()) {
            return Result.fail("court_gold", Money.gold(choice.gold()));
        }
        pay(player, choice.gold());
        boolean good = luck < choice.chance();
        // 혼인이나 레벨이 바뀌기 전의 사람들로 화면을 만든다
        CompoundTag view = window ? Views.courtView(player, colony, house, index, good) : null;
        Component told = outcome(court, choice, good, people(data, court), house);
        int change = settle(data, colony, house, player, choice, good);
        if (view != null) {
            view.putInt("prestige", change);
            Net.toPlayer(player, view);
        }
        return new Result(true, told);
    }

    /** 사건의 결과를 적용한다. 돌려주는 값은 가문의 위신이 실제로 바뀐 만큼이다. */
    private static int settle(DynastyData data, IColony colony, House house, ServerPlayer player, Choice choice, boolean good) {
        Court court = house.court;
        Effect effect = choice.effect(good);
        List<Person> people = people(data, court);
        String why = "court.colonydynasty." + court.event().key();
        data.setDirty();
        DynastyService.announce(colony, outcome(court, choice, good, people, house).withStyle(ChatFormatting.GOLD));

        // 답한 플레이어 자신과 죽은 사람, 다른 플레이어가 맡은 사람에게는 호감도를 바꾸지 않는다
        Person me = player == null ? null : SocialService.personOf(data, player);
        for (int i = 0; player != null && i < people.size(); i++) {
            Person target = people.get(i);
            if (target == me || !target.alive || data.roleOf(target) != null) {
                continue;
            }
            SocialService.bond(data, me, target).change(effect.opinion(i), why);
        }

        Person first = people.get(0);
        if (choice.act() == CourtEvent.Act.RECRUIT) {
            Residents.settle(DynastyService.level(colony).getServer(), colony, first);
        }
        close(data, colony, house);
        ICitizenData citizen = Citizens.find(colony, first.id);
        if (effect.levels() != 0) {
            Aptitude aptitude = effect.levels() < 0 ? Aptitude.MIGHT : Trade.best(first);
            for (Skill skill : Skill.values()) {
                if (Aptitude.ofSkill(skill.name()) == aptitude) {
                    citizen.getCitizenSkillHandler().incrementLevel(skill, effect.levels());
                }
            }
            citizen.markDirty(0);
        }
        if (good && choice.growth() != null) {
            if (choice.growth().aptitude() != null) {
                first.learn(choice.growth().aptitude(), choice.growth().points());
            }
            if (choice.growth().nature() != null) {
                first.nature = choice.growth().nature();
            }
        }
        Person king = player == null ? data.played(Realm.king(colony)) : SocialService.personOf(data, player);
        first.age += effect.days() * Life.DAY;
        switch (choice.act()) {
            case NONE -> {
            }
            case RECRUIT -> Stories.tell(DynastyService.level(colony).getServer(), "recruit_" + court.event().key(), colony.getName(), first.name, house.name);
            case CALM -> everyone(data, colony, king, 10, why);
            case SEAT -> {
                Office best = Arrays.stream(Office.values()).max(Comparator.comparingInt(o -> (house.offices.get(o) == null ? 1000 : 0) + first.effective(o.aptitude))).orElseThrow();
                Offices.seat(data, house, best, first);
                everyone(data, colony, king, 4, why);
            }
            case OUST -> {
                house.offices.values().removeIf(first.id::equals);
                everyone(data, colony, king, good ? 6 : -8, why);
                Stories.tell(DynastyService.level(colony).getServer(), "faction_crushed", colony.getName(), first.name);
            }
            case NAME_HEIR -> {
                house.chosenHeir = first.id;
                Adoptions.grumble(colony, data, house, first);
            }
            case REMARRY -> {
                ICitizenData spouse = Citizens.find(colony, people.get(1).id);
                citizen.setPartner(0);
                spouse.setPartner(0);
                spouse.markDirty(0);
                data.state.part(first, people.get(1));
                first.partner = null;
                people.get(1).partner = null;
                DynastyService.marry(citizen, Citizens.find(colony, people.get(2).id), null, false);
            }
        }
        int before = house.prestige;
        if (effect.prestige() > 0) {
            DynastyService.addPrestige(colony, data, house, effect.prestige());
        } else if (effect.prestige() < 0) {
            DynastyService.lose(colony, data, house, -effect.prestige(), true, first);
        }
        int change = house.prestige - before;
        if (player != null) {
            king.impress(good ? 1.5 : 0.5);
        }
        return change;
    }

    /** 위신이 깎일 때 막아 주는 몫. {가문을 대표하는 사람의 카리스마, 사건의 당사자(첫 사람)의 가족 몫에 방패를 곱한 값}. */
    static double[] courtShrink(DynastyData data, House house) {
        Person head = data.state.head(house);
        return new double[]{head == null ? 0 : head.shield(true), data.state.familyShare(people(data, house.court).get(0)) * ModConfig.rules().familyShield()};
    }

    /** 모든 어른이 왕에게 품은 마음이 달라진다. */
    private static void everyone(DynastyData data, IColony colony, Person king, int change, String why) {
        if (king != null) {
            colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild()).forEach(c -> SocialService.bond(data, king, Citizens.person(data, c)).change(change, why));
        }
    }

    /** 낼 수 있는 돈을 금괴로 센 것. 어떤 돈이든 센다. */
    public static int gold(ServerPlayer player) {
        return (int) Math.min(Integer.MAX_VALUE, Money.any(player).purse(player) / Money.GOLD);
    }

    /** 금괴로 센 값을 낸다. */
    static void pay(ServerPlayer player, int amount) {
        Money.take(player, amount * (long) Money.GOLD, Money.any(player));
    }

    // ---- 알림 ----

    /** 지금 접속해 있고 사건에 답할 수 있는 사람: 왕, 왕이 없으면 대신. */
    static List<ServerPlayer> judges(IColony colony) {
        return managers(colony).stream().filter(player -> Realm.judges(player, colony)).toList();
    }

    static List<ServerPlayer> managers(IColony colony) {
        return DynastyService.level(colony) == null ? List.of() : DynastyService.level(colony).getServer().getPlayerList().getPlayers().stream().filter(p -> Citizens.canManage(p, colony)).toList();
    }

    /** 답을 기다리는 사건이 있으면 창을 연다. 지금 있는 정착지의 것을 먼저 본다. */
    public static Result show(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        List<IColony> colonies = new ArrayList<>(IColonyManager.getInstance().getAllColonies());
        IColony here = Citizens.colonyFor(player);
        if (here != null) {
            colonies.add(0, here);
        }
        for (IColony colony : colonies) {
            House house = DynastyService.level(colony) == null ? null : data.state.houseOf(Citizens.key(colony));
            if (house != null && house.court != null && Realm.judges(player, colony) && stands(data, colony, house)) {
                Views.sendCourt(player, colony, house, -1, false);
                return Result.ok("court_done");
            }
        }
        return Result.fail("no_court");
    }

    /** 접속했을 때 밀린 사건과 청원을 알린다. */
    public static void remind(ServerPlayer player) {
        DynastyData data = DynastyData.get(player.server);
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            House house = DynastyService.level(colony) == null ? null : data.state.houseOf(Citizens.key(colony));
            if (house != null && house.court != null && Realm.judges(player, colony)) {
                notify(player, house);
            }
            if (house != null) {
                Realm.remind(player, data, colony);
            }
        }
    }

    private static void notify(ServerPlayer player, House house) {
        player.sendSystemMessage(Component.translatable("message.colonydynasty.court", house.name, title(house.court.event())).withStyle(style -> style
                .withColor(ChatFormatting.LIGHT_PURPLE)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty court"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("message.colonydynasty.court.tip")))));
    }

    static List<Person> people(DynastyData data, Court court) {
        return court.people().stream().map(data.state::person).toList();
    }

    static Component title(CourtEvent event) {
        return Component.translatable("court.colonydynasty." + event.key());
    }

    private static MutableComponent outcome(Court court, Choice choice, boolean good, List<Person> people, House house) {
        return Component.translatable("court.colonydynasty." + court.event().key() + "." + choice.key() + (good ? ".good" : ".bad"), names(people, house));
    }

    /** 이야기에 넣을 이름. 1~3은 사람, 4는 가문이다. */
    static Object[] names(List<Person> people, House house) {
        Object[] names = {"", "", "", house.name};
        for (int i = 0; i < people.size(); i++) {
            names[i] = people.get(i).name;
        }
        return names;
    }
}

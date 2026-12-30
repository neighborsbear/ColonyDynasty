package com.neighborsbear.colonydynasty.world;

import java.util.LinkedHashMap;
import java.util.Map;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.DynastyState;
import com.neighborsbear.colonydynasty.core.Genome;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Kin;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Rank;
import com.neighborsbear.colonydynasty.core.Rules;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.Skill;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** 게임에서 일어난 일을 왕조 규칙에 전하고 결과를 게임에 반영한다. 서버 스레드에서만 부른다. */
public final class DynastyService {
    /** 플레이어의 행동에 대한 답. 실패 이유나 성공 메시지를 담는다. */
    public record Result(boolean success, Component message) {
        static Result fail(String key, Object... args) {
            return new Result(false, Component.translatable("message.colonydynasty." + key, args).withStyle(ChatFormatting.RED));
        }

        static Result ok(String key, Object... args) {
            return new Result(true, Component.translatable("message.colonydynasty." + key, args).withStyle(ChatFormatting.GOLD));
        }
    }

    private DynastyService() {
    }

    static ServerLevel level(IColony colony) {
        return colony.getWorld() instanceof ServerLevel level ? level : null;
    }

    public static DynastyData data(IColony colony) {
        ServerLevel level = level(colony);
        return level == null ? null : DynastyData.get(level.getServer());
    }

    // ---- MineColonies에서 오는 일 ----

    /** 정착지에서 아이가 태어났다. 부모는 둘 다 null일 수 있다. */
    public static void onBirth(ICitizenData child, ICitizenData parentA, ICitizenData parentB) {
        IColony colony = child.getColony();
        ServerLevel level = level(colony);
        if (level == null) {
            return;
        }
        DynastyData data = DynastyData.get(level.getServer());
        DynastyState state = data.state;
        Rules rules = ModConfig.rules();
        House ruling = state.houseOf(Citizens.key(colony));

        if (parentA == null && parentB == null) {
            addBirthLevels(child, Citizens.person(data, child), state, ruling, rules);
            return;
        }
        Person a = parentA == null ? null : Citizens.person(data, parentA);
        Person b = parentB == null ? null : Citizens.person(data, parentB);
        if (a != null && b != null && !b.id.equals(a.partner)) {
            state.marry(a, b);
        }
        born(child, a, parentA == null ? null : Citizens.training(parentA), b, parentB == null ? null : Citizens.training(parentB));
    }

    /** 새로 태어난 시민을 가계도에 넣는다. 부모 중 하나는 null이어도 된다. */
    static Person born(ICitizenData child, Person a, double[] trainingA, Person b, double[] trainingB) {
        IColony colony = child.getColony();
        ServerLevel level = level(colony);
        DynastyData data = data(colony);
        DynastyState state = data.state;
        Rules rules = ModConfig.rules();
        House ruling = state.houseOf(Citizens.key(colony));
        Genome genome;
        if (a != null && b != null) {
            genome = state.conceive(a, b, trainingA, trainingB, rules, child.getRandom());
        } else {
            genome = Heredity.child((a != null ? a : b).genome, Heredity.wild(child.getRandom(), ModConfig.commonerMean()),
                    a != null ? trainingA : trainingB, new double[Aptitude.COUNT], 0, rules, child.getRandom());
        }
        Person person = state.addChild(UUID.randomUUID(), child.getName(), child.isFemale(), genome, a, b);
        person.adult = false;
        person.colony = Citizens.key(colony);
        state.joinHouse(person, ruling);
        ((PersonHolder) child).colonydynasty$setPerson(person.id);
        if (person.house != null) {
            // 가문의 아이는 가문의 성을 쓴다
            person.name = child.getName().trim().split("\\s+")[0] + " " + state.house(person.house).name;
            child.setName(person.name);
        }
        addBirthLevels(child, person, state, ruling, rules);
        data.setDirty();

        House own = local(state, person);
        if (own != null) {
            announce(colony, Component.translatable("message.colonydynasty.birth", own.name, Texts.person(person),
                    person.houseGeneration, Texts.traits(person)).withStyle(ChatFormatting.GOLD));
            addPrestige(colony, data, own, rules.prestigeBirth());
            if (person.genome.hasTopGrade()) {
                Stories.tell(level.getServer(), "prodigy", colony.getName(), person.name, own.name);
                addPrestige(colony, data, own, rules.prestigeTopGrade());
            }
            fillThrone(colony, data, own);
        }
        // 아이를 낳은 부모 가운데 이 정착지 사람을 둘째로 사건을 연다
        Person parent = a != null && Citizens.find(colony, a.id) != null ? a : b;
        if (parent != null) {
            CourtService.happened(data, colony, CourtEvent.NEWBORN, person, parent);
        }
        return person;
    }

    /** 자기가 사는 정착지에 있는 가문. 왕조일 수도, 귀족 가문일 수도 있다. 없으면 null. */
    private static House local(DynastyState state, Person person) {
        House house = state.house(person.house);
        return house != null && house.colony.equals(person.colony) ? house : null;
    }

    static void addBirthLevels(ICitizenData citizen, Person person, DynastyState state, House ruling, Rules rules) {
        for (Skill skill : Skill.values()) {
            int levels = state.birthLevels(person, Aptitude.ofSkill(skill.name()), ruling, rules);
            citizen.getCitizenSkillHandler().incrementLevel(skill, levels);
        }
    }

    public static double learning(ICitizenData citizen, Skill skill) {
        IColony colony = citizen.getColony();
        DynastyData data = colony == null ? null : data(colony);
        if (data == null) {
            return 1;
        }
        return data.state.learning(Citizens.person(data, citizen), Aptitude.ofSkill(skill.name()),
                data.state.houseOf(Citizens.key(colony)), Nations.bonus(colony), ModConfig.rules()) * (1 + 0.3 * Skills.help(colony, Aptitude.LEARNING));
    }

    public static void onAdult(ICitizenData citizen) {
        IColony colony = citizen.getColony();
        DynastyData data = data(colony);
        if (data == null) {
            return;
        }
        Person person = Citizens.person(data, citizen);
        SocialService.grownUp(data, person);
        if (person.house != null || person.youth != null) {
            Schooling.comeOfAge(citizen, person);
        }

        data.setDirty();
        House own = local(data.state, person);
        if (own != null) {
            announce(colony, Component.translatable("message.colonydynasty.adult", own.name, Texts.person(person), Texts.epithet(person.epithet)).withStyle(ChatFormatting.GOLD));
            Stories.tell(level(colony).getServer(), "came_of_age", colony.getName(), person.name, own.name, Stories.EPITHET + person.epithet);
            addPrestige(colony, data, own, ModConfig.rules().prestigeAdult());
            fillThrone(colony, data, own);
        }
    }

    public static void onDeath(ICitizenData citizen) {
        IColony colony = citizen.getColony();
        DynastyData data = data(colony);
        if (data == null || ((PersonHolder) citizen).colonydynasty$getPerson() == null) {
            return;
        }
        Person person = Citizens.person(data, citizen);
        ICitizenData spouse = citizen.getPartner();
        Graves.onDeath(data, colony, person, citizen.getLastPosition());
        meetAll(data, colony);
        Person mourner = mourner(data, person);
        DynastyState.Succession succession = data.state.die(person, ModConfig.rules());
        if (mourner != null) {
            CourtService.happened(data, colony, CourtEvent.MOURNING, mourner, person);
        }
        // 살아남은 배우자는 다시 혼인할 수 있도록 MineColonies 배우자 표시를 지운다
        if (spouse != null && spouse.getPartner() != null && spouse.getPartner().getId() == citizen.getId()) {
            spouse.setPartner(0);
        }
        data.setDirty();
        if (succession == null) {
            return;
        }
        announceSuccession(colony, succession);
    }

    static void announceSuccession(IColony colony, DynastyState.Succession succession) {
        Person person = succession.oldRuler();
        String house = succession.house().name;
        String rank = succession.house().noble ? "_noble" : "";
        if (!succession.house().noble && level(colony) != null) {
            if (succession.newRuler() != null) {
                Stories.tell(level(colony).getServer(), "succession", colony.getName(), person.name, succession.newRuler().name, house);
            } else {
                Stories.tell(level(colony).getServer(), "throne_empty", colony.getName(), person.name, house);
            }
        }
        if (succession.newRuler() != null) {
            Adoptions.grumble(colony, data(colony), succession.house(), succession.newRuler());
            announce(colony, Component.translatable("message.colonydynasty.succession" + rank, person.name, house,
                    Texts.person(succession.newRuler()), succession.house().reigns).withStyle(ChatFormatting.LIGHT_PURPLE));
        } else if (succession.prestigeLost() == 0) {
            announce(colony, Component.translatable("message.colonydynasty.regency" + rank, person.name, house).withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            announce(colony, Component.translatable("message.colonydynasty.crisis" + rank, person.name, house,
                    succession.prestigeLost()).withStyle(ChatFormatting.DARK_RED));
        }
    }

    public static void onResurrected(ICitizenData citizen) {
        IColony colony = citizen.getColony();
        DynastyData data = data(colony);
        if (data == null) {
            return;
        }
        Person person = Citizens.person(data, citizen);
        person.alive = true;
        person.grave = null;
        person.colony = Citizens.key(colony);
        data.setDirty();
        fillThrone(colony, data, local(data.state, person));
    }

    public static void onBuilt(IColony colony, int level) {
        DynastyData data = data(colony);
        House ruling = data == null ? null : data.state.houseOf(Citizens.key(colony));
        if (ruling != null) {
            addPrestige(colony, data, ruling, ModConfig.rules().prestigeBuildingLevel() * level);
        }
    }

    public static void onColonyDeleted(IColony colony) {
        DynastyData data = data(colony);
        if (data == null) {
            return;
        }
        String key = Citizens.key(colony);
        List.copyOf(data.state.houses()).stream().filter(house -> house.colony.equals(key)).forEach(data.state::removeHouse);
        data.state.people().stream().filter(p -> key.equals(p.colony)).forEach(p -> p.colony = null);
        data.setDirty();
    }

    public static void addPrestige(IColony colony, DynastyData data, House house, int amount) {
        Rank risen = data.state.addPrestige(house, amount);
        data.setDirty();
        if (risen != null && !house.noble) {
            Stories.tell(level(colony).getServer(), "rank_up", colony.getName(), house.name, Texts.rank(risen));
            announce(colony, Component.translatable("message.colonydynasty.rank_up", house.name, Texts.rank(risen)).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** 위신이 깎인다. 추문이면 가문을 대표하는 사람의 카리스마가, 싸움에서 졌으면 영향력이 막아 준다.
     * 그다음 당사자의 가족 몫만큼 덜 깎인다. 당사자가 null이면 가문의 통치자다. 실제로 깎인 만큼을 돌려준다. */
    static int lose(IColony colony, DynastyData data, House house, int loss, boolean scandal) {
        return lose(colony, data, house, loss, scandal, null);
    }

    /** 아직 사람 기록이 없는 시민도 기록해, 정착지의 가족 비율이 모든 주민으로 계산되게 한다. */
    static void meetAll(DynastyData data, IColony colony) {
        colony.getCitizenManager().getCitizens().forEach(citizen -> Citizens.person(data, citizen));
    }

    static int lose(IColony colony, DynastyData data, House house, int loss, boolean scandal, Person of) {
        Person head = data.state.head(house);
        Person party = of != null ? of : head;
        meetAll(data, colony);
        int left = DynastyState.soften(loss, head, scandal);
        double share = party == null ? 0 : data.state.familyShare(party);
        int lost = DynastyState.familyReduce(left, share, ModConfig.rules().familyShield());
        addPrestige(colony, data, house, -lost);
        if (left < loss) {
            announce(colony, Component.translatable("message.colonydynasty.softened", Texts.person(head), Component.translatable("text.colonydynasty." + (scandal ? "charisma" : "influence")), loss - left).withStyle(ChatFormatting.GRAY));
        }
        if (left > 0 && lost == 0) {
            announce(colony, Component.translatable("message.colonydynasty.all_family_kept").withStyle(ChatFormatting.GRAY));
        }
        if (party != null && share >= 1 && left >= 1) {
            Families.grantFor(level(colony).getServer(), data, party);
        }
        return lost;
    }

    static void fillThrone(IColony colony, DynastyData data, House house) {
        Person crowned = data.state.fillThrone(house);
        if (crowned != null) {
            data.setDirty();
            announce(colony, Component.translatable("message.colonydynasty.crowned" + (house.noble ? "_noble" : ""), Texts.person(crowned), house.name).withStyle(ChatFormatting.LIGHT_PURPLE));
            Adoptions.grumble(colony, data, house, crowned);
        }
    }

    // ---- 플레이어의 행동 ----

    public static Result found(ICitizenData citizen, String customName) {
        IColony colony = citizen.getColony();
        DynastyData data = data(colony);
        String key = Citizens.key(colony);
        House current = data.state.houseOf(key);
        if (canNotReplace(data, current)) {
            return Result.fail("already_founded", current.name);
        }
        if (citizen.isChild()) {
            return Result.fail("not_adult", citizen.getName());
        }
        Person ruler = Citizens.person(data, citizen);
        String[] words = citizen.getName().trim().split("\\s+");
        String name = customName != null && !customName.isBlank() ? customName.trim() : words[words.length - 1];
        House house = data.state.found(UUID.randomUUID(), key, ruler, name);
        data.setDirty();
        Stories.tell(level(colony).getServer(), "founded", colony.getName(), ruler.name, house.name);
        announce(colony, Component.translatable("message.colonydynasty.founded", ruler.name, house.name).withStyle(ChatFormatting.LIGHT_PURPLE));
        return Result.ok("founded_self", house.name);
    }

    /** 통치자도 섭정도 없는 왕조만 새 왕조로 바꿀 수 있다. */
    static boolean canNotReplace(DynastyData data, House current) {
        return current != null && (current.ruler != null || data.state.regent(current) != null);
    }

    /** 두 사람이 이미 뜻을 모은 혼인. */
    public static Result marry(ICitizenData first, ICitizenData second) {
        return marry(first, second, null);
    }

    /** matchmaker가 맺어 준 혼인. 두 사람이 가까운 친척이면 그날은 거절할 수 있다. null이면 스스로 정한 혼인이다. */
    public static Result marry(ICitizenData first, ICitizenData second, ServerPlayer matchmaker) {
        return marry(first, second, matchmaker, true);
    }

    /** news가 참이면 혼인을 정착지의 궁정 사건으로 알린다. 왕의 재혼은 궁정이 직접 알리므로 거짓이다. */
    static Result marry(ICitizenData first, ICitizenData second, ServerPlayer matchmaker, boolean news) {
        if (first == second) {
            return Result.fail("marry_self");
        }
        if (first.getColony() != second.getColony()) {
            return Result.fail("marry_colony");
        }
        if (first.isChild() || second.isChild()) {
            return Result.fail("not_adult", (first.isChild() ? first : second).getName());
        }
        IColony colony = first.getColony();
        DynastyData data = data(colony);
        Person a = Citizens.person(data, first);
        Person b = Citizens.person(data, second);
        if (taken(data, first, a) || taken(data, second, b)) {
            return Result.fail("already_married", (taken(data, first, a) ? first : second).getName());
        }
        double kinship = data.state.kinship(a, b);
        // MineColonies처럼 시민끼리는 형제자매를 맺지 않는다. 플레이어의 청혼은 여기를 지나지 않는다
        double closeness = data.state.closeness(a, b);
        if (data.state.direct(a, b) || data.state.siblings(a, b) || closeness >= ModConfig.kinLimit()) {
            return Result.fail("too_close", a.name, b.name, Texts.percent(kinship));
        }
        if (matchmaker != null) {
            // 같은 날에는 몇 번을 물어도 대답이 같다
            long day = Stories.day(matchmaker.server);
            if (new Random((a.id.hashCode() * 31L + b.id.hashCode() * 31L + day) * 0x9E3779B97F4A7C15L).nextDouble() < Kin.refusal(closeness, ModConfig.kinAversion())) {
                return Result.fail("kin_refused", a.name, b.name);
            }
        }
        first.setPartner(second.getId());
        second.setPartner(first.getId());
        first.markDirty(0);
        second.markDirty(0);
        SocialService.jilt(data, a, b);
        data.state.marry(a, b);
        data.setDirty();
        scandal(colony, data, a, b, closeness, matchmaker);
        if (news) {
            CourtService.happened(data, colony, CourtEvent.WEDDING, a, b);
        }
        return kinship > 0 ? Result.ok("married_kin", a.name, b.name, Texts.percent(kinship)) : Result.ok("married", a.name, b.name);
    }

    /** 죽은 사람의 남은 사람: 배우자, 자식, 부모 가운데 살아 있는 어른 첫 사람. 없으면 null. */
    private static Person mourner(DynastyData data, Person dead) {
        List<Person> kin = new java.util.ArrayList<>(data.state.spouses(dead));
        kin.addAll(data.state.childrenOf(dead.id));
        dead.family().map(data.state::person).filter(java.util.Objects::nonNull).forEach(kin::add);
        return kin.stream().filter(p -> p.alive && p.adult && p != dead).findFirst().orElse(null);
    }

    /** 가까운 친척의 혼인에 사람들이 수군거린다. 두 집안은 위신을, 맺어 준 플레이어는 민심을 잃는다. */
    static void scandal(IColony colony, DynastyData data, Person a, Person b, double kinship, ServerPlayer matchmaker) {
        int disgrace = Kin.disgrace(kinship, ModConfig.kinAversion());
        int murmur = Kin.murmur(kinship, ModConfig.kinAversion());
        if (disgrace <= 0) {
            return;
        }
        // 두 집안 각자 자기 집안의 신랑이나 신부를 당사자로 삼는다. 한 집안이면 가족 몫이 큰 쪽이다
        Map<House, Person> parties = new LinkedHashMap<>();
        meetAll(data, colony);
        for (Person person : List.of(a, b)) {
            House house = data.state.house(person.house);
            if (house != null && (!parties.containsKey(house) || data.state.familyShare(person) > data.state.familyShare(parties.get(house)))) {
                parties.put(house, person);
            }
        }
        int shown = 0;
        for (Map.Entry<House, Person> entry : parties.entrySet()) {
            shown = Math.max(shown, lose(colony, data, entry.getKey(), disgrace, true, entry.getValue()));
        }
        Person blamed = matchmaker == null ? null : SocialService.personOf(data, matchmaker);
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            Person person = Citizens.person(data, citizen);
            if (person == a || person == b || citizen.isChild()) {
                continue;
            }
            int hurt = murmur * (data.state.kinship(person, a) > 0 ? 2 : 1);
            person.feel(a, -hurt);
            person.feel(b, -hurt);
            if (blamed != null && person != blamed) {
                SocialService.bond(data, blamed, person).change(-hurt, "reason.colonydynasty.murmur");
            }
        }
        announce(colony, Component.translatable("message.colonydynasty.kin_scandal", a.name, b.name, shown).withStyle(ChatFormatting.GRAY));
        data.setDirty();
    }

    /** 시민이나 플레이어와 이미 결혼했는지. */
    /** 살아 있는 배우자가 있으면 혼인한 것이다. 죽은 배우자는 세지 않는다. */
    static boolean taken(DynastyData data, ICitizenData citizen, Person person) {
        Person spouse = data.state.person(person.partner);
        if (spouse != null && spouse.alive) {
            return true;
        }
        ICitizenData mc = citizen.getPartner();
        if (mc == null) {
            return false;
        }
        Person mcSpouse = data.state.person(((PersonHolder) mc).colonydynasty$getPerson());
        return mcSpouse == null || mcSpouse.alive;
    }

    public static void announce(IColony colony, Component message) {
        // getMessagePlayerEntities에는 정착지 가까이 있는 사람만 들어 있어 멀리 있는 관리자와 시민 플레이어를 더한다
        Set<Player> players = new HashSet<>(colony.getMessagePlayerEntities());
        players.addAll(CourtService.managers(colony));
        DynastyData data = data(colony);
        if (data != null) {
            level(colony).getServer().getPlayerList().getPlayers().stream().filter(p -> Realm.member(data, p.getUUID(), colony)).forEach(players::add);
        }
        Component linked = data == null ? message : Whereabouts.link(data, colony, message);
        for (Player player : players) {
            player.sendSystemMessage(linked);
        }
    }
}

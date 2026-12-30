package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Personality;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/** 입양. 가족 관계로 막지 않는다. 조부모가 손주를, 형이 동생을 데려와도 된다. */
public final class Adoptions {
    private static final Random RANDOM = new Random();
    /** 고아가 따라나설 호감도와, 살아 있는 부모가 아이를 맡길 호감도. */
    private static final int TRUST = 10;
    private static final int CONSENT = 70;
    /** 시민이 고아를 데려오기로 마음먹는 점수. */
    private static final double WILLING = 20;
    /** 입양한 후계자 때문에 잃는 호감도와 위신. */
    private static final int HURT = 8;
    private static final int SHAME = 40;

    /** 아이마다 새 가족을 만날 때까지 남은 틱. 저장하지 않는다. */
    private static final Map<UUID, Long> WAIT = new HashMap<>();

    private Adoptions() {
    }

    static void clear() {
        WAIT.clear();
    }

    /** 돌볼 가족이 없는 아이인지. */
    public static boolean orphan(DynastyData data, ICitizenData citizen) {
        if (!citizen.isChild()) {
            return false;
        }
        Person child = Citizens.person(data, citizen);
        if (child.family().findAny().isPresent()) {
            return data.state.orphan(child);
        }
        // 모드를 넣기 전에 태어난 아이는 MineColonies의 기록에만 부모가 있다
        var parents = citizen.getParents();
        return parents == null || citizen.getColony().getCitizenManager().getCitizens().stream().filter(c -> !c.isChild())
                .noneMatch(c -> c.getName().equals(parents.getA()) || c.getName().equals(parents.getB()));
    }

    /** 플레이어가 이 아이를 입양할 수 없는 이유. 할 수 있으면 null, 보여 주지 않을 일이면 빈 글. */
    static Component obstacle(DynastyData data, Person me, ICitizenData citizen, Person child, Bond bond) {
        if (!citizen.isChild() || child.family().anyMatch(me.id::equals)) {
            return Component.empty();
        }
        for (Person parent : child.family().map(data.state::person).filter(p -> p != null && p.alive && !p.id.equals(me.partner)).toList()) {
            if (parent.player) {
                return why("parent_player", parent.name);
            }
            if (SocialService.opinion(data, me, parent) < CONSENT) {
                return why("parent_consent", parent.name, CONSENT);
            }
        }
        return bond.opinion < TRUST ? why("opinion", TRUST) : null;
    }

    private static Component why(String key, Object... args) {
        return Component.translatable("why.colonydynasty." + key, args);
    }

    /** a와 그 배우자 b가 아이를 입양한다. b는 null이어도 된다. */
    public static void adopt(DynastyData data, ICitizenData citizen, Person child, Person a, Person b) {
        IColony colony = citizen.getColony();
        UUID before = child.house;
        data.state.adopt(child, a, b != null && b.alive ? b : null);
        if (child.house != null && !child.house.equals(before)) {
            // 가문의 아이는 가문의 성을 쓴다
            child.name = child.name.trim().split("\\s+")[0] + " " + data.state.house(child.house).name;
            citizen.setName(child.name);
        }
        for (Person parent : child.guardians().map(data.state::person).filter(Objects::nonNull).toList()) {
            parent.feel(child, 30);
            child.feel(parent, 30);
        }
        citizen.markDirty(0);
        WAIT.remove(child.id);
        data.setDirty();
        boolean kin = data.state.kinship(child, a) > 0;
        DynastyService.announce(colony, Component.translatable("message.colonydynasty." + (kin ? "adopted_kin" : "adopted"), Texts.person(a), Texts.person(child)).withStyle(ChatFormatting.GOLD));
        if (child.house != null) {
            Stories.tell(DynastyService.level(colony).getServer(), "adopted", colony.getName(), a.name, child.name);
        }
    }

    // ---- 시민의 입양 ----

    /** PlayerService.INTERVAL마다 부른다. 아이가 보이는 곳에 있을 때만 시간이 흐른다. */
    static void tick(DynastyData data, IColony colony) {
        if (ModConfig.adoptionDays() <= 0) {
            return;
        }
        for (ICitizenData citizen : List.copyOf(colony.getCitizenManager().getCitizens())) {
            if (!citizen.isChild() || citizen.getEntity().isEmpty() || !orphan(data, citizen)) {
                continue;
            }
            UUID id = Citizens.person(data, citizen).id;
            // 보육원에 있으면 새 가족을 두 배 빨리 만난다
            long left = WAIT.computeIfAbsent(id, k -> pause()) - PlayerService.INTERVAL * (Nursery.at(colony) == null ? 1 : 2);
            if (left <= 0) {
                foster(data, citizen);
                left = pause();
            }
            WAIT.put(id, left);
        }
    }

    private static long pause() {
        return (long) (ModConfig.adoptionDays() * Life.DAY * (0.5 + RANDOM.nextDouble()));
    }

    /** 고아를 가장 데려오고 싶어 하는 시민이 입양한다. 아무도 없으면 false. */
    public static boolean foster(DynastyData data, ICitizenData citizen) {
        Person child = Citizens.person(data, citizen);
        Person best = citizen.getColony().getCitizenManager().getCitizens().stream().filter(c -> !c.isChild()).map(c -> Citizens.person(data, c))
                .filter(p -> !played(data, p.partner)).max(Comparator.comparingDouble(p -> wish(data, p, child))).orElse(null);
        if (best == null || wish(data, best, child) < WILLING) {
            return false;
        }
        adopt(data, citizen, child, best, data.state.person(best.partner));
        return true;
    }

    /** 플레이어의 배우자는 혼자 정하지 않는다. */
    private static boolean played(DynastyData data, UUID partner) {
        Person person = data.state.person(partner);
        return person != null && person.player;
    }

    /** 이 아이를 데려오고 싶은 마음. 피붙이가 먼저고, 자식이 없거나 잃은 사람이 그다음이다. */
    private static double wish(DynastyData data, Person adult, Person child) {
        List<Person> raised = data.state.raisedBy(adult.id);
        double score = 400 * data.state.kinship(adult, child) + Faction.affinity(adult, child) / 3.0;
        score += raised.stream().noneMatch(p -> p.alive) ? raised.isEmpty() ? 12 : 25 : -8 * raised.stream().filter(p -> p.alive && !p.adult).count();
        score += adult.partner == null ? 0 : 10;
        Personality nature = adult.personality();
        return score + (nature == Personality.WARM ? 20 : nature == Personality.PEACEFUL ? 12 : nature == Personality.CRABBY ? -25 : 0);
    }

    // ---- 입양한 후계자 ----

    /** 입양한 사람이 후계자가 되거나 왕좌에 오르면 사람들이 못마땅해한다. 핏줄이 밀려났으면 더 심하다. */
    public static void grumble(IColony colony, DynastyData data, House house, Person chosen) {
        double weight = ModConfig.adoptionBacklash();
        if (chosen == null || weight <= 0 || !data.state.fostered(house, chosen)) {
            return;
        }
        List<Person> passed = data.state.members(house).stream().filter(p -> p.alive && !p.player && p != chosen && !p.id.equals(house.ruler) && house.colony.equals(p.colony) && !data.state.fostered(house, p)).toList();
        weight *= passed.isEmpty() ? 0.5 : 1;
        Person king = house.noble ? null : data.played(Realm.king(colony));
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            Person person = Citizens.person(data, citizen);
            if (citizen.isChild() || person == chosen || chosen.family().anyMatch(person.id::equals)) {
                continue;
            }
            int hurt = (int) Math.round(HURT * weight * (passed.contains(person) ? 3 : 1));
            person.feel(chosen, -hurt);
            if (king != null && person != king) {
                SocialService.bond(data, king, person).change(-hurt, "reason.colonydynasty.adoption");
            }
        }
        int shame = (int) Math.round(SHAME * weight);
        shame = DynastyService.lose(colony, data, house, shame, true);
        DynastyService.announce(colony, Component.translatable("message.colonydynasty." + (passed.isEmpty() ? "adopted_heir" : "adopted_heir_blood"), Texts.person(chosen), house.name, shame).withStyle(ChatFormatting.GRAY));
    }
}

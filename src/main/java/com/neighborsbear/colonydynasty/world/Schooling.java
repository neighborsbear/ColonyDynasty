package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.Habits;
import com.neighborsbear.colonydynasty.core.Trait;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.entity.citizen.Skill;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Youth;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 가문의 아이를 가르친다. 아기, 배우는 시기, 어른의 차례로 자란다. */
public final class Schooling {
    private static final Random RANDOM = new Random();
    /** 스승으로 권하는 시민의 수. */
    private static final int CANDIDATES = 5;
    /** 건너뛰기 한 번에 교육 기간의 몇 분의 일이 지나는지. 다섯 번 건너뛰면 어른이 된다. */
    private static final int HURRY = 5;

    private Schooling() {
    }

    private static Person person(DynastyData data, ICitizenData citizen) {
        return data == null || citizen == null ? null : data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
    }

    // ---- 자라기 ----

    /** 배우는 시기의 아이인지. */
    public static boolean learning(ICitizenData citizen) {
        Person person = citizen == null || citizen.getColony() == null ? null : person(DynastyService.data(citizen.getColony()), citizen);
        return person != null && person.youth != null;
    }

    /** 아기 시절이 끝났다. 가문의 아이라 배우기 시작하면 true, 바로 어른이 될 아이면 false. */
    public static boolean wean(ICitizenData citizen) {
        IColony colony = citizen == null ? null : citizen.getColony();
        DynastyData data = colony == null ? null : DynastyService.data(colony);
        Person person = data == null ? null : Citizens.person(data, citizen);
        if (person == null || person.house == null && !raisedByPlayer(data, person) || ModConfig.youthDays() <= 0) {
            return false;
        }
        person.youth = new Youth();
        data.setDirty();
        // 가문이 없으면 가문 이름 대신 정착지 이름을 쓴다
        String place = person.house != null ? data.state.house(person.house).name : colony.getName();
        DynastyService.announce(colony, Component.translatable("message.colonydynasty.childhood", place, Texts.person(person)).withStyle(style -> style
                .withColor(ChatFormatting.GOLD).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dynasty youth"))));
        return true;
    }

    /** 부모나 양부모 가운데 플레이어가 맡은 사람이 있는지. */
    private static boolean raisedByPlayer(DynastyData data, Person child) {
        return child.family().anyMatch(id -> {
            Person parent = data.state.person(id);
            return parent != null && parent.player;
        });
    }

    /** PlayerService.INTERVAL마다 부른다. 아이가 보이는 곳에 있을 때만 자란다. */
    static void tick(DynastyData data, IColony colony) {
        long total = Math.max(1, ModConfig.youthDays()) * Life.DAY;
        for (ICitizenData citizen : List.copyOf(colony.getCitizenManager().getCitizens())) {
            Person person = citizen.isChild() ? person(data, citizen) : null;
            AbstractEntityCitizen entity = citizen.getEntity().orElse(null);
            if (person == null || person.youth == null || entity == null || !entity.isAlive()) {
                continue;
            }
            data.setDirty();
            if (ModConfig.youthDays() <= 0 || person.youth.time >= total) {
                entity.setIsChild(false);
                citizen.setIsChild(false); // onAdult로 이어진다
                continue;
            }
            Person tutor = tutorOf(data, colony, person);
            study(data, colony, person, tutor != null && present(data, colony, tutor) ? tutor : null, PlayerService.INTERVAL, total);
            happen(data, colony, person, total);
        }
    }

    /** 빙의한 아이가 스스로 배운다. 스승을 정했으면 그 스승과, 아니면 혼자 배운다. 다 자라면 어른이 된다. */
    public static void self(DynastyData data, Person child, long ticks) {
        Youth youth = child.youth;
        IColony colony = child.colony == null ? null : Citizens.byKey(child.colony);
        long total = Math.max(1, ModConfig.youthDays()) * Life.DAY;
        if (ModConfig.youthDays() <= 0 || youth.time >= total) {
            finish(data, colony, child);
            return;
        }
        Person tutor = tutorOf(data, colony, child);
        if (youth.tutor == null) {
            // 스승을 정하지 않았으면 혼자 배운다
            youth.time += ticks;
            if (youth.lesson != null) {
                child.learn(youth.lesson, Youth.gain(child.effective(youth.lesson), ticks, total) * Youth.PLAYER * ModConfig.youthLearning());
            }
        } else if (tutor != null && present(data, colony, tutor)) {
            study(data, colony, child, tutor, ticks, total);
        } else {
            // 스승이 자리에 없으면 시간만 흐른다
            youth.time += ticks;
        }
        if (youth.time >= total) {
            finish(data, colony, child);
        }
    }

    /** 스승이 죽었거나 그 정착지에 없으면 스승을 지우고 알린다. 남은 스승이나 null. */
    private static Person tutorOf(DynastyData data, IColony colony, Person child) {
        Person tutor = data.state.person(child.youth.tutor);
        if (child.youth.tutor != null && (tutor == null || !tutor.alive || !tutor.player && (colony == null || Citizens.find(colony, tutor.id) == null))) {
            child.youth.tutor = null;
            if (colony != null) {
                DynastyService.announce(colony, Component.translatable("message.colonydynasty.tutor_gone", Texts.person(child)).withStyle(ChatFormatting.GRAY));
            }
            tutor = null;
        }
        return tutor;
    }

    /** 다 자라 어른이 되었다. 전수와 버릇 고치기를 판정하고, 배운 재능만큼 플레이어의 능력이 오른다. */
    private static void finish(DynastyData data, IColony colony, Person child) {
        inherit(data, colony, child);
        Skills.grow(child);
        child.youth = null;
        child.adult = true;
        child.epithet = child.nickname();
    }

    /** 플레이어는 아이가 사는 정착지 안에 있어야 가르친다. */
    private static boolean present(DynastyData data, IColony colony, Person tutor) {
        if (!tutor.player) {
            return true;
        }
        if (colony == null) {
            return false;
        }
        Map.Entry<UUID, DynastyData.Role> role = data.roleOf(tutor);
        ServerPlayer player = role == null ? null : Realm.online(DynastyService.level(colony).getServer(), role.getKey());
        return player != null && Citizens.at(player.serverLevel(), player.blockPosition()) == colony;
    }

    private static void study(DynastyData data, IColony colony, Person child, Person tutor, long ticks, long total) {
        Youth youth = child.youth;
        long day = youth.time / Life.DAY;
        youth.time += ticks;
        youth.together += tutor == null ? 0 : ticks;
        if (tutor == null || youth.lesson == null) {
            return;
        }
        child.learn(youth.lesson, Youth.gain(tutor.effective(youth.lesson), ticks, total) * (tutor.player ? Youth.PLAYER : 1) * ModConfig.youthLearning());
        long days = youth.time / Life.DAY - day;
        if (days > 0) {
            if (tutor.player) {
                SocialService.bond(data, tutor, child).change(2, "reason.colonydynasty.tutor");
            }
            takeAfter(colony, child, tutor, Youth.TAKE_AFTER * days * Life.DAY / total);
        }
    }

    static void takeAfter(IColony colony, Person child, Person tutor, double chance) {
        if (child.personality() != tutor.personality() && RANDOM.nextDouble() < chance) {
            child.nature = tutor.personality();
            if (colony != null) {
                DynastyService.announce(colony, Component.translatable("message.colonydynasty.takes_after", Texts.person(child), Texts.person(tutor),
                        Component.translatable("personality.colonydynasty." + child.nature.key())).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** 이웃 나라에 맡겨진 동안 그곳의 통치자에게 배웠다. */
    static void abroad(DynastyData data, IColony colony, Person child, Person ruler, Aptitude lesson, long ticks) {
        long total = Math.max(1, ModConfig.youthDays()) * Life.DAY;
        child.learn(lesson, Youth.gain(ruler.effective(lesson), ticks, total) * ModConfig.youthLearning());
        child.youth.time += ticks;
        takeAfter(colony, child, ruler, Youth.TAKE_AFTER * ticks / total);
        data.setDirty();
    }

    /** 자라는 동안의 일. 왕가의 아이에게만 생기고, 답할 사람이 있고 다른 사건이 없을 때까지 기다린다. */
    private static void happen(DynastyData data, IColony colony, Person child, long total) {
        Youth youth = child.youth;
        if (youth.events >= Youth.EVENTS.length || youth.time < Youth.EVENTS[youth.events] * total) {
            return;
        }
        House throne = data.state.houseOf(Citizens.key(colony));
        if (ModConfig.courtDays() <= 0 || throne == null || !throne.id.equals(child.house)) {
            youth.events++;
        } else if (throne.court == null && !CourtService.judges(colony).isEmpty()) {
            // 한 아이에게 같은 일이 두 번 생기지 않는다
            List<CourtEvent> kinds = new ArrayList<>(Arrays.stream(CourtEvent.values()).filter(event -> event.youth).toList());
            Collections.shuffle(kinds, new Random(child.id.getMostSignificantBits()));
            CourtService.open(data, colony, throne, kinds.get(youth.events++), child);
        }
    }

    /** 어른이 되었다. 배운 재능만큼 능력 레벨이 오르고 별명을 얻는다. */
    static void comeOfAge(ICitizenData citizen, Person person) {
        inherit(DynastyService.data(citizen.getColony()), citizen.getColony(), person);
        for (Skill skill : Skill.values()) {
            double learned = person.learned[Aptitude.ofSkill(skill.name()).ordinal()];
            citizen.getCitizenSkillHandler().incrementLevel(skill, (int) Math.round(learned / 5 * ModConfig.rules().birthLevelMultiplier()));
        }
        citizen.markDirty(0);
        person.epithet = person.nickname();
        person.youth = null;
    }

    // ---- 화면 ----

    /** 이 아이를 어떻게 키울지 정할 수 있는지: 가문을 이끄는 사람과 부모. */
    static boolean raises(DynastyData data, ServerPlayer player, IColony colony, Person child) {
        // 부모는 가문이 없어도 키운다. 가문을 이끄는 사람은 그 가문의 아이를 키운다
        Person me = data.played(player.getUUID());
        if (me != null && child.family().anyMatch(me.id::equals)) {
            return true;
        }
        House led = Realm.led(data, player, colony);
        return child.house != null && led != null && led.id.equals(child.house);
    }

    static List<ICitizenData> children(DynastyData data, ServerPlayer player, IColony colony) {
        return colony.getCitizenManager().getCitizens().stream().filter(c -> c.isChild() && raises(data, player, colony, Citizens.person(data, c)))
                .sorted(Comparator.comparingLong(c -> Citizens.person(data, c).order)).toList();
    }

    /** 스승이 될 만한 사람: 나, 부모, 그 재능이 뛰어난 시민. */
    private static List<Person> tutors(DynastyData data, ServerPlayer player, IColony colony, Person child) {
        if (colony == null) {
            return List.of();
        }
        List<Person> adults = colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild()).map(c -> Citizens.person(data, c))
                .sorted(Comparator.comparing((Person p) -> child.family().noneMatch(p.id::equals)).thenComparingInt(p -> -p.effective(child.youth.lesson))).limit(CANDIDATES).toList();
        List<Person> found = new ArrayList<>();
        // 빙의한 아이 자신은 제 스승이 될 수 없다
        if (!child.id.equals(SocialService.personOf(data, player).id)) {
            found.add(SocialService.personOf(data, player));
        }
        found.addAll(adults);
        return found;
    }

    private static long pupils(DynastyData data, Person tutor) {
        return data.state.people().stream().filter(p -> p.alive && p.youth != null && tutor.id.equals(p.youth.tutor)).count();
    }

    public static List<Act> acts(DynastyData data, ServerPlayer player, IColony colony, Person child) {
        List<Act> acts = new ArrayList<>();
        if (child.youth == null) {
            return acts;
        }
        for (Aptitude aptitude : Aptitude.values()) {
            if (aptitude != child.youth.lesson) {
                acts.add(Act.of("lesson/" + aptitude.key(), null, name(aptitude)));
            }
        }
        if (child.youth.lesson != null) {
            // 빙의한 아이는 스승을 두지 않고 혼자 배울 수 있다
            if (child.id.equals(SocialService.personOf(data, player).id) && child.youth.tutor != null) {
                acts.add(Act.of("alone/", null));
            }
            for (Person tutor : tutors(data, player, colony, child)) {
                if (!tutor.id.equals(child.youth.tutor)) {
                    acts.add(Act.of((tutor.id.equals(SocialService.personOf(data, player).id) ? "teach/" : "tutor/") + tutor.id, pupils(data, tutor) >= Youth.PUPILS ? Act.why("pupils", Youth.PUPILS) : null,
                            tutor.name, tutor.effective(child.youth.lesson), name(child.youth.lesson), Component.translatable("personality.colonydynasty." + tutor.personality().key())));
                }
            }
        }
        // 교육을 아직 고르지 않아도 건너뛸 수 있다. 고르지 않은 채 자라면 교육 없이 어른이 된다
        acts.add(Act.of("hurry/", null, Math.max(1, ModConfig.youthDays()) * Life.DAY / HURRY / Life.DAY));
        for (Trait trait : aims(child, data.state.person(child.youth.tutor))) {
            if (trait != child.youth.aim) {
                acts.add(Act.of((child.has(trait) ? "mend/" : "pass/") + trait.key(), null, Lifestyle.name(trait), (int) Math.round(chance(data, child) * 100)));
            }
        }
        return acts;
    }

    /** 스승이 물려줄 수 있는 버릇과, 고칠 수 있는 아이의 나쁜 버릇. 몸으로 타고나는 것은 가르칠 수 없다. */
    private static List<Trait> aims(Person child, Person tutor) {
        return tutor == null ? List.of() : Trait.HABITS.stream().filter(trait -> child.has(trait) ? trait.worth < 0 : tutor.has(trait)).toList();
    }

    /** 어른이 될 때 고른 특성을 물려받거나 버릇을 고칠 확률. 스승과 친하고 오래 함께 지낼수록 높다. */
    static double chance(DynastyData data, Person child) {
        Person tutor = data.state.person(child.youth.tutor);
        int opinion = tutor == null ? 0 : tutor.player ? SocialService.opinion(data, tutor, child) : Faction.affinity(child, tutor);
        return Habits.teach(opinion, child.youth.together / (double) (Math.max(1, ModConfig.youthDays()) * Life.DAY));
    }

    /** 건너뛰기: 교육 기간의 한 조각만큼 시간이 흐른다. 스승이 있으면 그만큼 배우고, 없으면 시간만 흐른다. 다 자라면 어른이 된다. */
    public static void hurry(DynastyData data, Person child, ICitizenData citizen, long ticks) {
        if (child.youth == null) {
            return;
        }
        if (citizen == null) {
            // 빙의한 자신은 자라는 것을 self가 맡는다. 어른이 되면 PlayerService가 모습을 바꾼다
            self(data, child, ticks);
            return;
        }
        IColony colony = citizen.getColony();
        long total = Math.max(1, ModConfig.youthDays()) * Life.DAY;
        Person tutor = tutorOf(data, colony, child);
        study(data, colony, child, tutor != null && present(data, colony, tutor) ? tutor : null, ticks, total);
        if (child.youth.time >= total) {
            citizen.getEntity().ifPresent(e -> e.setIsChild(false));
            citizen.setIsChild(false); // onAdult로 이어진다
        }
        data.setDirty();
    }

    /** 배우던 특성을 물려받거나 버릇을 고친다. */
    private static void inherit(DynastyData data, IColony colony, Person child) {
        Trait aim = child.youth == null ? null : child.youth.aim;
        if (aim == null || data == null) {
            return;
        }
        boolean mend = child.has(aim);
        boolean works = RANDOM.nextDouble() < chance(data, child);
        if (works && mend) {
            child.lose(aim);
        } else if (works) {
            child.gain(aim);
        }
        if (colony != null) {
            DynastyService.announce(colony, Component.translatable("message.colonydynasty.aim_" + (mend ? "mend" : "pass") + (works ? "" : "_failed"), Texts.person(child), Lifestyle.name(aim)).withStyle(works ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        }
    }

    static Component name(Aptitude aptitude) {
        return Component.translatable("aptitude.colonydynasty." + aptitude.key());
    }

    /** 화면에 있던 버튼인지는 Board가 이미 확인했다. */
    static Result act(DynastyData data, Person child, String act) {
        String value = act.substring(act.indexOf('/') + 1);
        data.setDirty();
        if (act.startsWith("hurry/")) {
            IColony colony = child.colony == null ? null : Citizens.byKey(child.colony);
            ICitizenData citizen = colony == null ? null : Citizens.find(colony, child.id);
            long days = Math.max(1, ModConfig.youthDays()) * Life.DAY / HURRY / Life.DAY;
            hurry(data, child, citizen, Math.max(1, ModConfig.youthDays()) * Life.DAY / HURRY);
            return Result.ok("hurried", child.name, days);
        }
        if (act.startsWith("lesson/")) {
            child.youth.lesson = Aptitude.byKey(value);
            return Result.ok("lesson", child.name, name(child.youth.lesson));
        }
        if (act.startsWith("pass/") || act.startsWith("mend/")) {
            child.youth.aim = Trait.byKey(value);
            return Result.ok("aim", child.name, Lifestyle.name(child.youth.aim), (int) Math.round(chance(data, child) * 100));
        }
        if (act.startsWith("alone/")) {
            child.youth.tutor = null;
            child.youth.aim = null;
            return Result.ok("alone");
        }
        child.youth.tutor = UUID.fromString(value);
        if (child.youth.aim != null && !aims(child, data.state.person(child.youth.tutor)).contains(child.youth.aim)) {
            child.youth.aim = null;
        }
        return Result.ok("tutor", child.name, data.state.person(child.youth.tutor).name);
    }
}

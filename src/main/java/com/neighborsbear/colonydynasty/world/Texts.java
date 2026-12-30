package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.DynastyState;
import com.neighborsbear.colonydynasty.core.Genome;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Rank;
import com.neighborsbear.colonydynasty.core.Trait;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** 채팅에 보여 줄 글. */
public final class Texts {
    private Texts() {
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("text.colonydynasty." + key, args);
    }

    public static MutableComponent rank(Rank rank) {
        return Component.translatable("rank.colonydynasty." + rank.key());
    }

    public static String percent(double value) {
        return String.format(Locale.ROOT, "%.1f%%", value * 100);
    }

    /** 이름. 성별에 따라 색이 다르다. */
    public static MutableComponent person(Person person) {
        ChatFormatting color = !person.alive ? ChatFormatting.DARK_GRAY : person.female ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA;
        return Component.literal(person.name).withStyle(color);
    }

    /** 성인식에서 얻은 별명. */
    static Component epithet(String key) {
        return Component.translatable(Stories.EPITHET + key);
    }

    /** 혈통 특성 목록. 없으면 "평범함". */
    public static Component traits(Person person) {
        MutableComponent line = Component.empty();
        boolean empty = true;
        for (Aptitude aptitude : Aptitude.values()) {
            int grade = person.genome.grade(aptitude);
            if (grade != 0) {
                String key = "trait.colonydynasty." + aptitude.key() + "." + (grade < 0 ? "flaw" : grade);
                append(line, Component.translatable(key).withStyle(grade < 0 ? ChatFormatting.RED : grade == Genome.MAX_GRADE ? ChatFormatting.GOLD : ChatFormatting.GREEN), empty);
                empty = false;
            }
        }
        if (person.genome.pure()) {
            append(line, Component.translatable("trait.colonydynasty.pure").withStyle(ChatFormatting.GOLD), empty);
            empty = false;
        }
        return empty ? text("no_traits").withStyle(ChatFormatting.GRAY) : line;
    }

    /** MCA에서 온 특성. 없으면 null. */
    static Component nature(Set<Trait> traits) {
        MutableComponent line = Component.empty();
        boolean first = true;
        for (Trait trait : traits) {
            append(line, Component.translatable("nature.colonydynasty." + trait.key()).withStyle(style -> style.withHoverEvent(
                    new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("nature.colonydynasty." + trait.key() + ".tip")))), first);
            first = false;
        }
        return first ? null : text("nature", line);
    }

    private static void append(MutableComponent line, Component part, boolean first) {
        if (!first) {
            line.append(", ");
        }
        line.append(part);
    }

    static MutableComponent button(String key, String command) {
        return Component.literal(" [").append(text(key)).append("]").withStyle(style -> style.withColor(ChatFormatting.YELLOW)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    /** 한 사람의 혈통. */
    public static List<Component> profile(DynastyState state, Person person) {
        return profile(state, person, null);
    }

    /** 한 사람의 혈통. citizenPartner는 시민의 짝 이름이다. 가계도에 살아 있는 배우자가 없을 때 그 이름을 배우자로 보인다. */
    public static List<Component> profile(DynastyState state, Person person, String citizenPartner) {
        List<Component> lines = new ArrayList<>();
        lines.add(text("profile", person(person)).withStyle(ChatFormatting.GOLD));
        lines.add(sexAndAge(state, person));
        // 혼인 상태는 성별과 나이 바로 다음에 둔다
        lines.addAll(marriage(state, person, citizenPartner));
        House house = state.house(person.house);
        if (house != null) {
            lines.add(text("profile_house", house.name, person.houseGeneration));
        }
        if (person.epithet != null) {
            lines.add(text("profile_epithet", epithet(person.epithet)));
        }
        MutableComponent aptitudes = Component.empty();
        boolean first = true;
        for (Aptitude aptitude : Aptitude.values()) {
            append(aptitudes, Component.translatable("aptitude.colonydynasty." + aptitude.key()).append(" " + person.effective(aptitude)), first);
            first = false;
        }
        lines.add(aptitudes);
        lines.add(text("presence", person.charisma(), (int) person.influence));
        lines.add(text("profile_traits", traits(person)));
        List<Person> parents = person.parents().map(state::person).filter(p -> p != null).toList();
        if (!parents.isEmpty()) {
            lines.add(text("profile_parents", names(parents)));
        }
        List<Person> guardians = person.guardians().map(state::person).filter(p -> p != null).toList();
        if (!guardians.isEmpty()) {
            lines.add(text("profile_guardians", names(guardians)));
        }
        Person betrothed = state.person(person.betrothed);
        if (betrothed != null) {
            lines.add(text("profile_betrothed", person(betrothed)));
        }
        List<Person> children = state.childrenOf(person.id);
        if (!children.isEmpty()) {
            lines.add(text("profile_children", names(children)));
        }
        List<Person> wards = state.wardsOf(person.id);
        if (!wards.isEmpty()) {
            lines.add(text("profile_wards", names(wards)));
        }
        return lines;
    }

    /** 성별과, 태어나서 지금까지 산 날. */
    static Component sexAndAge(DynastyState state, Person person) {
        String key = !person.alive ? "deceased" : !person.adult ? (person.youth == null ? "baby" : "child") : Life.elder(person, ModConfig.citizenDays(), ModConfig.lifeSpread()) ? "elder" : "adult";
        return text("sex_age", text(person.female ? "female" : "male"), person.days(state.now), text(key));
    }

    /**
     * 혼인 상태, 살아 있는 배우자, 전 배우자 줄. 어른에게만 보인다.
     * 죽은 배우자는 전 배우자 줄에 고인으로 나온다. 지금의 배우자로 다시 혼인한 사람은 전 배우자에 넣지 않는다.
     */
    public static List<Component> marriage(DynastyState state, Person person, String citizenPartner) {
        List<Component> lines = new ArrayList<>();
        if (!person.adult) {
            return lines;
        }
        List<Person> living = state.spouses(person).stream().filter(p -> p.alive).toList();
        Set<UUID> current = new HashSet<>();
        living.forEach(p -> current.add(p.id));
        boolean spouse = !living.isEmpty() || citizenPartner != null;
        // 끝난 혼인. 기록에 없는 죽은 배우자는 사별로 덧붙인다
        List<Person.Past> past = new ArrayList<>(person.past);
        Set<UUID> recorded = new HashSet<>();
        person.past.forEach(entry -> recorded.add(entry.id()));
        for (Person dead : state.spouses(person)) {
            if (!dead.alive && !recorded.contains(dead.id)) {
                past.add(new Person.Past(dead.id, dead.name, true, false));
                recorded.add(dead.id);
            }
        }
        String status;
        if (spouse) {
            // 재혼은 끝난 혼인 뒤에 다시 맺은 살아 있는 배우자가 있을 때다
            boolean again = living.stream().anyMatch(one -> person.again.contains(one.id));
            status = again ? "marriage_again" : "marriage_married";
        } else if (!past.isEmpty()) {
            status = past.get(past.size() - 1).widowed() ? "marriage_widowed" : "marriage_divorced";
        } else {
            status = "marriage_single";
        }
        lines.add(text(status).withStyle(ChatFormatting.DARK_GREEN));
        if (spouse) {
            MutableComponent names = Component.empty();
            boolean first = true;
            for (Person one : living) {
                append(names, person(one), first);
                first = false;
            }
            if (citizenPartner != null && living.isEmpty()) {
                append(names, Component.literal(citizenPartner), true);
            }
            lines.add(text("marriage_spouses", names));
        }
        MutableComponent formerly = Component.empty();
        boolean first = true;
        for (Person.Past entry : past) {
            if (current.contains(entry.id())) {
                continue;
            }
            Person old = state.person(entry.id());
            boolean gone = entry.widowed() || old != null && !old.alive;
            List<Component> tags = new ArrayList<>();
            if (!entry.widowed()) {
                tags.add(text("past_divorced"));
            }
            if (gone) {
                tags.add(text("past_dead"));
            }
            MutableComponent item = Component.literal(entry.name());
            if (!tags.isEmpty()) {
                MutableComponent tagged = Component.empty();
                boolean firstTag = true;
                for (Component tag : tags) {
                    append(tagged, tag, firstTag);
                    firstTag = false;
                }
                item.append("(").append(tagged).append(")");
            }
            append(formerly, item, first);
            first = false;
        }
        if (!first) {
            lines.add(text("marriage_past", formerly));
        }
        return lines;
    }

    private static Component names(List<Person> people) {
        MutableComponent line = Component.empty();
        for (int i = 0; i < people.size(); i++) {
            append(line, person(people.get(i)), i == 0);
        }
        return line;
    }

    /** 왕조 현황. */
    public static List<Component> overview(IColony colony, DynastyState state, House house) {
        List<Component> lines = new ArrayList<>();
        Rank rank = house.rank();
        lines.add(text(house.noble ? "overview_noble" : "overview", house.name, rank(rank), colony.getName()).withStyle(ChatFormatting.GOLD));
        lines.add(rank.next() == null ? text("prestige_max", house.prestige) : text("prestige", house.prestige, rank.next().prestige, rank(rank.next())));
        Person ruler = state.person(house.ruler);
        Person regent = state.regent(house);
        lines.add(regent != null ? text("regent", person(regent)) : ruler == null ? text("no_ruler").withStyle(ChatFormatting.RED) : text("ruler", person(ruler), house.reigns));
        Person heir = state.heir(house);
        lines.add(heir == null ? text("no_heir").withStyle(ChatFormatting.RED) : text("heir", person(heir)));
        lines.add(text("law", Component.translatable("law.colonydynasty." + house.law.key())));
        lines.add(text("bonus", percent(rank.learning), rank.birthLevels));
        lines.add(text("members", state.members(house).stream().filter(p -> p.alive).count()).append(button("show", "/dynasty members")));
        String king = colony.getPermissions().getOwnerName();
        lines.add(text("king", king == null ? "?" : king).append(button("realm", "/dynasty realm")));
        return lines;
    }

    /** 살아 있는 가문 사람을 대수 순서로 보여 준다. */
    public static List<Component> members(IColony colony, DynastyState state, House house) {
        List<Component> lines = new ArrayList<>();
        lines.add(text("members_title", house.name).withStyle(ChatFormatting.GOLD));
        for (Person person : state.members(house)) {
            if (!person.alive) {
                continue;
            }
            MutableComponent line = text("member", person.houseGeneration, person(person));
            if (person.id.equals(house.ruler)) {
                line.append(" ").append(text("ruler_mark").withStyle(ChatFormatting.GOLD));
            }
            ICitizenData citizen = Citizens.find(colony, person.id);
            if (citizen != null) {
                line.append(button("inspect", "/dynasty inspect " + citizen.getId()));
                if (!person.id.equals(house.ruler)) {
                    line.append(button("choose_heir", "/dynasty heir " + citizen.getId()));
                }
            } else {
                line.append(" ").append(text("away").withStyle(ChatFormatting.GRAY));
            }
            lines.add(line);
        }
        return lines;
    }

    /** 호감도 기록. 새것부터, 한 줄마다 언제 얼마나 바뀌었는지, 그 뒤의 호감도와 까닭을 적는다. */
    static List<Component> opinionLog(Bond bond) {
        List<Component> lines = new ArrayList<>();
        if (bond.notes.isEmpty()) {
            lines.add(Component.translatable("gui.colonydynasty.opinion_log.none"));
            return lines;
        }
        for (int i = bond.notes.size() - 1; i >= 0; i--) {
            Bond.Note note = bond.notes.get(i);
            long ago = Bond.clock - note.day();
            Component when = ago <= 0 ? Component.translatable("gui.colonydynasty.opinion_log.today") : Component.translatable("gui.colonydynasty.opinion_log.days", ago);
            Component why = Component.translatable(note.why());
            if (note.times() > 1) {
                why = Component.translatable("gui.colonydynasty.opinion_log.times", why, note.times());
            }
            Component amount = Component.literal(signed(note.amount())).withStyle(note.amount() > 0 ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_RED);
            lines.add(Component.translatable("gui.colonydynasty.opinion_log.line", when, amount, signed(note.after()), why));
        }
        return lines;
    }

    private static String signed(int value) {
        return (value > 0 ? "+" : "") + value;
    }
}

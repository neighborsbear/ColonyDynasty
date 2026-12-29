package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.platform.ModConfig;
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
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
        List<Component> lines = new ArrayList<>();
        lines.add(text("profile", person(person)).withStyle(ChatFormatting.GOLD));
        lines.add(sexAndAge(state, person));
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
        List<Person> spouses = state.spouses(person);
        if (!spouses.isEmpty()) {
            lines.add(text("profile_partner", names(spouses)));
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
        int stage = person.stage(Math.max(1, ModConfig.youthDays()) * Life.DAY);
        String key = !person.alive ? "deceased" : stage == 1 ? "baby" : stage != 0 ? "child" : Life.elder(person, ModConfig.citizenDays(), ModConfig.lifeSpread()) ? "elder" : "adult";
        return text("sex_age", text(person.female ? "female" : "male"), person.days(state.now), text(key));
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
}

package com.neighborsbear.colonydynasty.world;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import java.util.Locale;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.entity.citizen.Skill;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Policy;
import com.neighborsbear.colonydynasty.core.Service;
import com.neighborsbear.colonydynasty.core.Trait;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 플레이어의 마인콜로니 능력 레벨. 살면서 오르고, 그 시민으로 살거나 돌아갈 때 이어지며, 정착지의 일을 돕는다. */
public final class Skills {
    private static final int MOST = 99;
    /** 정착지마다 플레이어의 능력이 주는 도움(재능마다 0~1). */
    private static final Map<String, double[]> HELP = new HashMap<>();

    private Skills() {
    }

    /** 정착지에 주는 도움을 잊는다. 다음 차례에 다시 센다. */
    public static void clear() {
        HELP.clear();
    }

    /** 이 사람의 능력 레벨. 처음이면 재능에 맞춰 정한다. */
    public static Map<String, Double> of(Person person) {
        if (person.skills.isEmpty()) {
            for (Skill skill : Skill.values()) {
                person.skills.put(skill.name(), 1 + Math.max(0, person.effective(Aptitude.ofSkill(skill.name()))) / 10.0);
            }
        }
        return person.skills;
    }

    /** 어린 시절 배운 재능만큼 능력 레벨을 올린다. 처음이면 재능에 맞춰 정하므로 그 값이 이미 배운 것을 담고 있어 더하지 않는다. */
    public static void grow(Person person) {
        if (person.skills.isEmpty()) {
            of(person);
            return;
        }
        for (Skill skill : Skill.values()) {
            String key = skill.name();
            int levels = (int) Math.round(person.learned[Aptitude.ofSkill(key).ordinal()] / 5 * ModConfig.rules().birthLevelMultiplier());
            person.skills.put(key, Math.min(MOST, person.skills.getOrDefault(key, 1.0) + levels));
        }
    }

    /** 시민이던 때의 레벨을 플레이어가 이어받는다. */
    static void take(Person person, ICitizenData citizen) {
        for (Skill skill : Skill.values()) {
            person.skills.put(skill.name(), (double) citizen.getCitizenSkillHandler().getLevel(skill));
        }
    }

    /** 플레이어이던 때의 레벨을 시민이 이어받는다. */
    static void give(Person person, ICitizenData citizen) {
        Map<String, Double> levels = of(person);
        for (Skill skill : Skill.values()) {
            citizen.getCitizenSkillHandler().incrementLevel(skill, levels.get(skill.name()).intValue() - citizen.getCitizenSkillHandler().getLevel(skill));
        }
        citizen.markDirty(0);
        person.skills.clear();
    }

    /** 그 능력을 쓰는 일을 했다. 레벨이 높을수록 더디게 오른다. */
    public static void practice(ServerPlayer player, Skill skill, double amount) {
        DynastyData data = DynastyData.get(player.server);
        Person person = data.played(player.getUUID());
        if (person == null) {
            return;
        }
        double before = of(person).get(skill.name());
        double after = Math.min(MOST, before + amount * (1 + person.effective(Aptitude.ofSkill(skill.name())) / 100.0) / (20 + before * 6));
        person.skills.put(skill.name(), after);
        if ((int) after > (int) before) {
            player.displayClientMessage(Component.translatable("message.colonydynasty.skill_up", name(skill), (int) after).withStyle(ChatFormatting.GREEN), true);
            data.setDirty();
            if (Aptitude.ofSkill(skill.name()) == Aptitude.MIGHT) {
                PlayerService.refresh(player);
            }
        }
    }

    static Component name(Skill skill) {
        return Component.translatable("com.minecolonies.coremod.gui.citizen.skills." + skill.name().toLowerCase(Locale.ROOT));
    }

    static List<Skill> of(Aptitude aptitude) {
        return Arrays.stream(Skill.values()).filter(skill -> Aptitude.ofSkill(skill.name()) == aptitude).toList();
    }

    /** 능력 레벨의 평균(0~1). */
    static double trained(Person person, Aptitude aptitude) {
        Map<String, Double> levels = of(person);
        return of(aptitude).stream().mapToDouble(skill -> levels.get(skill.name())).average().orElse(0) / MOST;
    }

    /** 재능과 레벨을 합친 솜씨(0~1). */
    public static double merit(Person person, Aptitude aptitude) {
        return person == null ? 0 : (Math.max(0, Math.min(100, person.effective(aptitude))) / 100.0 + trained(person, aptitude)) / 2;
    }

    /** 이 플레이어 자신의 솜씨. 맡은 사람이 없으면 0이다. */
    public static double merit(ServerPlayer player, Aptitude aptitude) {
        return merit(DynastyData.get(player.server).played(player.getUUID()), aptitude);
    }

    // ---- 정착지를 돕는다 ----

    /** PlayerService.INTERVAL마다 부른다. 왕과, 그 정착지의 사람으로 사는 플레이어 가운데 가장 뛰어난 솜씨가 정착지를 돕는다. */
    static void tick(DynastyData data) {
        HELP.clear();
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            if (DynastyService.level(colony) != null) {
                UUID king = Realm.king(colony);
                help(Citizens.key(colony), king == null ? null : data.played(king));
            }
        }
        for (UUID player : data.roles.keySet()) {
            Person person = data.played(player);
            if (person != null && person.colony != null) {
                help(person.colony, person);
            }
        }
    }

    private static void help(String colony, Person person) {
        if (person != null && person.adult) {
            double[] help = HELP.computeIfAbsent(colony, k -> new double[Aptitude.COUNT]);
            for (Aptitude aptitude : Aptitude.values()) {
                help[aptitude.ordinal()] = Math.max(help[aptitude.ordinal()], merit(person, aptitude));
            }
        }
    }

    /** 플레이어의 솜씨가 이 정착지에 주는 도움(0~1). */
    public static double help(IColony colony, Aptitude aptitude) {
        double[] help = colony == null ? null : HELP.get(Citizens.key(colony));
        return help == null ? 0 : help[aptitude.ordinal()];
    }

    /** 시민의 특성과 플레이어의 기예를 더한 일솜씨. making이면 만들거나 짓는 일이다. */
    public static int work(ICitizenData citizen, int level, boolean making) {
        Person person = person(citizen);
        double more = making ? 12 * help(citizen.getColony(), Aptitude.FINESSE) : 0;
        if (person != null) {
            more += person.has(Trait.DILIGENT) ? 8 : person.has(Trait.LAZY) ? -8 : 0;
            more += person.has(Trait.NIGHT_OWL) ? citizen.getColony().getWorld().isDay() ? -4 : 8 : 0;
        }
        return more == 0 ? level : Math.max(1, Math.min(Math.max(MOST, level), level + (int) Math.round(more)));
    }

    /** 시민의 특성과 플레이어의 기지를 더한 행복(0~10). */
    public static double mood(ICitizenData citizen, double happiness) {
        Person person = person(citizen);
        double mood = happiness + help(citizen.getColony(), Aptitude.WIT);
        if (person != null && !citizen.isChild()) {
            if (citizen.getJob() == null) {
                // 부지런한 사람은 일이 없으면 못 견디고, 게으른 사람은 좋아한다
                mood += person.has(Trait.DILIGENT) ? -1.5 : person.has(Trait.LAZY) ? 0.5 : 0;
            }
            mood += person.has(Trait.RAIN_LOVER) && citizen.getColony().getWorld() != null && citizen.getColony().getWorld().isRaining() ? 1.5 : 0;
            mood += person.has(Trait.STEADFAST) && mood < 6 ? (6 - mood) * 0.6 : 0;
        }
        mood += policy(citizen);
        return Math.max(0, Math.min(10, mood));
    }

    /** 제도가 행복에 주는 몫. 정착지 왕의 세금이 모든 시민에게 주고, 징집과 총동원제는 징집된 사람과 그 정착지의 나머지 어른에게 준다. 화면을 그릴 때마다 불리므로 가볍게 센다. */
    private static double policy(ICitizenData citizen) {
        IColony colony = citizen.getColony();
        ServerLevel level = colony == null ? null : DynastyService.level(colony);
        if (level == null) {
            return 0;
        }
        WorldData data = WorldData.get(level.getServer());
        UUID king = Realm.king(colony);
        double tax = king == null ? 0 : data.policy(king).tax().mood;
        Person person = person(citizen);
        long today = Stories.day(level.getServer());
        Policy.Draft draft = person == null ? null : data.drafted.get(person.id);
        boolean drafted = draft != null && draft.until() > today;
        boolean settlement = !citizen.isChild() && data.drafting.getOrDefault(Citizens.key(colony), 0L) > today;
        return tax + Service.draftMood(drafted, drafted && draft.whole(), settlement);
    }

    private static Person person(ICitizenData citizen) {
        IColony colony = citizen == null ? null : citizen.getColony();
        DynastyData data = colony == null ? null : DynastyService.data(colony);
        return data == null ? null : data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
    }
}

package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Kin;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.CourtEvent;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Personality;
import com.neighborsbear.colonydynasty.core.Trait;
import com.neighborsbear.colonydynasty.core.Whim;
import com.neighborsbear.colonydynasty.platform.Body;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

/** 시민이 성격대로 스스로 벌이는 일. 시민끼리의 마음이 달라지고, 그 마음은 파벌로 이어진다. */
public final class Whims {
    private static final Random RANDOM = new Random();
    /** 이만큼 좋아하거나 싫어하면 가까운 사람, 껄끄러운 사람으로 보여 준다. */
    private static final int CLOSE = 35;
    /** 서로 이만큼 좋아하면 혼인을 바란다. */
    private static final int LOVE = 50;
    /** 이보다 멀리 있는 사람은 찾아가지 않는다. */
    private static final double WALK = 64;

    /** 정착지마다 다음 일까지 남은 틱. 저장하지 않는다. */
    private static final Map<String, Long> WAIT = new HashMap<>();
    /** 특성을 몸에 반영한 시민. */
    private static final Map<Entity, Object> SHAPED = new WeakHashMap<>();

    private Whims() {
    }

    static void clear() {
        WAIT.clear();
        SHAPED.clear();
    }

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(DynastyData data, IColony colony) {
        shape(data, colony);
        if (ModConfig.whimDays() <= 0 || CourtService.managers(colony).isEmpty()) {
            return;
        }
        String key = Citizens.key(colony);
        long left = WAIT.computeIfAbsent(key, k -> pause() / 2) - PlayerService.INTERVAL;
        // 밤이거나 습격을 받는 동안에는 때를 기다린다
        if (left <= 0 && DynastyService.level(colony).isDay() && !colony.getRaiderManager().isRaided()) {
            happen(data, colony);
            left = pause();
        }
        WAIT.put(key, left);
    }

    private static long pause() {
        return (long) (ModConfig.whimDays() * Life.DAY * (0.6 + 0.8 * RANDOM.nextDouble()));
    }

    /** 타고난 특성을 몸에 반영한다. */
    private static void shape(DynastyData data, IColony colony) {
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            AbstractEntityCitizen entity = citizen.getEntity().orElse(null);
            Person person = entity == null ? null : data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
            if (person == null || !data.looks.containsKey(person.id)) {
                continue;
            }
            Set<Trait> traits = Looks.traits(data, person);
            Object now = List.of(traits, person.personality(), entity.level().isDay(), entity.level().isRaining());
            if (!now.equals(SHAPED.put(entity, now))) {
                Body.nature(entity, traits, person.personality());
            }
        }
    }

    // ---- 가까운 사람 ----

    private static List<Person> adults(DynastyData data, IColony colony) {
        return colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild()).map(c -> Citizens.person(data, c)).toList();
    }

    /** 이 사람이 가장 좋아하는 사람과 가장 싫어하는 사람. */
    static List<Component> circle(DynastyData data, IColony colony, Person person) {
        List<Component> lines = new ArrayList<>();
        List<Person> others = adults(data, colony).stream().filter(p -> p != person && !p.id.equals(person.partner)).toList();
        others.stream().max(Comparator.comparingInt(p -> Faction.affinity(person, p))).filter(p -> Faction.affinity(person, p) >= CLOSE)
                .ifPresent(p -> lines.add(Component.translatable("text.colonydynasty.friend", Texts.person(p))));
        others.stream().min(Comparator.comparingInt(p -> Faction.affinity(person, p))).filter(p -> Faction.affinity(person, p) <= -CLOSE)
                .ifPresent(p -> lines.add(Component.translatable("text.colonydynasty.foe", Texts.person(p))));
        return lines;
    }

    // ---- 일이 벌어진다 ----

    private static void happen(DynastyData data, IColony colony) {
        List<ICitizenData> ready = colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild() && c.getEntity().isPresent()
                && !c.getEntity().get().getCitizenSleepHandler().isAsleep()).toList();
        if (!ready.isEmpty()) {
            Person actor = Citizens.person(data, ready.get(RANDOM.nextInt(ready.size())));
            List<Whim> whims = Whim.of(actor.personality());
            act(data, colony, actor, whims.get(RANDOM.nextInt(whims.size())));
        }
    }

    /** actor가 whim을 벌인다. 할 수 없으면 비슷한 다른 일을 한다. 무슨 일이 있었는지 돌려준다. 아무 일도 없었으면 null. */
    public static Component act(DynastyData data, IColony colony, Person actor, Whim whim) {
        List<Person> others = new ArrayList<>(adults(data, colony));
        others.remove(actor);
        Component news = others.isEmpty() ? null : switch (whim) {
            case BEFRIEND -> befriend(actor, others);
            case PRANK -> prank(actor, pick(others));
            case QUARREL -> quarrel(data, colony, actor, others);
            case MEND -> mend(actor, others);
            case CRUSH -> crush(data, colony, actor, others);
            case COVET -> covet(data, colony, actor, others);
            case FRET -> fret(data, colony, actor, others);
            case NEWS -> news(data, colony, actor, others);
            case GIFT -> gift(data, colony, actor, others);
            case GLOOM -> gloom(actor, others);
            case NAP -> nap(actor, pick(others));
        };
        if (news == null) {
            return null;
        }
        data.setDirty();
        if (ModConfig.whimMessages()) {
            Component linked = Whereabouts.link(data, colony, news.copy().withStyle(ChatFormatting.GRAY));
            CourtService.managers(colony).forEach(player -> player.sendSystemMessage(linked));
        }
        return news;
    }

    private static <T> T pick(List<T> list) {
        return list.get(RANDOM.nextInt(list.size()));
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("whim.colonydynasty." + key, args);
    }

    /** 서로의 마음이 달라지고, 가까이 있으면 찾아간다. */
    private static void both(Person a, Person b, int amount, ParticleOptions mood) {
        a.feel(b, amount);
        b.feel(a, amount);
        visit(a, b, mood);
    }

    private static void visit(Person actor, Person host, ParticleOptions mood) {
        IColony colony = Citizens.byKey(actor.colony);
        ICitizenData one = colony == null ? null : Citizens.find(colony, actor.id);
        ICitizenData two = colony == null ? null : Citizens.find(colony, host.id);
        AbstractEntityCitizen from = one == null ? null : one.getEntity().orElse(null);
        AbstractEntityCitizen to = two == null ? null : two.getEntity().orElse(null);
        // 지키는 사람은 자리를 비우지 않는다
        if (from != null && to != null && from.level() == to.level() && from.distanceToSqr(to) < WALK * WALK && (one.getJob() == null || !one.getJob().isGuard())) {
            Followers.visit(actor.id, to, mood);
        }
    }

    private static Component befriend(Person actor, List<Person> others) {
        // 이미 아주 친하거나 꺼리는 사람보다 그럭저럭 맞는 사람과 가까워진다
        List<Person> open = others.stream().filter(p -> Faction.affinity(actor, p) > -20 && actor.feelings.getOrDefault(p.id, 0) < 40).toList();
        Person friend = pick(open.isEmpty() ? others : open);
        both(actor, friend, actor.personality() == Personality.SHY ? 30 : 18, ParticleTypes.HAPPY_VILLAGER);
        return text("befriend." + (1 + RANDOM.nextInt(3)), actor.name, friend.name);
    }

    private static Component prank(Person actor, Person victim) {
        Personality theirs = victim.personality();
        boolean laughs = theirs.taste(Deed.JOKE) > 0 || theirs.taste(Deed.JOKE) == 0 && theirs != Personality.CRABBY && RANDOM.nextInt(3) > 0;
        if (laughs) {
            both(actor, victim, 15, ParticleTypes.NOTE);
        } else {
            victim.feel(actor, theirs == Personality.SENSITIVE ? -30 : -15);
            visit(actor, victim, ParticleTypes.ANGRY_VILLAGER);
        }
        return text(laughs ? "prank.good" : "prank.bad", actor.name, victim.name);
    }

    private static Component quarrel(DynastyData data, IColony colony, Person actor, List<Person> others) {
        // 우연히 마주친 셋 가운데 가장 마음에 안 드는 사람
        Person foe = java.util.stream.Stream.generate(() -> pick(others)).limit(3).min(Comparator.comparingInt(p -> Faction.affinity(actor, p))).orElseThrow();
        both(actor, foe, foe.personality() == Personality.PEACEFUL ? -8 : -18, ParticleTypes.ANGRY_VILLAGER);
        CourtService.happened(data, colony, CourtEvent.FEUD, actor, foe);

        return text("quarrel." + (1 + RANDOM.nextInt(3)), actor.name, foe.name);
    }

    private static Component mend(Person actor, List<Person> others) {
        Person first = null;
        Person second = null;
        int worst = -CLOSE + 10;
        for (Person a : others) {
            for (Person b : others) {
                int score = (Faction.affinity(a, b) + Faction.affinity(b, a)) / 2;
                if (a != b && score < worst) {
                    worst = score;
                    first = a;
                    second = b;
                }
            }
        }
        if (first == null) {
            return befriend(actor, others);
        }
        both(first, second, 25, ParticleTypes.HAPPY_VILLAGER);
        first.feel(actor, 8);
        second.feel(actor, 8);
        return text("mend", actor.name, first.name, second.name);
    }

    private static Component crush(DynastyData data, IColony colony, Person actor, List<Person> others) {
        ICitizenData me = Citizens.find(colony, actor.id);
        List<Person> single = me == null || DynastyService.taken(data, me, actor) ? List.of() : others.stream().filter(p -> p.female != actor.female
                && data.state.closeness(actor, p) < Kin.NEAR / 4 && !data.state.direct(actor, p) && (p.betrothed == null || p.betrothed.equals(actor.id)) && (actor.betrothed == null || actor.betrothed.equals(p.id)) && !DynastyService.taken(data, Objects.requireNonNull(Citizens.find(colony, p.id)), p)).toList();
        if (single.isEmpty()) {
            return befriend(actor, others);
        }
        // 마음에 둔 사람이 있으면 그 사람을 다시 찾는다
        Person love = single.stream().max(Comparator.comparingInt(p -> Faction.affinity(actor, p))).orElseThrow();
        actor.feel(love, 25);
        boolean mutual = Faction.affinity(love, actor) > -10;
        love.feel(actor, mutual ? 25 : -5);
        visit(actor, love, mutual ? ParticleTypes.HEART : ParticleTypes.SMOKE);
        if (!mutual) {
            return text("crush.bad", actor.name, love.name);
        }
        if (Faction.affinity(actor, love) >= LOVE && Faction.affinity(love, actor) >= LOVE) {
            if (actor.house != null || love.house != null) {
                // 가문 사람의 혼인은 가문이 정한다
                return text("crush.wish", actor.name, love.name);
            }
            if (DynastyService.marry(me, Citizens.find(colony, love.id)).success()) {
                return text("crush.wed", actor.name, love.name);
            }
        }
        return text("crush.good", actor.name, love.name);
    }

    private static Component covet(DynastyData data, IColony colony, Person actor, List<Person> others) {
        House throne = data.state.houseOf(Citizens.key(colony));
        Person heir = throne == null ? null : data.state.heir(throne);
        if (heir == null || heir == actor || !throne.id.equals(actor.house) || actor.id.equals(throne.ruler)) {
            return quarrel(data, colony, actor, others);
        }
        actor.feel(heir, -25);
        Person king = data.played(Realm.king(colony));
        if (king != null && king != actor) {
            SocialService.bond(data, king, actor).change(-6, "reason.colonydynasty.rival");
        }
        return text("covet", actor.name, heir.name);
    }

    private static Component fret(DynastyData data, IColony colony, Person actor, List<Person> others) {
        Faction faction = Offices.faction(data, colony);
        if (faction != null && faction.leader() != actor && !faction.followers().contains(actor) && faction.followers().size() >= 2) {
            return text("fret.faction", actor.name, faction.leader().name);
        }
        Person friend = others.stream().max(Comparator.comparingInt(p -> Faction.affinity(actor, p))).orElseThrow();
        actor.feel(friend, 12);
        visit(actor, friend, ParticleTypes.HAPPY_VILLAGER);
        return text("fret.none", actor.name, friend.name);
    }

    private static Component news(DynastyData data, IColony colony, Person actor, List<Person> others) {
        List<ServerPlayer> managers = CourtService.managers(colony);
        if (managers.isEmpty() || !ModConfig.lands()) {
            return befriend(actor, others);
        }
        return text("news", actor.name, Rumors.pick(pick(managers), RANDOM));
    }

    private static Component gift(DynastyData data, IColony colony, Person actor, List<Person> others) {
        ICitizenData citizen = Citizens.find(colony, actor.id);
        AbstractEntityCitizen entity = citizen == null ? null : citizen.getEntity().orElse(null);
        List<ServerPlayer> friends = entity == null ? List.of() : CourtService.managers(colony).stream().filter(p -> p.isAlive() && p.level() == entity.level()
                && p.distanceToSqr(entity) < WALK * WALK && SocialService.opinion(data, SocialService.personOf(data, p), actor) >= 15).toList();
        if (friends.isEmpty()) {
            return befriend(actor, others);
        }
        ServerPlayer player = pick(friends);
        ItemStack stack = pick(List.of(new ItemStack(Items.COOKIE, 4), new ItemStack(Items.BREAD, 3), new ItemStack(Items.APPLE, 3), new ItemStack(Items.SWEET_BERRIES, 6),
                new ItemStack(Items.HONEY_BOTTLE), new ItemStack(Items.POPPY), new ItemStack(Items.CORNFLOWER), new ItemStack(Items.BAKED_POTATO, 4)));
        Component name = stack.getHoverName();
        int count = stack.getCount();
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        SocialService.bond(data, SocialService.personOf(data, player), actor).change(1, "reason.colonydynasty.whim");
        entity.getLookControl().setLookAt(player);
        return text("gift", actor.name, PlayerService.nameOf(player), name, count);
    }

    private static Component gloom(Person actor, List<Person> others) {
        Person friend = others.stream().max(Comparator.comparingInt(p -> Faction.affinity(p, actor))).orElseThrow();
        if (Faction.affinity(friend, actor) < 20) {
            return text("gloom.alone", actor.name);
        }
        actor.feel(friend, 20);
        visit(friend, actor, ParticleTypes.HEART);
        return text("gloom.friend", actor.name, friend.name);
    }

    private static Component nap(Person actor, Person witness) {
        if (witness.personality() == Personality.STERN || witness.personality() == Personality.CRABBY) {
            witness.feel(actor, -12);
            visit(witness, actor, ParticleTypes.ANGRY_VILLAGER);
            return text("nap.caught", actor.name, witness.name);
        }
        return text("nap.quiet", actor.name, witness.name);
    }
}

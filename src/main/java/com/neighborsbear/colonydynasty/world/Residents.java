package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.compat.McaBridge;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.core.Errand;
import com.neighborsbear.colonydynasty.core.Gift;
import com.neighborsbear.colonydynasty.core.Kin;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Lodger;
import com.neighborsbear.colonydynasty.core.Lines;
import com.neighborsbear.colonydynasty.core.Trait;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Personality;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.core.Residence;
import com.neighborsbear.colonydynasty.platform.Body;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.stream.IntStream;

/** 이웃 사람과의 사이, 그리고 그 마을에서 주민으로 사는 삶. */
public final class Residents {
    /** 통치자가 스스로 자리를 물려줄 만큼의 평판과 믿음. */
    private static final int HEIR_STANDING = 300;
    private static final int HEIR_OPINION = 70;
    static final int RECRUIT = 40;
    private static final Random RANDOM = new Random();

    private Residents() {
    }

    static Residence home(ServerPlayer player) {
        return WorldData.get(player.server).homes.get(player.getUUID());
    }

    // ---- 이웃 사람에게 할 수 있는 일 ----

    static List<Act> folkActs(ServerPlayer player, Land land, Townsman townsman) {
        List<Act> acts = new ArrayList<>();
        if (townsman.lodger) {
            Lodger lodger = Households.lodgerOf(player.server, townsman.guise);
            return lodger == null ? acts : Households.acts(player, lodger);
        }
        DynastyData data = DynastyData.get(player.server);
        Person me = SocialService.personOf(data, player);
        Person other = Lands.meet(player.server, land, townsman);
        Bond bond = SocialService.bond(data, me, other);
        bond.today(Stories.day(player.server));
        Relation relation = land.relation(player.getUUID());
        if (relation.war != null) {
            return acts;
        }
        acts.addAll(Secrets.acts(player, townsman));
        if (Market.trades(townsman.job)) {
            acts.add(Act.of("trade", relation.opinion <= Relation.HOSTILE ? Act.why("land_hates") : null));
        }
        boolean tired = bond.tired(other.personality());
        if (townsman.job == Folk.BANKER) {
            acts.add(Act.of("exchange", relation.opinion <= Relation.HOSTILE ? Act.why("land_hates") : null));
        }
        if (townsman.job == Folk.ADVENTURER) {
            acts.add(Act.of("rumor", Act.need(!Wanderers.heard(player, other.id), "heard")));
        }
        for (Deed deed : List.of(Deed.CHAT, Deed.JOKE, Deed.STORY, Deed.PRAISE)) {
            acts.add(Act.of(deed.key(), Act.need(!tired, "tired")));
        }
        if (Portraits.active() && bond.photoLeave != bond.day) {
            acts.add(Act.of("photo", null));
        }
        acts.add(Act.of("gift", bond.gifted ? Act.why("gifted") : Act.need(!player.getMainHandItem().isEmpty(), "empty_hand")));
        double kinship = data.state.closeness(me, other);
        int wanted = (other.id.equals(me.betrothed) ? Bond.ENGAGE : Bond.PROPOSE) + Kin.aversion(kinship, ModConfig.kinAversion());
        if (me.adult && other.adult && !data.state.direct(me, other)) {
            acts.add(Act.of("flirt", tired ? Act.why("tired") : Act.need(bond.opinion >= Bond.FLIRT, "opinion", Bond.FLIRT)));
            if (townsman.slot != 0) {
                // 플레이어는 여럿과 혼인할 수 있다. 상대는 살아 있는 배우자가 있으면 안 된다
                Person theirs = data.state.person(other.partner);
                acts.add(Act.of("propose", theirs != null && theirs.alive ? Act.why("they_married")
                        : bond.opinion < wanted ? Act.why(kinship > 0 ? "opinion_kin" : "opinion", wanted) : SocialService.contract(player).isEmpty() ? Act.why("contract") : null));
            }
        }
        if (townsman.slot != 0) {
            acts.add(Act.of("recruit", bond.opinion < RECRUIT ? Act.why("opinion", RECRUIT) : room(player)));
        }
        return acts;
    }

    /** 데려올 정착지에 자리가 있는지. */
    private static Component room(ServerPlayer player) {
        IColony colony = colony(player);
        return colony == null ? Act.why("no_colony") : room(colony);
    }

    /** 자리가 있으면 null, 없으면 이유. */
    static Component room(IColony colony) {
        return Act.need(colony.getCitizenManager().getCurrentCitizenCount() < colony.getCitizenManager().getMaxCitizens(), "full");
    }

    /** 왕으로 있는 정착지, 없으면 시민으로 사는 정착지. */
    static IColony colony(ServerPlayer player) {
        List<IColony> own = Nations.colonies(player.server, player.getUUID());
        return own.isEmpty() ? Citizens.home(player) : own.get(0);
    }

    /** 이웃 사람에게 무언가를 한다. 그 사람의 대답을 돌려준다. */
    static Component folkAct(ServerPlayer player, Land land, Townsman townsman, String act) {
        if (act.startsWith("secret_")) {
            return Secrets.act(player, townsman, act);
        }
        if (townsman.lodger) {
            Lodger lodger = Households.lodgerOf(player.server, townsman.guise);
            return lodger == null ? null : Households.act(player, land, townsman, lodger, act);
        }
        DynastyData data = DynastyData.get(player.server);
        Person me = SocialService.personOf(data, player);
        Person other = Lands.meet(player.server, land, townsman);
        Bond bond = SocialService.bond(data, me, other);
        Personality personality = other.personality();
        data.setDirty();
        switch (act) {
            case "photo" -> {
                return Portraits.ask(player, bond, RANDOM);
            }
            case "rumor" -> {
                Wanderers.hear(player, other.id);
                return Rumors.pick(player, RANDOM);
            }
            case "gift" -> {
                ItemStack stack = player.getMainHandItem();
                Trait avoids = SocialService.avoids(Looks.traits(data, other), stack);
                int change = avoids != null ? bond.gift(0, -4, personality) : bond.gift(SocialService.value(stack), Gift.taste(other.id, SocialService.kind(stack)), personality);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                esteem(land, player, change, townsman);
                return avoids != null ? SocialService.say("diet_" + avoids.key(), RANDOM, change) : SocialService.say(change > 4 ? "gift.good" : "gift.bad", Lines.Speaker.CITIZEN, RANDOM, change);
            }
            case "propose" -> {
                // 정착지가 없어도 혼인한다. 배우자는 살던 마을에 그대로 살고, 플레이어의 집이나 정착지로는 따로 데려간다
                SocialService.contract(player).shrink(1);
                bond.change(20, "deed.colonydynasty.propose");
                Households.wed(player, land, townsman, other);
                SocialService.jilt(data, me, other);
                SocialService.wed(data, me, other);
                land.relation(player.getUUID()).change(8);
                Component married = Component.translatable("message.colonydynasty.married", me.name, other.name).withStyle(ChatFormatting.LIGHT_PURPLE);
                IColony colony = colony(player);
                if (colony == null) {
                    player.sendSystemMessage(married);
                } else {
                    DynastyService.announce(colony, married);
                    DynastyService.scandal(colony, data, me, other, data.state.closeness(me, other), player);
                }
                Stories.tell(player.server, "wed_abroad", land.name, me.name, other.name);
                return SocialService.say("propose", RANDOM, 20);
            }
            case "recruit" -> {
                ICitizenData citizen = move(player, land, townsman, other);
                DynastyService.announce(citizen.getColony(), Component.translatable("message.colonydynasty.recruited", other.name, land.name).withStyle(ChatFormatting.GOLD));
                return SocialService.say("recruit", RANDOM, 0);
            }
            default -> {
                Deed deed = Deed.byKey(act);
                int change = bond.talk(deed, personality, 6, RANDOM);
                esteem(land, player, change, townsman);
                return SocialService.say(act + (change > 0 ? ".good" : ".bad"), Lines.Speaker.CITIZEN, RANDOM, change);
            }
        }
    }

    /** 통치자의 마음은 나라의 마음이 된다. */
    private static void esteem(Land land, ServerPlayer player, int change, Townsman townsman) {
        if (townsman.slot == 0) {
            land.relation(player.getUUID()).change(Integer.signum(change) * (Math.abs(change) + 1) / 2);
        }
    }

    /** 이웃 사람이 플레이어의 정착지로 옮겨 와 시민이 된다. */
    private static ICitizenData move(ServerPlayer player, Land land, Townsman townsman, Person person) {
        IColony colony = colony(player);
        ICitizenData citizen = settle(player.server, colony, person);
        if (townsman.guise != null) {
            Wanderers.settle(player.server, townsman.guise);
            townsman.discard();
            return citizen;
        }
        Lands.vacate(player.server, land, townsman.slot, false);
        land.people = Math.max(1, land.people - 1);
        return citizen;
    }

    /** 가계도에 이미 있는 사람이 정착지의 시민이 된다. 정착지의 한가운데에 나타난다. */
    static ICitizenData settle(MinecraftServer server, IColony colony, Person person) {
        DynastyData data = DynastyData.get(server);
        ICitizenData citizen = Citizens.create(colony, person.name, person.female, !person.adult, person.id);
        person.colony = Citizens.key(colony);
        DynastyService.addBirthLevels(citizen, person, data.state, data.state.houseOf(person.colony), ModConfig.rules());
        BlockPos center = colony.getCenter();
        BlockPos pos = Villages.open(DynastyService.level(colony), center.getX() + 3, center.getZ() + 3);
        Citizens.spawn(colony, citizen, pos == null ? center.above() : pos);
        data.setDirty();
        return citizen;
    }

    // ---- 주민으로 살기 ----

    /** 이 이웃에서 주민으로서 할 수 있는 일. */
    static List<Act> homeActs(ServerPlayer player, Land land) {
        List<Act> acts = new ArrayList<>();
        Residence home = home(player);
        Relation relation = land.relation(player.getUUID());
        if (land.ruined || relation.war != null) {
            return acts;
        }
        if (home == null || !home.land.equals(land.id)) {
            Person me = SocialService.personOf(DynastyData.get(player.server), player);
            if (!player.getUUID().equals(land.owner)) {
                // 이미 다른 곳에 살면 어디에서도 옮겨 올 수 없다
                boolean elsewhere = home != null || me.colony != null || !Nations.colonies(player.server, player.getUUID()).isEmpty();
                acts.add(Act.of("join", elsewhere ? Act.why("other_home")
                        : relation.opinion < -10 ? Act.why("land_hates") : Act.need(near(player, land), "far")));
                Residence.Place called = Guilds.called(player, land);
                if (called != null) {
                    acts.add(Act.of("join_called", elsewhere ? Act.why("other_home") : Act.need(near(player, land), "far"), Component.translatable("place.colonydynasty." + called.key())));
                }
            }
            return acts;
        }
        long today = Stories.day(player.server);
        if (home.worked < today) {
            if (home.errand == null) {
                acts.add(Act.of("work", Act.need(near(player, land), "far")));
            } else {
                acts.add(Act.of("deliver", !near(player, land) ? Act.why("far") : Act.need(done(player, home), "errand_open")));
                acts.add(Act.of("skip", null));
            }
        }
        if (ModConfig.playerKings() && !land.start && home.place().ordinal() >= Residence.Place.OFFICER.ordinal()) {
            acts.add(Act.grave("inherit", home.standing < HEIR_STANDING ? Act.why("standing", HEIR_STANDING) : Act.need(relation.opinion >= HEIR_OPINION, "opinion", HEIR_OPINION)));
            acts.add(Act.grave("plot", Act.need(near(player, land), "far"), Texts.percent(chance(player, land, home))));
        }
        acts.add(Act.grave("move_out", null));
        return acts;
    }

    static boolean near(ServerPlayer player, Land land) {
        return player.level().dimension().location().toString().equals(land.dimension) && land.distance(player.getX(), player.getZ()) <= Lands.RADIUS;
    }

    private static double chance(ServerPlayer player, Land land, Residence home) {
        Person me = SocialService.personOf(DynastyData.get(player.server), player);
        return Residence.plot(me.effective(Aptitude.WIT), land.relation(player.getUUID()).opinion, home.place(), land.scale.ordinal());
    }

    private static boolean done(ServerPlayer player, Residence home) {
        Errand errand = home.errand;
        return errand.kind() == Errand.Kind.GATHER ? held(player, item(errand)) >= errand.count() : home.progress >= errand.count();
    }

    static Item item(Errand errand) {
        return BuiltInRegistries.ITEM.stream().filter(i -> BuiltInRegistries.ITEM.getKey(i).toString().equals(errand.item())).findFirst().orElse(Items.BREAD);
    }

    static int held(ServerPlayer player, Item item) {
        return player.getInventory().items.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** 오늘의 일을 적은 글. 없으면 null. */
    static Component errand(ServerPlayer player, Land land, Residence home) {
        Errand errand = home.errand;
        if (errand == null) {
            return null;
        }
        return switch (errand.kind()) {
            case GATHER -> Component.translatable("errand.colonydynasty.gather", item(errand).getDescription(), errand.count(), Math.min(errand.count(), held(player, item(errand))));
            case PATROL -> Component.translatable("errand.colonydynasty.patrol", errand.count(), home.progress);
            case MESSAGE -> {
                String name = IntStream.range(0, 40).filter(i -> land.slot(i).equals(errand.target())).mapToObj(i -> Villages.nameOf(player.server, land, i)).findFirst().orElse("?");
                yield Component.translatable("errand.colonydynasty.message", name, home.progress);
            }
        };
    }

    static Result homeAct(ServerPlayer player, Land land, String act) {
        WorldData data = WorldData.get(player.server);
        DynastyData dynasty = DynastyData.get(player.server);
        Person me = SocialService.personOf(dynasty, player);
        Residence home = home(player);
        Relation relation = land.relation(player.getUUID());
        long today = Stories.day(player.server);
        data.setDirty();
        dynasty.setDirty();
        switch (act) {
            case "join", "join_called" -> {
                Residence.Place called = act.equals("join") ? null : Guilds.called(player, land);
                Residence fresh = new Residence(land.id, today);
                data.homes.put(player.getUUID(), fresh);
                if (called != null) {
                    fresh.standing = called.standing;
                    house(player, land);
                }
                me.colony = land.key();
                relation.change(5);
                Stories.tell(player.server, "moved_in", land.name, me.name);
                return Result.ok("moved_in", land.name);
            }
            case "work" -> {
                List<UUID> folk = Villages.folk(land).stream().filter(t -> !(t instanceof Soldier) && t.slot > 0).map(t -> land.slot(t.slot)).toList();
                home.errand = Errand.of(land.seed ^ player.getUUID().getLeastSignificantBits(), today, folk);
                home.progress = 0;
                return Result.ok("work_given");
            }
            case "deliver" -> {
                if (home.errand.kind() == Errand.Kind.GATHER) {
                    take(player, item(home.errand), home.errand.count());
                }
                return finish(player, land, home);
            }
            case "skip" -> {
                home.errand = null;
                home.worked = today;
                return Result.ok("skipped");
            }
            case "inherit" -> {
                String old = Villages.nameOf(player.server, land, 0);
                Lands.vacate(player.server, land, 0, false);
                reign(player, land);
                Stories.tell(player.server, "inherited_land", land.name, me.name, old);
                return Result.ok("reign", land.name);
            }
            case "plot" -> {
                String old = Villages.nameOf(player.server, land, 0);
                if (RANDOM.nextDouble() < chance(player, land, home)) {
                    Lands.vacate(player.server, land, 0, true);
                    reign(player, land);
                    Stories.tell(player.server, "usurped", land.name, me.name, old);
                    return Result.ok("reign", land.name);
                }
                leave(player, land, false);
                relation.change(-80);
                relation.remember(Relation.Memory.BETRAYED);
                Lands.gossip(data, player.getUUID(), land, -12, null);
                Villages.folk(land).stream().filter(t -> t.job == Folk.GUARD).forEach(t -> t.setTarget(player));
                Stories.tell(player.server, "plot_failed", land.name, me.name, old);
                return Result.fail("plot_failed", land.name);
            }
            case "move_out" -> {
                leave(player, land, true);
                return Result.ok("moved_out", land.name);
            }
            default -> {
                return Result.fail("not_now");
            }
        }
    }

    static void take(ServerPlayer player, Item item, int amount) {
        if (player.getAbilities().instabuild) {
            return;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (amount > 0 && stack.is(item)) {
                int taken = Math.min(amount, stack.getCount());
                stack.shrink(taken);
                amount -= taken;
            }
        }
    }

    /** 일을 끝내고 삯을 받는다. */
    private static Result finish(ServerPlayer player, Land land, Residence home) {
        Residence.Place risen = home.finish(Stories.day(player.server));
        Money.Tender tender = Money.at(player.server, land);
        Money.give(player, Money.emeralds(home.place().wage), tender);
        land.relation(player.getUUID()).change(2);
        land.help();
        WorldData.get(player.server).setDirty();
        if (risen == null) {
            return Result.ok("worked", tender.text(Money.emeralds(home.place().wage)));
        }
        String name = PlayerService.nameOf(player);
        Stories.tell(player.server, "place_" + risen.key(), land.name, name);
        if (risen == Residence.Place.RESIDENT) {
            house(player, land);
        }
        if (risen == Residence.Place.NOBLE) {
            DynastyData data = DynastyData.get(player.server);
            Person me = data.played(player.getUUID());
            if (me.house == null) {
                data.state.foundNoble(UUID.randomUUID(), land.key(), me, McaBridge.playerName(player), data.roles.get(player.getUUID()).mortal, player.getUUID());
                data.setDirty();
            }
        }
        return Result.ok("place_" + risen.key(), land.name);
    }

    /** 집을 받는다. 이제 여기서 다시 깨어난다. 손댈 수 없는 시작 왕국에서는 길드가 그 자리다. */
    private static void house(ServerPlayer player, Land land) {
        BlockPos bed = land.start ? Guilds.bed(player.serverLevel(), land) : null;
        if (bed == null) {
            BlockPos pos = land.plots.stream().filter(p -> p.kind.equals("house") && p.level > 0).findFirst()
                    .map(p -> new BlockPos(p.x + p.width / 2, p.y, p.z - 2)).orElse(player.blockPosition());
            bed = Villages.open(player.serverLevel(), pos.getX(), pos.getZ());
        }
        player.setRespawnPosition(player.level().dimension(), bed == null ? player.blockPosition() : bed, 0, true, false);
    }

    /** 플레이어가 이 이웃의 통치자가 된다. */
    private static void reign(ServerPlayer player, Land land) {
        WorldData data = WorldData.get(player.server);
        data.homes.remove(player.getUUID());
        Wars.take(player.server, land, player.getUUID());
        data.lands.values().stream().filter(l -> land.id.equals(l.liege)).forEach(l -> Wars.take(player.server, l, player.getUUID()));
        land.relation(player.getUUID()).opinion = Math.max(20, land.relation(player.getUUID()).opinion);
        Body.title(player, Component.translatable("message.colonydynasty.new_king"), Component.literal(land.name));
    }

    static void leave(ServerPlayer player, Land land, boolean gently) {
        WorldData.get(player.server).homes.remove(player.getUUID());
        DynastyData data = DynastyData.get(player.server);
        Person me = data.played(player.getUUID());
        if (me != null && land.key().equals(me.colony)) {
            me.colony = null;
            data.setDirty();
        }
        if (!gently) {
            Stories.tell(player.server, "exiled", land.name, PlayerService.nameOf(player));
        }
    }

    /** 사는 마을에서 사람을 죽였다. 평판이 바닥나면 쫓겨난다. */
    static void crime(ServerPlayer player, Land land) {
        Residence home = home(player);
        if (home != null && home.land.equals(land.id)) {
            home.standing -= 40;
            if (home.standing < 0) {
                leave(player, land, false);
                player.sendSystemMessage(Result.fail("exiled", land.name).message());
            }
        }
    }

    // ---- 하루 일이 되는 사건 ----

    /** 플레이어가 괴물을 잡았다. 사는 마을 둘레면 순찰로 친다. */
    public static void onKill(ServerPlayer player, LivingEntity victim) {
        Residence home = home(player);
        if (home == null || home.errand == null || home.errand.kind() != Errand.Kind.PATROL || !(victim instanceof Monster)) {
            return;
        }
        Land land = WorldData.get(player.server).lands.get(home.land);
        if (land != null && land.distance(victim.getX(), victim.getZ()) <= Lands.RADIUS + 32 && home.progress < home.errand.count()) {
            home.progress++;
            WorldData.get(player.server).setDirty();
            player.sendSystemMessage(errand(player, land, home).copy().withStyle(ChatFormatting.GRAY));
        }
    }

    /** 이웃 사람에게 말을 걸었다. 말을 전할 사람이면 일이 끝난다. */
    static void onTalk(ServerPlayer player, Land land, Townsman townsman) {
        Residence home = home(player);
        if (home != null && home.land.equals(land.id) && home.errand != null && home.errand.kind() == Errand.Kind.MESSAGE
                && land.slot(townsman.slot).equals(home.errand.target()) && home.progress == 0) {
            home.progress = 1;
            WorldData.get(player.server).setDirty();
            // 말을 전한 상대와 가까워진다
            DynastyData dynasty = DynastyData.get(player.server);
            SocialService.bond(dynasty, SocialService.personOf(dynasty, player), Lands.meet(player.server, land, townsman)).change(5, "reason.colonydynasty.errand");
            dynasty.setDirty();
            player.sendSystemMessage(Component.translatable("message.colonydynasty.told").withStyle(ChatFormatting.GOLD));
        }
    }

    static List<Component> lines(ServerPlayer player, Land land, Residence home) {
        List<Component> lines = new ArrayList<>();
        Component errand = errand(player, land, home);
        lines.add(errand != null ? errand.copy().withStyle(ChatFormatting.DARK_GREEN)
                : Component.translatable(home.worked >= Stories.day(player.server) ? "text.colonydynasty.rest" : "text.colonydynasty.idle"));
        Residence.Place next = home.place().next();
        MutableComponent place = Component.translatable("place.colonydynasty." + home.place().key());
        lines.add(Component.translatable("text.colonydynasty.home", land.name, place));
        lines.add(next == null ? Component.translatable("text.colonydynasty.standing_max", home.standing)
                : Component.translatable("text.colonydynasty.standing", home.standing, next.standing, Component.translatable("place.colonydynasty." + next.key())));
        lines.add(Component.translatable("text.colonydynasty.home_since", Stories.day(player.server) - home.since));
        return lines;
    }
}

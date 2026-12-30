package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Servant;
import com.neighborsbear.colonydynasty.core.Youth;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 고용인. 유모는 아이를 돌보고, 메이드는 집안을 살피고, 집사는 가문의 일을 챙긴다. */
public final class Servants {
    /** 화면에 권하는 사람 수. */
    private static final int CANDIDATES = 6;
    /** 스승에게 배우는 것에 견준, 유모에게 배우는 정도. 아기 때는 그 절반이다. */
    private static final double SHARE = 0.6;
    /** 낮 동안 머무는 곳에서 이보다 멀어지면 돌아간다. */
    private static final int NEAR = 8;
    /** 메이드의 솜씨가 좋을수록 뒤쪽의 음식을 내온다. */
    private static final List<Item> MEALS = List.of(Items.BREAD, Items.BAKED_POTATO, Items.COOKED_CHICKEN, Items.COOKED_BEEF, Items.GOLDEN_CARROT);

    /** 고용인이 낮 동안 머물 곳. 저장하지 않는다. */
    private static final Map<UUID, BlockPos> POSTS = new HashMap<>();

    private Servants() {
    }

    static void clear() {
        POSTS.clear();
    }

    static boolean any() {
        return !POSTS.isEmpty();
    }

    /** 이 정착지에 있는 그 플레이어의 고용인. */
    static List<ICitizenData> of(DynastyData data, IColony colony, UUID master) {
        return colony.getCitizenManager().getCitizens().stream().filter(c -> {
            Person person = data.state.person(((PersonHolder) c).colonydynasty$getPerson());
            return person != null && person.service != null && master.equals(person.master);
        }).toList();
    }

    private static List<Person> of(DynastyData data, IColony colony, UUID master, Servant role) {
        return of(data, colony, master).stream().map(c -> Citizens.person(data, c)).filter(p -> p.service == role).toList();
    }

    private static double wage(DynastyData data, Person me, Person person, Servant role) {
        return role.wage(SocialService.opinion(data, me, person), person.personality());
    }

    // ---- 화면 ----

    static List<Component> lines(DynastyData data, ServerPlayer player, IColony colony, Servant role) {
        Person me = SocialService.personOf(data, player);
        return of(data, colony, player.getUUID(), role).stream().map(p -> (Component) Component.translatable("text.colonydynasty.servant", p.name, Schooling.name(role.aptitude),
                p.effective(role.aptitude), Money.gold(wage(data, me, p, role)))).toList();
    }

    static List<Person> hired(DynastyData data, ServerPlayer player, IColony colony, Servant role) {
        return of(data, colony, player.getUUID(), role);
    }

    /** 그만두게 하는 버튼과, 솜씨가 좋은 사람부터 고용하는 버튼. */
    static List<Act> acts(DynastyData data, ServerPlayer player, IColony colony, Servant role) {
        Person me = SocialService.personOf(data, player);
        List<Act> acts = new java.util.ArrayList<>();
        of(data, colony, player.getUUID(), role).forEach(p -> acts.add(Act.of("dismiss/" + p.id, null, p.name)));
        colony.getCitizenManager().getCitizens().stream().filter(c -> !c.isChild()).map(c -> Citizens.person(data, c)).filter(p -> p.service == null)
                .sorted(Comparator.comparingInt((Person p) -> -p.effective(role.aptitude))).limit(CANDIDATES)
                .forEach(p -> acts.add(Act.of("hire/" + p.id, null, p.name, p.effective(role.aptitude), Schooling.name(role.aptitude), Money.gold(wage(data, me, p, role)),
                        Component.translatable("personality.colonydynasty." + p.personality().key()))));
        return acts;
    }

    static Result act(DynastyData data, ServerPlayer player, IColony colony, Servant role, String act) {
        ICitizenData citizen = Citizens.find(colony, UUID.fromString(act.substring(act.indexOf('/') + 1)));
        Person person = Citizens.person(data, citizen);
        boolean hire = act.startsWith("hire/");
        if (hire) {
            person.service = role;
            person.master = player.getUUID();
            person.unpaid = 0;
            data.setDirty();
            citizen.markDirty(0);
        } else {
            quit(data, citizen, person);
        }
        return Result.ok(hire ? "hired" : "dismissed", person.name, Component.translatable("servant.colonydynasty." + role.key()));
    }

    private static void quit(DynastyData data, ICitizenData citizen, Person person) {
        person.service = null;
        person.master = null;
        POSTS.remove(person.id);
        data.setDirty();
        citizen.markDirty(0);
    }

    // ---- 시간 ----

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(DynastyData data, IColony colony) {
        for (ICitizenData citizen : List.copyOf(colony.getCitizenManager().getCitizens())) {
            Person person = data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
            if (person == null || person.service == null) {
                continue;
            }
            BlockPos post = person.service == Servant.NURSE ? nurse(data, colony, person) : home(colony, person.master);
            // 정착지의 직업도 가진 사람은 하던 일을 한다
            if (post == null || citizen.getJob() != null || !DynastyService.level(colony).isDay()) {
                POSTS.remove(person.id);
            } else {
                POSTS.put(person.id, post);
            }
        }
    }

    /** 주인의 침대. 없거나 다른 곳이면 null. */
    private static BlockPos home(IColony colony, UUID master) {
        ServerPlayer player = Realm.online(DynastyService.level(colony).getServer(), master);
        BlockPos bed = player == null || player.getRespawnDimension() != colony.getDimension() ? null : player.getRespawnPosition();
        return bed != null && Citizens.at(DynastyService.level(colony), bed) == colony ? bed : null;
    }

    /** 유모가 아이들을 돌본다. 가까이 있을 아이의 자리를 돌려준다. */
    private static BlockPos nurse(DynastyData data, IColony colony, Person nurse) {
        Person me = data.played(nurse.master);
        BlockPos near = null;
        long total = Math.max(1, ModConfig.youthDays()) * Life.DAY;
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            AbstractEntityCitizen entity = citizen.getEntity().orElse(null);
            Person child = !citizen.isChild() || entity == null || me == null ? null : Citizens.person(data, citizen);
            if (child == null || child.family().noneMatch(me.id::equals) && (child.house == null || !child.house.equals(me.house))) {
                continue;
            }
            near = near == null || child.youth == null ? entity.blockPosition() : near;
            // 여럿을 두면 가장 뛰어난 유모에게 배운다
            Person best = of(data, colony, nurse.master, Servant.NURSE).stream().max(Comparator.comparingInt(p -> p.effective(Aptitude.LEARNING))).orElse(nurse);
            if (best != nurse) {
                continue;
            }
            Youth youth = child.youth;
            if (youth == null || youth.tutor == null || youth.lesson == null) {
                Aptitude lesson = youth != null && youth.lesson != null ? youth.lesson : best(nurse);
                child.learn(lesson, Youth.gain(nurse.effective(lesson), PlayerService.INTERVAL, total) * (youth == null ? SHARE / 2 : SHARE) * ModConfig.youthLearning());
            }
            Schooling.takeAfter(colony, child, nurse, Youth.TAKE_AFTER / 2 * PlayerService.INTERVAL / total);
            data.setDirty();
        }
        return near;
    }

    private static Aptitude best(Person person) {
        Aptitude best = Aptitude.LEARNING;
        for (Aptitude aptitude : Aptitude.values()) {
            best = person.effective(aptitude) > person.effective(best) ? aptitude : best;
        }
        return best;
    }

    /** 하루에 한 번 급여를 받고 그날의 일을 한다. 주인이 접속해 있지 않은 날은 급여도 일도 없다. */
    public static void newDay(MinecraftServer server) {
        DynastyData data = DynastyData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            for (IColony colony : List.copyOf(IColonyManager.getInstance().getAllColonies())) {
                List<ICitizenData> hired = DynastyService.level(colony) == null ? List.of() : of(data, colony, player.getUUID());
                double paid = 0;
                for (ICitizenData citizen : hired) {
                    paid += work(data, player, colony, citizen, Citizens.person(data, citizen));
                }
                if (paid > 0) {
                    player.sendSystemMessage(Component.translatable("message.colonydynasty.wages", Money.gold(paid)).withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

    /** 낸 급여를 돌려준다. */
    private static double work(DynastyData data, ServerPlayer player, IColony colony, ICitizenData citizen, Person servant) {
        Person me = SocialService.personOf(data, player);
        Component role = Component.translatable("servant.colonydynasty." + servant.service.key());
        double wage = wage(data, me, servant, servant.service);
        long cost = Math.round(wage * Money.GOLD);
        data.setDirty();
        if (!player.getAbilities().instabuild) {
            if (Money.any(player).purse(player) < cost) {
                servant.unpaid++;
                SocialService.bond(data, me, servant).change(-5, "reason.colonydynasty.unpaid");
                boolean leaves = servant.unpaid >= Servant.PATIENCE;
                player.sendSystemMessage(Component.translatable("message.colonydynasty." + (leaves ? "servant_quit" : "servant_unpaid"), role, Texts.person(servant), Money.gold(wage)).withStyle(ChatFormatting.RED));
                if (leaves) {
                    quit(data, citizen, servant);
                }
                return 0;
            }
            Money.take(player, cost, Money.any(player));
        }
        servant.unpaid = 0;
        SocialService.bond(data, me, servant).change(1, "reason.colonydynasty.wage");
        switch (servant.service) {
            case NURSE -> colony.getCitizenManager().getCitizens().stream().filter(ICitizenData::isChild).map(c -> Citizens.person(data, c)).filter(c -> c.family().anyMatch(me.id::equals)).forEach(c -> {
                // 유모가 내 이야기를 들려준다
                c.feel(servant, 5);
                SocialService.bond(data, me, c).change(1, "reason.colonydynasty.nurse");
            });
            case MAID -> {
                if (Citizens.at(player.serverLevel(), player.blockPosition()) == colony) {
                    Item meal = MEALS.get(Math.min(MEALS.size() - 1, servant.effective(Servant.MAID.aptitude) / 20));
                    Money.put(player, List.of(new ItemStack(meal, 3)));
                    player.sendSystemMessage(Component.translatable("message.colonydynasty.maid", Texts.person(servant), new ItemStack(meal).getHoverName()).withStyle(ChatFormatting.GRAY));
                }
                colony.getCitizenManager().getCitizens().stream().map(c -> Citizens.person(data, c)).filter(p -> p.id.equals(me.partner) || p.family().anyMatch(me.id::equals))
                        .forEach(p -> SocialService.bond(data, me, p).change(1, "reason.colonydynasty.maid"));
            }
            case BUTLER -> {
                House house = data.state.house(me.house);
                if (house != null) {
                    DynastyService.addPrestige(colony, data, house, 1 + servant.effective(Servant.BUTLER.aptitude) / 40);
                }
                player.sendSystemMessage(report(data, player, colony, servant));
            }
        }
        return wage;
    }

    /** 집사가 아침에 알리는, 나를 기다리는 일. */
    private static Component report(DynastyData data, ServerPlayer player, IColony colony, Person butler) {
        House throne = data.state.houseOf(Citizens.key(colony));
        int petitions = throne == null || !Realm.isKing(player, colony) ? 0 : throne.petitions.size() + (throne.court == null ? 0 : 1);
        long pupils = Schooling.children(data, player, colony).stream().map(c -> Citizens.person(data, c)).filter(c -> c.youth != null && (c.youth.tutor == null || c.youth.lesson == null)).count();
        long orphans = colony.getCitizenManager().getCitizens().stream().filter(c -> Adoptions.orphan(data, c)).count();
        boolean calm = petitions + pupils + orphans == 0;
        return Component.translatable("message.colonydynasty." + (calm ? "butler_calm" : "butler"), Texts.person(butler), petitions, pupils, orphans).withStyle(ChatFormatting.GRAY);
    }

    /** 머물 곳에서 멀면 돌아간다. 움직이게 했으면 true. */
    static boolean move(EntityCitizen entity, UUID person) {
        BlockPos post = POSTS.get(person);
        if (post == null || entity.blockPosition().closerThan(post, NEAR) || !entity.level().isDay() || entity.getCitizenData().getColony().getRaiderManager().isRaided()) {
            return false;
        }
        EntityNavigationUtils.walkToPos(entity, post, NEAR / 2, true, 1.0);
        return true;
    }
}

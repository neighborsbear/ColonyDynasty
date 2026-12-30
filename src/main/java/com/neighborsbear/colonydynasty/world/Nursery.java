package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Youth;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 보육원. 장난감 상자를 놓은 곳에 고아와, 부모가 맡기거나 부모가 바쁜 아이가 낮 동안 모인다. 정착지마다 하나다. */
public final class Nursery {
    private static final Random RANDOM = new Random();
    /** 아이들이 노는 범위. */
    private static final int YARD = 9;
    /** 돌보는 사람의 재능과, 스승에게 배우는 것에 견준 배움. */
    private static final int CARE = 40;
    private static final double SHARE = 0.4;
    /** 함께 지낸 하루에 쌓이는 정. */
    private static final int CLOSER = 6;
    /** 고아가 이만큼 있으면 이웃에서 더 보내지 않는다. */
    private static final int FULL = 3;

    /** 정착지마다 다음 아이가 올 때까지 남은 틱. */
    private static final Map<String, Long> WAIT = new HashMap<>();

    private Nursery() {
    }

    static void clear() {
        WAIT.clear();
    }

    // ---- 자리 ----

    /** 이 정착지의 보육원. 없으면 null. */
    public static BlockPos at(IColony colony) {
        ServerLevel level = colony == null ? null : DynastyService.level(colony);
        Long saved = level == null ? null : WorldData.get(level.getServer()).nurseries.get(Citizens.key(colony));
        if (saved == null) {
            return null;
        }
        BlockPos pos = BlockPos.of(saved);
        if (level.isLoaded(pos) && !level.getBlockState(pos).is(ModItems.TOY_CHEST.get())) {
            WorldData data = WorldData.get(level.getServer());
            data.nurseries.remove(Citizens.key(colony));
            data.setDirty();
            return null;
        }
        return pos;
    }

    /** 장난감 상자를 놓았다. 나중에 놓은 곳이 보육원이 된다. */
    public static void place(ServerPlayer player, BlockPos pos) {
        IColony colony = Citizens.at(player.serverLevel(), pos);
        if (colony == null) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.nursery_wild").withStyle(ChatFormatting.GRAY));
            return;
        }
        WorldData data = WorldData.get(player.server);
        data.nurseries.put(Citizens.key(colony), pos.asLong());
        data.setDirty();
        player.sendSystemMessage(Component.translatable("message.colonydynasty.nursery", colony.getName()).withStyle(ChatFormatting.GOLD));
    }

    // ---- 다니는 아이 ----

    /** 낮 동안 보육원에서 지내는 아이인지. */
    public static boolean attends(DynastyData data, ICitizenData citizen) {
        if (!citizen.isChild()) {
            return false;
        }
        Person child = Citizens.person(data, citizen);
        return child.nursed || Adoptions.orphan(data, citizen) || busy(data, citizen, child);
    }

    /** 정착지에 사는 부모가 모두 일하러 나가는지. 플레이어의 아이는 플레이어가 정한다. */
    private static boolean busy(DynastyData data, ICitizenData citizen, Person child) {
        List<Person> parents = child.family().map(data.state::person).filter(p -> p != null && p.alive).toList();
        return !parents.isEmpty() && parents.stream().allMatch(p -> {
            ICitizenData parent = p.player ? null : Citizens.find(citizen.getColony(), p.id);
            return parent != null && parent.getJob() != null;
        });
    }

    static List<ICitizenData> children(DynastyData data, IColony colony) {
        return colony.getCitizenManager().getCitizens().stream().filter(c -> attends(data, c)).toList();
    }

    /** 놀이터를 벗어난 아이를 낮 동안 불러들인다. 움직이게 했으면 true. */
    static boolean move(EntityCitizen entity) {
        ICitizenData citizen = entity.getCitizenData();
        if (citizen == null || !citizen.isChild() || !entity.level().isDay()) {
            return false;
        }
        IColony colony = citizen.getColony();
        BlockPos pos = at(colony);
        if (pos == null || entity.blockPosition().closerThan(pos, YARD) || colony.getRaiderManager().isRaided() || !attends(DynastyService.data(colony), citizen)) {
            return false;
        }
        EntityNavigationUtils.walkToPos(entity, pos, YARD / 2, true, 1.0);
        return true;
    }

    // ---- 시간 ----

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(DynastyData data, IColony colony) {
        BlockPos pos = at(colony);
        ServerLevel level = DynastyService.level(colony);
        if (pos == null || !level.isLoaded(pos)) {
            return;
        }
        List<Person> here = new ArrayList<>();
        int orphans = 0;
        for (ICitizenData citizen : children(data, colony)) {
            orphans += Adoptions.orphan(data, citizen) ? 1 : 0;
            AbstractEntityCitizen entity = citizen.getEntity().orElse(null);
            if (entity != null && level.isDay() && entity.blockPosition().closerThan(pos, YARD * 2)) {
                here.add(Citizens.person(data, citizen));
            }
        }
        here.forEach(child -> spend(data, child, here));
        arrive(data, colony, pos, orphans);
    }

    /** 아이가 보육원에서 INTERVAL만큼 지냈다. 낮은 하루의 절반이다. */
    private static void spend(DynastyData data, Person child, List<Person> here) {
        if (child.youth != null && child.youth.tutor == null) {
            // 스승이 없는 아이는 여기서 조금 배운다
            long total = Math.max(1, ModConfig.youthDays()) * Life.DAY;
            Aptitude lesson = child.youth.lesson != null ? child.youth.lesson : best(child);
            child.learn(lesson, Youth.gain(CARE, PlayerService.INTERVAL * 2, total) * SHARE * ModConfig.youthLearning());
            data.setDirty();
        }
        if (here.size() > 1 && RANDOM.nextInt((int) (Life.DAY / 2 / PlayerService.INTERVAL)) == 0) {
            Person friend = here.get(RANDOM.nextInt(here.size()));
            if (friend != child) {
                child.feel(friend, CLOSER);
                friend.feel(child, CLOSER);
                data.setDirty();
            }
        }
    }

    private static Aptitude best(Person child) {
        Aptitude best = Aptitude.values()[0];
        for (Aptitude aptitude : Aptitude.values()) {
            best = child.effective(aptitude) > child.effective(best) ? aptitude : best;
        }
        return best;
    }

    /** 이웃에서 부모를 잃은 아이가 온다. */
    private static void arrive(DynastyData data, IColony colony, BlockPos pos, int orphans) {
        if (ModConfig.foundlingDays() <= 0 || CourtService.managers(colony).isEmpty()) {
            return;
        }
        String key = Citizens.key(colony);
        long left = WAIT.computeIfAbsent(key, k -> pause()) - PlayerService.INTERVAL;
        if (left <= 0) {
            if (orphans < FULL && colony.getCitizenManager().getCurrentCitizenCount() < colony.getCitizenManager().getMaxCitizens()) {
                foundling(data, colony, pos);
            }
            left = pause();
        }
        WAIT.put(key, left);
    }

    private static long pause() {
        return (long) (ModConfig.foundlingDays() * Life.DAY * (0.5 + RANDOM.nextDouble()));
    }

    /** 부모를 모르는 아이가 보육원에 맡겨졌다. */
    public static ICitizenData foundling(DynastyData data, IColony colony, BlockPos pos) {
        ICitizenData citizen = Citizens.create(colony, "", RANDOM.nextBoolean(), true, UUID.randomUUID());
        citizen.getCitizenSkillHandler().init(5);
        citizen.generateName(RANDOM, "", "", colony.getCitizenNameFile());
        Person child = data.state.addWild(((PersonHolder) citizen).colonydynasty$getPerson(), citizen.getName(), citizen.isFemale(), false, Heredity.wild(RANDOM, ModConfig.commonerMean()));
        child.colony = Citizens.key(colony);
        child.adult = false;
        data.setDirty();
        Citizens.spawn(colony, citizen, pos.above());
        DynastyService.announce(colony, Component.translatable("message.colonydynasty.foundling", Texts.person(child)).withStyle(ChatFormatting.GOLD));
        return citizen;
    }

    // ---- 화면 ----

    /** 아이의 줄에 붙는 버튼. */
    static List<Act> acts(DynastyData data, ServerPlayer player, IColony colony, ICitizenData citizen) {
        Person child = Citizens.person(data, citizen);
        Person me = SocialService.personOf(data, player);
        List<Act> acts = new ArrayList<>();
        if (child.family().anyMatch(me.id::equals) || Schooling.raises(data, player, colony, child)) {
            if (child.nursed) {
                acts.add(Act.of("nurse_out", null));
            } else if (at(colony) != null && !attends(data, citizen)) {
                acts.add(Act.of("nurse_in", null));
            }
        }
        if (Adoptions.orphan(data, citizen)) {
            acts.add(Act.of("adopt", Adoptions.obstacle(data, me, citizen, child, SocialService.bond(data, me, child))));
        }
        return acts;
    }

    /** 화면에 있던 버튼인지는 Board가 이미 확인했다. 보육원의 일이 아니면 null. */
    static Result act(DynastyData data, ServerPlayer player, IColony colony, Person child, String act) {
        switch (act) {
            case "nurse_in", "nurse_out" -> {
                child.nursed = act.equals("nurse_in");
                data.setDirty();
                return Result.ok(act, child.name);
            }
            case "adopt" -> {
                Person me = SocialService.personOf(data, player);
                Adoptions.adopt(data, Citizens.find(colony, child.id), child, me, data.state.person(me.partner));
                SocialService.bond(data, me, child).change(20, "deed.colonydynasty.adopt");
                return Result.ok("you_adopted", child.name);
            }
            default -> {
                return null;
            }
        }
    }
}

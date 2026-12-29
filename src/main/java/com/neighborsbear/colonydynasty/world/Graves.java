package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.colony.jobs.AbstractJobGuard;
import com.minecolonies.core.colony.jobs.JobUndertaker;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.compat.McaBridge;
import com.neighborsbear.colonydynasty.core.Person;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 묘비와 애도. 애도하는 날과 하던 일을 쉬는 것은 MineColonies를 따르고, 가족과 MCA의 묘비를 잇는다. */
public final class Graves {
    /** 묘비에서 이만큼 떨어진 곳까지 간다. */
    private static final int NEAR = 3;
    /** 애도하는 시민이 찾아갈 묘비. 저장하지 않는다. */
    private static final Map<UUID, BlockPos> VISITS = new HashMap<>();

    private Graves() {
    }

    static void clear() {
        VISITS.clear();
    }

    static boolean any() {
        return !VISITS.isEmpty();
    }

    /** 배우자나 약혼자, 부모와 자식, 형제자매인지. */
    static boolean kin(DynastyData data, Person a, Person b) {
        return b.id.equals(a.partner) || a.id.equals(b.partner) || b.id.equals(a.betrothed) || a.id.equals(b.betrothed)
                || a.family().anyMatch(b.id::equals) || b.family().anyMatch(a.id::equals) || data.state.siblings(a, b);
    }

    /** 가족이 애도하게 하고 가까운 빈 묘비에 이름을 새긴다. 혼인과 약혼이 풀리기 전에 부른다. */
    static void onDeath(DynastyData data, IColony colony, Person dead, BlockPos pos) {
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            Person person = data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
            // MineColonies처럼 경비병과 장의사는 자리를 지킨다
            if (person != null && person != dead && kin(data, person, dead) && !(citizen.getJob() instanceof AbstractJobGuard) && !(citizen.getJob() instanceof JobUndertaker)) {
                citizen.getCitizenMournHandler().addDeceasedCitizen(dead.name);
            }
        }
        bury(data, colony, dead, pos);
    }

    private static void bury(DynastyData data, IColony colony, Person dead, BlockPos near) {
        ServerLevel level = DynastyService.level(colony);
        BlockPos tomb = level == null ? null : McaBridge.emptyTombs(level, near).stream().filter(p -> Citizens.at(level, p) == colony)
                .min(Comparator.comparingDouble(near::distSqr)).orElse(null);
        if (tomb != null) {
            McaBridge.bury(level, tomb, Looks.of(data, level, dead), dead.id, dead.name);
            dead.grave = tomb.asLong();
            data.setDirty();
            DynastyService.announce(colony, Component.translatable("message.colonydynasty.buried", dead.name).withStyle(ChatFormatting.GRAY));
        }
    }

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(DynastyData data, IColony colony) {
        ServerLevel level = DynastyService.level(colony);
        for (ICitizenData citizen : List.copyOf(colony.getCitizenManager().getCitizens())) {
            UUID id = ((PersonHolder) citizen).colonydynasty$getPerson();
            Person person = data.state.person(id);
            Person dead = person == null ? null : mourned(data, citizen, person);
            if (dead == null) {
                VISITS.remove(id);
                continue;
            }
            if (dead.grave != null && level.isLoaded(BlockPos.of(dead.grave)) && !McaBridge.isTomb(level, BlockPos.of(dead.grave), dead.name)) {
                dead.grave = null;
                data.setDirty();
            }
            // 묘비를 나중에 세워도 애도하는 동안이면 새긴다
            if (dead.grave == null) {
                bury(data, colony, dead, colony.getCenter());
            }
            if (dead.grave != null && citizen.getCitizenMournHandler().isMourning()) {
                VISITS.put(id, BlockPos.of(dead.grave));
            } else {
                VISITS.remove(id);
            }
        }
    }

    /** 이 시민이 애도하는 가족. 없으면 null. */
    private static Person mourned(DynastyData data, ICitizenData citizen, Person person) {
        Set<String> names = citizen.getCitizenMournHandler().getDeceasedCitizens();
        return names.isEmpty() ? null : data.state.people().stream().filter(p -> !p.alive && !p.archived && names.contains(p.name) && kin(data, person, p))
                .max(Comparator.comparingLong(p -> p.died == 0 ? Long.MAX_VALUE : p.died)).orElse(null);
    }

    /** 시민의 화면에 적는, 애도하는 사람. */
    static Component line(ICitizenData citizen) {
        Set<String> names = citizen.getCitizenMournHandler().getDeceasedCitizens();
        return names.isEmpty() ? null : Component.translatable("text.colonydynasty.mourning", String.join(", ", names)).withStyle(ChatFormatting.GRAY);
    }

    /** 묘비를 찾아가 바라본다. 움직이게 했으면 true. */
    static boolean move(EntityCitizen entity, UUID person) {
        BlockPos tomb = VISITS.get(person);
        if (tomb == null || !entity.level().isDay() || !entity.getCitizenData().getCitizenMournHandler().isMourning() || entity.getCitizenData().getColony().getRaiderManager().isRaided()) {
            return false;
        }
        if (EntityNavigationUtils.walkToPos(entity, tomb, NEAR, true, 1.0)) {
            entity.getLookControl().setLookAt(tomb.getX() + 0.5, tomb.getY() + 0.5, tomb.getZ() + 0.5);
        }
        return true;
    }
}

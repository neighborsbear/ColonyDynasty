package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 플레이어를 따라오거나 그 자리에서 기다리는 시민. 저장하지 않으므로 다시 접속하면 하던 일로 돌아간다. */
public final class Followers {
    /** 이보다 멀어지면 하던 일로 돌아간다. */
    private static final double LOST = 64;
    private static final double CLOSE = 4;

    private record Order(ServerPlayer player, boolean stay) {
    }

    private static final Map<UUID, Order> ORDERS = new HashMap<>();

    /** 볼일이 있어 다른 시민을 찾아가는 시민. */
    private static final class Visit {
        final AbstractEntityCitizen host;
        final ParticleOptions mood;
        long until;
        boolean arrived;

        Visit(AbstractEntityCitizen host, ParticleOptions mood, long until) {
            this.host = host;
            this.mood = mood;
            this.until = until;
        }
    }

    private static final Map<UUID, Visit> VISITS = new HashMap<>();

    private Followers() {
    }

    static void order(UUID person, ServerPlayer player, boolean stay) {
        ORDERS.put(person, new Order(player, stay));
    }

    /** 잠시 일을 멈추고 host를 찾아간다. 만나면 mood가 머리 위에 떠오른다. */
    static void visit(UUID person, AbstractEntityCitizen host, ParticleOptions mood) {
        VISITS.put(person, new Visit(host, mood, host.level().getGameTime() + 600));
    }

    static boolean visits(UUID person) {
        return VISITS.containsKey(person);
    }

    /** 플레이어의 말을 듣거나 볼일을 보는 중인지. */
    static boolean busy(UUID person) {
        return ORDERS.containsKey(person) || VISITS.containsKey(person);
    }

    static void release(UUID person) {
        ORDERS.remove(person);
    }

    static boolean follows(UUID person) {
        Order order = ORDERS.get(person);
        return order != null && !order.stay;
    }

    static boolean stays(UUID person) {
        Order order = ORDERS.get(person);
        return order != null && order.stay;
    }

    public static void clear() {
        ORDERS.clear();
        VISITS.clear();
    }

    /** 시민의 AI가 다음 할 일을 고를 때마다 부른다. 우리가 움직였으면 true이고, 그동안 시민은 다른 일을 하지 않는다. */
    public static boolean move(EntityCitizen citizen) {
        ICitizenData data = citizen.getCitizenData();
        UUID person = data == null || !data.isChild() && ORDERS.isEmpty() && VISITS.isEmpty() && !Servants.any() && !Graves.any() ? null : ((PersonHolder) data).colonydynasty$getPerson();
        if (person != null && data.isChild() && Cradles.move(citizen, person)) {
            return true;
        }
        Order order = person == null ? null : ORDERS.get(person);
        if (order == null) {
            Visit visit = person == null ? null : VISITS.get(person);
            return visit != null ? move(citizen, person, visit) : person != null && (Graves.move(citizen, person) || (data.isChild() ? Nursery.move(citizen) : Servants.move(citizen, person)));
        }
        ServerPlayer player = order.player;
        IColony colony = data.getColony();
        double distance = citizen.distanceToSqr(player);
        if (player.isRemoved() || !player.isAlive() || player.level() != citizen.level() || distance > LOST * LOST
                || colony == null || colony.getRaiderManager().isRaided()) {
            ORDERS.remove(person);
            return false;
        }
        if (citizen.getCitizenSleepHandler().isAsleep()) {
            citizen.getCitizenSleepHandler().onWakeUp();
        }
        if (order.stay || distance <= CLOSE * CLOSE) {
            citizen.getNavigation().stop();
            citizen.getLookControl().setLookAt(player);
        } else {
            EntityNavigationUtils.walkToPos(citizen, player.blockPosition(), (int) CLOSE - 1, true, 1.2);
        }
        return true;
    }

    private static boolean move(EntityCitizen citizen, UUID person, Visit visit) {
        long now = citizen.level().getGameTime();
        AbstractEntityCitizen host = visit.host;
        IColony colony = citizen.getCitizenData().getColony();
        if (now > visit.until || host.isRemoved() || !host.isAlive() || host.level() != citizen.level() || colony == null || colony.getRaiderManager().isRaided()) {
            VISITS.remove(person);
            return false;
        }
        if (visit.arrived || citizen.distanceToSqr(host) <= CLOSE * CLOSE) {
            citizen.getNavigation().stop();
            citizen.getLookControl().setLookAt(host);
            if (!visit.arrived) {
                visit.arrived = true;
                visit.until = now + 80;
                citizen.swing(InteractionHand.MAIN_HAND);
                for (AbstractEntityCitizen one : List.of(citizen, host)) {
                    ((ServerLevel) one.level()).sendParticles(visit.mood, one.getX(), one.getEyeY() + 0.4, one.getZ(), 5, 0.3, 0.2, 0.3, 0);
                }
            }
        } else {
            EntityNavigationUtils.walkToPos(citizen, host.blockPosition(), (int) CLOSE - 1, true, 1.0);
        }
        return true;
    }
}

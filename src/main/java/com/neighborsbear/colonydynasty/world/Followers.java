package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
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

    private Followers() {
    }

    static void order(UUID person, ServerPlayer player, boolean stay) {
        ORDERS.put(person, new Order(player, stay));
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
    }

    /** 시민의 AI가 다음 할 일을 고를 때마다 부른다. 우리가 움직였으면 true이고, 그동안 시민은 다른 일을 하지 않는다. */
    public static boolean move(EntityCitizen citizen) {
        ICitizenData data = citizen.getCitizenData();
        UUID person = data == null || ORDERS.isEmpty() ? null : ((PersonHolder) data).colonydynasty$getPerson();
        Order order = person == null ? null : ORDERS.get(person);
        if (order == null) {
            return false;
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
}

package com.neighborsbear.colonydynasty.platform;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.world.Townsman;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.ProjectileUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 명령어가 대상으로 삼는 NPC. 플레이어가 바라보는 시민이나 이웃 주민이 우선이고, 없으면 마지막으로 우클릭한 NPC를 쓴다.
 * 우클릭 기록은 접속해 있는 동안만 남는다.
 */
public final class Gaze {
    private static final double REACH = 16;
    /** 플레이어마다 마지막으로 우클릭한 NPC의 엔티티 id. */
    private static final Map<UUID, UUID> LAST = new HashMap<>();

    private Gaze() {
    }

    /** 우클릭한 엔티티가 NPC면 이 플레이어의 마지막 NPC로 적는다. */
    public static void remember(ServerPlayer player, Entity target) {
        if (target instanceof AbstractEntityCitizen || target instanceof Townsman) {
            LAST.put(player.getUUID(), target.getUUID());
        }
    }

    /** 바라보는 NPC, 없으면 마지막으로 우클릭한 NPC. 둘 다 없으면 null. */
    public static Entity of(ServerPlayer player) {
        Entity seen = sight(player);
        if (seen != null) {
            return seen;
        }
        UUID id = LAST.get(player.getUUID());
        if (id == null) {
            return null;
        }
        Entity last = player.serverLevel().getEntity(id);
        return last != null && last.isAlive() && (last instanceof AbstractEntityCitizen || last instanceof Townsman) ? last : null;
    }

    private static Entity sight(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().scale(REACH);
        AABB box = player.getBoundingBox().expandTowards(look).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(look), box,
                e -> e instanceof AbstractEntityCitizen || e instanceof Townsman, REACH * REACH);
        return hit == null ? null : hit.getEntity();
    }
}

package com.neighborsbear.colonydynasty.world;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Comparator;
import java.util.List;

/** 쓰러짐, 묶임, 그물과 덫, 약 기운을 다루는 도우미. 시간은 틱이다. 상태는 서버가 정하고, 클라이언트는 플래그로 안다. */
final class Downed {
    /** 쓰러져 있는 시간. 60초다. */
    static final int FALL = 1200;
    /** 그물에 묶이는 시간. 우두머리는 2초다. */
    static final int NET = 100;
    static final int BOSS_NET = 40;
    /** 덫에 걸리는 시간. 8초다. */
    static final int SNARE = 160;
    /** 약 기운 하나가 빠지는 간격. 20초다. */
    static final int DECAY = 400;
    /** 같은 편이 붙어 있어야 일어나는 시간. 5초다. */
    static final int HELP = 100;
    /** 의무병이 붙으면 쓰러진 병사가 일어나기까지의 틱. 2초다. */
    static final int MEDIC_HELP = 40;
    /** 붙어 있는 거리(칸). */
    static final double NEAR = 2;
    /** 그물에 묶인 뒤 맞아야 쓰러지는 수, 빈손이나 막대기로 체력 25% 밑의 적을 때려야 하는 수. */
    static final int HITS_NET = 2;
    static final int HITS_FIST = 3;
    /** 끈이나 밧줄로 묶는 데 우클릭을 이어 누르는 틱. 4초다. */
    static final long HELD_BIND = 80;

    /** 플래그 비트. 묶임, 쓰러짐(자는 자세), 그물이나 덫에 걸림. */
    static final byte BOUND = 1;
    static final byte LYING = 2;
    static final byte HELD = 4;

    private Downed() {
    }

    /** 빈손이거나 막대기를 든 사람인지. 이런 손으로는 적을 죽이지 못한다. */
    static boolean bare(Player player) {
        ItemStack held = player.getMainHandItem();
        return held.isEmpty() || held.is(Items.STICK);
    }

    /** 매 틱 부른다. 시간을 줄이고, 포박된 적은 끈을 잡은 플레이어를 따라간다. 쓰러짐이 막 끝났으면 true. */
    static boolean tick(Townsman t) {
        boolean ended = false;
        if (t.held > 0) {
            t.held--;
        }
        if (t.down > 0 && --t.down == 0) {
            ended = true;
        }
        if (t.dose > 0 && t.tickCount % DECAY == 0) {
            t.dose--;
        }
        t.sync();
        if (t.down > 0 || t.held > 0) {
            t.getNavigation().stop();
            t.setTarget(null);
        } else if (t.bound) {
            t.setTarget(null);
            follow(t);
        }
        // 일으켜 줄 동료에게 간다. 싸움 중이면 싸움이 먼저다
        if (t.helpTo != null && (t.helpTo.down <= 0 || !t.helpTo.isAlive())) {
            t.helpTo = null;
        }
        if (t.helpTo != null && t.getTarget() == null && t.down == 0 && t.held == 0 && !t.bound && t.distanceToSqr(t.helpTo) > 4) {
            t.getNavigation().moveTo(t.helpTo, 1.0);
        }
        return ended;
    }

    /** 포박한 플레이어가 멀리 가면 따라간다. 가까이 있으면 선다. */
    private static void follow(Townsman t) {
        MinecraftServer server = t.level().getServer();
        if (t.captor == null || server == null) {
            return;
        }
        ServerPlayer lord = Realm.online(server, t.captor);
        if (lord != null && t.distanceToSqr(lord) > 9) {
            t.getNavigation().moveTo(lord, 1.0);
        } else if (lord != null) {
            t.getNavigation().stop();
        }
    }

    /** 10틱마다 부른다. 쓰러진 병사 곁에 가장 가까운 같은 편을 보내고, 그 병사가 5초 붙어 있으면 체력 1/3로 일으킨다. */
    static void help(Townsman t) {
        if (t.down <= 0 || t.tickCount % 10 != 0) {
            return;
        }
        if (t.bound) {
            return;
        }
        List<Townsman> able = t.level().getEntitiesOfClass(Townsman.class, t.getBoundingBox().inflate(48),
                other -> other != t && other.isAlive() && other.down == 0 && other.held == 0 && !other.bound && t.sameSide(other));
        // 싸우고 있지 않은 가장 가까운 동료가 온다
        // 의무병이 먼저 달려간다. 싸우지 않으니 표적이 없어 늘 여기 든다
        able.stream().filter(other -> other.getTarget() == null)
                .min(Comparator.comparing((Townsman other) -> !other.medic()).thenComparingDouble(other -> other.distanceToSqr(t)))
                .ifPresent(other -> other.helpTo = t);
        // 의무병이 5초가 아니라 2초 붙어 있으면 일으킨다
        boolean medic = able.stream().anyMatch(other -> other.medic() && other.distanceTo(t) <= NEAR);
        t.aid = able.stream().anyMatch(other -> other.distanceTo(t) <= NEAR) ? t.aid + 10 : 0;
        if (t.aid >= (medic ? MEDIC_HELP : HELP)) {
            rise(t);
        }
    }

    /** 쓰러졌던 병사가 체력 1/3로 일어난다. */
    static void rise(Townsman t) {
        t.down = 0;
        t.aid = 0;
        t.helpTo = null;
        t.setHealth(t.getMaxHealth() / 3);
        t.sync();
        t.onRise();
    }

    /** 쓰러뜨린다. 시간을 준다. 움직임과 공격은 멈춘다. */
    static void knock(Townsman t, int ticks) {
        t.down = ticks;
        t.hits = 0;
        t.aid = 0;
        t.getNavigation().stop();
        t.setTarget(null);
        t.sync();
    }
}

package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Bond;
import com.neighborsbear.colonydynasty.core.Deed;
import com.neighborsbear.colonydynasty.core.Habits;
import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.Trait;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 사는 모습이 버릇이 되고, 특성이 하루하루에 나타난다. */
public final class Lifestyle {
    private static final Random RANDOM = new Random();
    /** 이 시간 안에 맞았으면 쫓기는 중이다. */
    private static final int CHASED = 200;

    /** 플레이어의 오늘 하루. 접속해 있는 동안만 흐른다. */
    private static final class Today {
        long ticks;
        long night;
        long rain;
        int work;
        int kills;
        int hurts;
        int lastHurt;
        int food;
        int chats;
        int lies;
        int kind;
        int rude;
        boolean slept;
    }

    private static final Map<UUID, Today> TODAY = new HashMap<>();

    private Lifestyle() {
    }

    static void clear() {
        TODAY.clear();
    }

    private static Today today(ServerPlayer player) {
        return TODAY.computeIfAbsent(player.getUUID(), k -> new Today());
    }

    // ---- 플레이어가 한 일 ----

    public static void onWork(ServerPlayer player) {
        today(player).work++;
    }

    public static void onKill(ServerPlayer player) {
        today(player).kills++;
    }

    public static void onLie(ServerPlayer player) {
        today(player).lies++;
    }

    /** 무언가를 먹었다. 배탈이 잦은 사람은 가끔 탈이 난다. */
    public static void onEat(ServerPlayer player, int nutrition) {
        today(player).food += nutrition;
        Person person = DynastyData.get(player.server).played(player.getUUID());
        if (person != null && person.has(Trait.UPSET) && RANDOM.nextInt(5) == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200));
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 300));
            player.displayClientMessage(Component.translatable("message.colonydynasty.upset"), true);
        }
    }

    /** 잠에서 깼다. 몽유병이 있으면 가끔 엉뚱한 곳에 서 있다. */
    public static void onWake(ServerPlayer player) {
        today(player).slept = true;
        Person person = DynastyData.get(player.server).played(player.getUUID());
        if (person != null && person.has(Trait.SLEEPWALK) && player.level().isDay() && RANDOM.nextInt(4) == 0) {
            player.server.tell(new TickTask(player.server.getTickCount() + 2, () -> {
                BlockPos place = wander(player.serverLevel(), player.blockPosition());
                if (place != null && !player.isSleeping()) {
                    player.teleportTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5);
                    player.sendSystemMessage(Component.translatable("message.colonydynasty.sleepwalk").withStyle(ChatFormatting.GRAY));
                }
            }));
        }
    }

    /** 가까운 안전한 자리. 없으면 null. */
    private static BlockPos wander(ServerLevel level, BlockPos from) {
        for (int i = 0; i < 20; i++) {
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, from.offset(RANDOM.nextInt(25) - 12, 0, RANDOM.nextInt(25) - 12));
            if (Math.abs(at.getY() - from.getY()) <= 8 && level.getFluidState(at.below()).isEmpty() && level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()) {
                return at;
            }
        }
        return null;
    }

    /** 시민에게 말을 걸거나 선물했다. 질투가 많은 사람이 보고 있으면 토라진다. */
    static void onDeed(DynastyData data, ServerPlayer player, Person me, ICitizenData citizen, Person other, Deed deed, int change) {
        Today today = today(player);
        today.chats += deed == Deed.CHAT || deed == Deed.STORY ? 1 : 0;
        today.kind += change > 0 ? 1 : 0;
        today.rude += change < 0 ? 1 : 0;
        if (change <= 0 || citizen.isChild()) {
            return;
        }
        for (ICitizenData each : citizen.getColony().getCitizenManager().getCitizens()) {
            Person watcher = Citizens.person(data, each);
            AbstractEntityCitizen entity = each.getEntity().orElse(null);
            if (watcher != other && watcher.has(Trait.JEALOUS) && !each.isChild() && entity != null && entity.level() == player.level() && entity.distanceToSqr(player) < 16 * 16) {
                Bond bond = SocialService.bond(data, me, watcher);
                if (bond.opinion >= 20) {
                    bond.change(-2, "reason.colonydynasty.jealous");
                    watcher.feel(other, -2);
                    player.displayClientMessage(Component.translatable("message.colonydynasty.jealous", watcher.name), true);
                }
            }
        }
    }

    // ---- 하루하루 ----

    /** PlayerService.INTERVAL마다 부른다. */
    static void tick(DynastyData data, MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Person person = data.played(player.getUUID());
            if (person == null || !player.isAlive() || player.isSpectator()) {
                continue;
            }
            Today today = today(player);
            today.ticks += PlayerService.INTERVAL;
            if (!player.level().isDay() && !player.isSleeping()) {
                today.night += PlayerService.INTERVAL;
            }
            if (player.isInWaterRainOrBubble() && !player.isInWater()) {
                today.rain += PlayerService.INTERVAL;
            }
            if (player.getLastHurtByMob() != null && player.getLastHurtByMobTimestamp() != today.lastHurt) {
                today.lastHurt = player.getLastHurtByMobTimestamp();
                today.hurts++;
            }
            show(player, person);
            if (person.has(Trait.GLUTTON)) {
                player.causeFoodExhaustion(0.5F);
            }
            if (person.has(Trait.DILIGENT)) {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, PlayerService.INTERVAL + 60, 0, true, false, false));
            }
            if (today.ticks >= Life.DAY) {
                TODAY.remove(player.getUUID());
                dusk(player, person, today);
                data.setDirty();
            }
        }
        for (IColony colony : List.copyOf(IColonyManager.getInstance().getAllColonies())) {
            if (DynastyService.level(colony) != null) {
                colony.getCitizenManager().getCitizens().forEach(citizen -> citizen(data, citizen));
            }
        }
    }

    /** 플레이어와 시민에게 똑같이 나타나는 것. */
    private static void show(LivingEntity entity, Person person) {
        if (person.has(Trait.RECOVERY) && entity.getHealth() < entity.getMaxHealth()) {
            entity.heal(1);
        }
        if (person.has(Trait.COWARD) && entity.getLastHurtByMob() != null && entity.tickCount - entity.getLastHurtByMobTimestamp() < CHASED) {
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, PlayerService.INTERVAL + 20, 1, true, false));
        }
    }

    private static void citizen(DynastyData data, ICitizenData citizen) {
        AbstractEntityCitizen entity = citizen.getEntity().orElse(null);
        Person person = entity == null || !entity.isAlive() ? null : data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
        if (person == null || person.traits().isEmpty()) {
            return;
        }
        show(entity, person);
        if (person.has(Trait.GLUTTON)) {
            citizen.setSaturation(Math.max(0, citizen.getSaturation() - 0.03));
        }
        if (person.has(Trait.UPSET) && RANDOM.nextInt(480) == 0) {
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 1));
            entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 600));
        }
        if (person.has(Trait.SLEEPWALK) && entity.getCitizenSleepHandler().isAsleep() && RANDOM.nextInt(300) == 0) {
            BlockPos place = wander((ServerLevel) entity.level(), entity.blockPosition());
            if (place != null) {
                entity.getCitizenSleepHandler().onWakeUp();
                entity.teleportTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5);
            }
        }
    }

    // ---- 버릇 ----

    /** 플레이어의 하루가 저물었다. 어떻게 살았는지에 따라 버릇이 들거나 옅어진다. */
    private static void dusk(ServerPlayer player, Person person, Today today) {
        live(player, person, Trait.DILIGENT, today.work >= 250, today.work < 40);
        live(player, person, Trait.LAZY, today.work < 20, today.work >= 100);
        live(player, person, Trait.STEADFAST, today.kills >= 6 && today.hurts > 0, today.hurts >= 3 && today.kills == 0);
        live(player, person, Trait.COWARD, today.hurts >= 3 && today.kills == 0, today.kills >= 4);
        live(player, person, Trait.GLUTTON, today.food >= 50, today.food <= 20);
        live(player, person, Trait.JEALOUS, today.rude >= 3, today.kind >= 3);
        live(player, person, Trait.NIGHT_OWL, today.night >= 7000 && !today.slept, today.slept);
        live(player, person, Trait.RAIN_LOVER, today.rain >= 2400, false);
        live(player, person, Trait.HONEST, today.chats >= 5 && today.lies == 0, today.lies > 0);
    }

    private static void live(ServerPlayer player, Person person, Trait trait, boolean more, boolean less) {
        int turned = more == less ? 0 : person.live(trait, more ? Habits.DAY : -Habits.DAY);
        if (turned != 0) {
            player.sendSystemMessage(Component.translatable("message.colonydynasty.habit_" + (turned > 0 ? "gained" : "lost"), name(trait)).withStyle(turned > 0 && trait.worth < 0 ? ChatFormatting.RED : ChatFormatting.GOLD));
            PlayerService.refresh(player);
        }
    }

    /** 하루에 한 번. 시민도 사는 모습에 따라 조금씩 달라진다. */
    static void newDay(DynastyData data) {
        for (IColony colony : List.copyOf(IColonyManager.getInstance().getAllColonies())) {
            if (DynastyService.level(colony) == null) {
                continue;
            }
            for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
                Person person = citizen.isChild() ? null : data.state.person(((PersonHolder) citizen).colonydynasty$getPerson());
                if (person == null) {
                    continue;
                }
                IJob<?> job = citizen.getJob();
                live(colony, person, Trait.LAZY, job == null ? 0.05 : -0.05);
                live(colony, person, Trait.DILIGENT, job == null ? -0.05 : person.has(Trait.LAZY) ? 0 : 0.01);
                if (job != null && job.isGuard()) {
                    live(colony, person, Trait.COWARD, -0.05);
                    live(colony, person, Trait.STEADFAST, person.has(Trait.COWARD) ? 0 : 0.02);
                }
            }
        }
        data.setDirty();
    }

    private static void live(IColony colony, Person person, Trait trait, double amount) {
        int turned = amount == 0 || amount < 0 && person.habit(trait) == 0 ? 0 : person.live(trait, amount);
        if (turned != 0 && person.house != null) {
            DynastyService.announce(colony, Component.translatable("message.colonydynasty.citizen_habit_" + (turned > 0 ? "gained" : "lost"), Texts.person(person), name(trait)).withStyle(ChatFormatting.GRAY));
        }
    }

    static Component name(Trait trait) {
        return Component.translatable("nature.colonydynasty." + trait.key());
    }
}

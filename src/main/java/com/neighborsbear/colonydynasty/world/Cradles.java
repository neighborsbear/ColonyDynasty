package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.server.TickTask;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.Ids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 아기를 안고 다니고 MCA의 요람에 눕힌다. 아기는 아이템이 되지 않고 시민인 채로 품에 있다. */
public final class Cradles {
    private static final ResourceLocation CRIB = Ids.of("mca", "crib");
    /** 밤에 아기가 찾아가는 요람까지의 거리. */
    private static final double NEAR = 32;
    /** 낮에 눕힌 아기가 일어날 때까지의 틱. */
    private static final long NAP = 2400;
    /** 품에 안긴 자리. 발밑에서의 높이와 몸 앞으로의 거리. */
    private static final double REACH = 6;
    private static final double HIGH = 0.72;
    private static final double FRONT = 0.38;

    /** 요람을 찾아가는 아기. */
    private static final Map<UUID, Entity> BEDS = new HashMap<>();
    /** 아기를 눕힌 때. */
    private static final Map<UUID, Long> LAID = new HashMap<>();

    private Cradles() {
    }

    static void clear() {
        BEDS.clear();
        LAID.clear();
    }

    /** 아직 배우지 않는 어린아이인지. */
    static boolean infant(ICitizenData citizen, Person person) {
        return citizen.isChild() && person.youth == null;
    }

    public static boolean isCrib(Entity entity) {
        return entity != null && CRIB.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }

    /** 이 시민이 품이나 요람에 들어갈 수 있는지. */
    public static boolean holds(Entity vehicle, Entity citizen) {
        return (vehicle instanceof Player || isCrib(vehicle)) && citizen instanceof AbstractEntityCitizen child && child.isBaby();
    }

    /** 품이나 요람에 있는지. */
    public static boolean cradled(Entity entity) {
        return entity instanceof AbstractEntityCitizen && (entity.getVehicle() instanceof Player || isCrib(entity.getVehicle()));
    }

    /** 플레이어가 안고 있는 아기. 없으면 null. */
    public static AbstractEntityCitizen carried(Player player) {
        return player.getFirstPassenger() instanceof AbstractEntityCitizen baby ? baby : null;
    }

    /** 아기가 안긴 자리. */
    public static Vec3 arms(LivingEntity player) {
        double turn = Math.toRadians(player.yBodyRot);
        return new Vec3(player.getX() - Math.sin(turn) * FRONT, player.getY() + (player.isCrouching() ? HIGH - 0.25 : HIGH), player.getZ() + Math.cos(turn) * FRONT);
    }

    // ---- 안기, 내려놓기, 눕히기 ----

    public static boolean carry(ServerPlayer player, AbstractEntityCitizen baby) {
        if (player.isVehicle()) {
            return false;
        }
        if (baby.getCitizenSleepHandler().isAsleep()) {
            baby.getCitizenSleepHandler().onWakeUp();
        }
        baby.stopRiding();
        baby.getNavigation().stop();
        boolean done = baby.startRiding(player, true);
        tell(player);
        if (done) {
            player.displayClientMessage(Component.translatable("message.colonydynasty.carrying"), true);
        }
        return done;
    }

    /** 자기 품에 탄 것은 서버가 본인에게 따로 알려야 보인다. */
    private static void tell(ServerPlayer player) {
        player.connection.send(new ClientboundSetPassengersPacket(player));
    }

    /** 안아 들 만큼 어린 플레이어인지. 배우는 시기의 앞 절반까지다. */
    static boolean small(Person person) {
        int stage = person.stage(Math.max(1, ModConfig.youthDays()) * Life.DAY);
        return stage == 1 || stage == 2;
    }

    /** holder가 child를 안을 수 없는 이유. 안을 수 있으면 null. */
    static Component reach(Player holder, ServerPlayer child) {
        return child.isPassenger() || holder.level() != child.level() || holder.distanceToSqr(child) > REACH * REACH ? Act.why("far")
                : Act.need(!holder.isVehicle(), holder instanceof ServerPlayer ? "arms_full_other" : "arms_full");
    }

    /** 어린 플레이어가 부모의 품에 안긴다. 웅크리면 내려온다. */
    static boolean lift(LivingEntity holder, ServerPlayer child) {
        child.stopRiding();
        boolean done = child.startRiding(holder, true);
        if (holder instanceof ServerPlayer parent) {
            tell(parent);
        }
        if (done) {
            child.displayClientMessage(Component.translatable("message.colonydynasty.held"), true);
        }
        return done;
    }

    /** 품에서 내려온 플레이어를 안던 사람의 화면에서도 내린다. */
    public static void onDismount(Entity rider, Entity vehicle) {
        if (rider instanceof ServerPlayer && vehicle instanceof ServerPlayer parent && !parent.hasDisconnected()) {
            // 아직 내리기 전이라 다음 틱에 알린다
            parent.server.tell(new TickTask(parent.server.getTickCount() + 1, () -> tell(parent)));
        }
    }

    /** 안고 있던 아기를 내려놓는다. */
    public static void putDown(ServerPlayer player, Vec3 at) {
        AbstractEntityCitizen baby = carried(player);
        if (baby != null) {
            baby.stopRiding();
            baby.teleportTo(at.x, at.y, at.z);
            tell(player);
        }
    }

    /** 요람을 우클릭했을 때 할 일이 있는지. 클라이언트와 서버가 같은 답을 내야 한다. */
    public static boolean uses(Player player, Entity target) {
        return isCrib(target) && (target.isVehicle() ? target.getFirstPassenger() instanceof AbstractEntityCitizen : carried(player) != null);
    }

    /** 안고 있던 아기를 눕히거나, 누워 있는 아기를 안는다. */
    public static void use(ServerPlayer player, Entity crib) {
        AbstractEntityCitizen baby = carried(player);
        if (crib.getFirstPassenger() instanceof AbstractEntityCitizen lying) {
            if (baby == null) {
                carry(player, lying);
            }
        } else if (baby != null) {
            baby.stopRiding();
            tell(player);
            lay(baby, crib);
        }
    }

    private static void lay(AbstractEntityCitizen baby, Entity crib) {
        baby.getNavigation().stop();
        if (baby.startRiding(crib, true)) {
            LAID.put(baby.getUUID(), baby.level().getGameTime());
        }
    }

    // ---- 시간 ----

    /** PlayerService.INTERVAL마다 부른다. 밤에는 가까운 요람을 찾아가고 아침에는 일어난다. */
    static void tick(DynastyData data, IColony colony) {
        ServerLevel level = DynastyService.level(colony);
        for (ICitizenData citizen : List.copyOf(colony.getCitizenManager().getCitizens())) {
            AbstractEntityCitizen baby = citizen.isChild() ? citizen.getEntity().orElse(null) : null;
            if (baby == null) {
                continue;
            }
            Person person = Citizens.person(data, citizen);
            if (cradled(baby)) {
                boolean rested = level.isDay() && level.getGameTime() - LAID.getOrDefault(baby.getUUID(), 0L) > NAP;
                if (!infant(citizen, person)) {
                    release(baby);
                } else if (isCrib(baby.getVehicle()) && rested) {
                    release(baby);
                }
            } else if (!level.isDay() && infant(citizen, person) && !Followers.busy(person.id)) {
                Entity free = level.getEntities(baby, baby.getBoundingBox().inflate(NEAR), e -> isCrib(e) && !e.isVehicle() && !BEDS.containsValue(e))
                        .stream().min(Comparator.comparingDouble(baby::distanceToSqr)).orElse(null);
                if (free != null && !BEDS.containsKey(person.id)) {
                    BEDS.put(person.id, free);
                }
            }
        }
    }

    private static void release(AbstractEntityCitizen baby) {
        Entity vehicle = baby.getVehicle();
        baby.stopRiding();
        LAID.remove(baby.getUUID());
        if (vehicle instanceof ServerPlayer player) {
            tell(player);
        } else if (vehicle != null) {
            BlockPos beside = vehicle.blockPosition();
            baby.teleportTo(beside.getX() + 0.5, vehicle.getY() + 0.6, beside.getZ() + 0.5);
        }
    }

    /** 아기가 품이나 요람에 있거나 요람으로 가고 있으면 true이고, 그동안 다른 일을 하지 않는다. */
    static boolean move(EntityCitizen citizen, UUID person) {
        if (cradled(citizen)) {
            citizen.getNavigation().stop();
            return true;
        }
        Entity crib = BEDS.get(person);
        if (crib == null) {
            return false;
        }
        IColony colony = citizen.getCitizenData().getColony();
        if (crib.isRemoved() || crib.isVehicle() || citizen.level().isDay() || crib.level() != citizen.level() || citizen.distanceToSqr(crib) > 4 * NEAR * NEAR
                || colony == null || colony.getRaiderManager().isRaided()) {
            BEDS.remove(person);
            return false;
        }
        if (citizen.distanceToSqr(crib) <= 6) {
            BEDS.remove(person);
            lay(citizen, crib);
        } else {
            EntityNavigationUtils.walkToPos(citizen, crib.blockPosition(), 2, true, 1.0);
        }
        return true;
    }
}

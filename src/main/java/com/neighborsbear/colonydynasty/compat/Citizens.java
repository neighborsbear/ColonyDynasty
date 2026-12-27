package com.neighborsbear.colonydynasty.compat;

import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.DynastyState;
import com.neighborsbear.colonydynasty.core.Heredity;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.world.DynastyData;
import com.neighborsbear.colonydynasty.world.PersonHolder;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.entity.citizen.Skill;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.List;
import java.util.UUID;

/** MineColonies 시민과 정착지를 다루는 도우미. */
public final class Citizens {
    private static final double MAX_LEVEL = 99;

    private Citizens() {
    }

    public static String key(IColony colony) {
        return colony.getDimension().location() + "#" + colony.getID();
    }

    /** key()로 만든 이름의 정착지. 없으면 null. */
    public static IColony byKey(String key) {
        if (key == null) {
            return null;
        }
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            if (key.equals(key(colony)) && colony.getWorld() instanceof ServerLevel) {
                return colony;
            }
        }
        return null;
    }

    /** 엔티티가 정착지에 등록된 시민이면 그 데이터, 방문자 등이면 null. */
    public static ICitizenData dataOf(Entity entity) {
        if (!(entity instanceof AbstractEntityCitizen citizen)) {
            return null;
        }
        ICitizenData data = citizen.getCitizenData();
        if (data == null || data.getColony() == null
                || data.getColony().getCitizenManager().getCivilian(data.getId()) != data) {
            return null;
        }
        return data;
    }

    /** 시민의 가계도 기록. 없으면 부모를 모르는 사람으로 새로 만든다. */
    public static Person person(DynastyData data, ICitizenData citizen) {
        PersonHolder holder = (PersonHolder) citizen;
        DynastyState state = data.state;
        UUID id = holder.colonydynasty$getPerson();
        Person person = state.person(id);
        if (person == null) {
            if (id == null) {
                id = UUID.randomUUID();
                holder.colonydynasty$setPerson(id);
                citizen.markDirty(0);
            }
            person = state.addWild(id, citizen.getName(), citizen.isFemale(), false,
                    Heredity.wild(citizen.getRandom(), ModConfig.commonerMean()));
            person.colony = key(citizen.getColony());
            person.adult = !citizen.isChild();
            data.setDirty();
        } else if (!person.name.equals(citizen.getName())) {
            person.name = citizen.getName();
            data.setDirty();
        }
        return person;
    }

    public static ICitizenData find(IColony colony, UUID person) {
        if (person == null) {
            return null;
        }
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            if (person.equals(((PersonHolder) citizen).colonydynasty$getPerson())) {
                return citizen;
            }
        }
        return null;
    }

    /** 재능별 숙련 (0~1). */
    public static double[] training(ICitizenData citizen) {
        double[] sum = new double[Aptitude.COUNT];
        int[] count = new int[Aptitude.COUNT];
        for (Skill skill : Skill.values()) {
            int i = Aptitude.ofSkill(skill.name()).ordinal();
            sum[i] += citizen.getCitizenSkillHandler().getLevel(skill) / MAX_LEVEL;
            count[i]++;
        }
        for (int i = 0; i < sum.length; i++) {
            sum[i] /= Math.max(1, count[i]);
        }
        return sum;
    }

    public static boolean canManage(ServerPlayer player, IColony colony) {
        return colony.getPermissions().hasPermission(player, Action.MANAGE_HUTS);
    }

    /** 플레이어가 서 있는 정착지. 밖이면 자기 정착지, 그것도 없으면 시민으로 사는 정착지. 없으면 null. */
    public static IColony colonyFor(ServerPlayer player) {
        IColony here = at(player.serverLevel(), player.blockPosition());
        if (here != null) {
            return here;
        }
        IColony owned = IColonyManager.getInstance().getIColonyByOwner(player.serverLevel(), player);
        return owned != null ? owned : home(player);
    }

    /** 플레이어가 맡은 사람이 사는 정착지. 없으면 null. */
    public static IColony home(ServerPlayer player) {
        Person person = DynastyData.get(player.server).played(player.getUUID());
        return person == null ? null : byKey(person.colony);
    }

    public static IColony at(ServerLevel level, BlockPos pos) {
        return IColonyManager.getInstance().getColonyByPosFromWorld(level, pos);
    }

    public static ICitizenData create(IColony colony, String name, boolean female, boolean child, UUID person) {
        ICitizenData citizen = colony.getCitizenManager().createAndRegisterCivilianData();
        citizen.setGender(female);
        citizen.setName(name);
        citizen.setIsChild(child);
        ((PersonHolder) citizen).colonydynasty$setPerson(person);
        return citizen;
    }

    public static void spawn(IColony colony, ICitizenData citizen, BlockPos pos) {
        colony.getCitizenManager().spawnOrCreateCivilian(citizen, colony.getWorld(), List.of(pos), true);
    }

    /** 시민을 정착지에서 완전히 뺀다. 소지품은 떨어뜨린다. */
    public static void remove(ICitizenData citizen, ServerLevel level, BlockPos pos) {
        var inventory = citizen.getInventory();
        for (int i = 0; i < inventory.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, inventory.getStackInSlot(i));
        }
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, inventory.getArmorInSlot(slot));
        }
        if (citizen.getJob() != null) {
            citizen.getJob().onRemoval();
        }
        IColony colony = citizen.getColony();
        Entity entity = citizen.getEntity().orElse(null);
        colony.getCitizenManager().removeCivilian(citizen);
        // 시민 id는 재사용되므로 가족이 기억하는 id를 지운다
        colony.getCitizenManager().updateCitizenMourn(citizen, false);
        if (entity != null) {
            entity.discard();
        }
    }
}

package com.neighborsbear.colonydynasty.client;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.mojang.blaze3d.vertex.PoseStack;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.mixin.client.EntityAccessor;
import com.neighborsbear.colonydynasty.mixin.client.LivingEntityAccessor;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.world.Cradles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

/** 시민과 이웃 사람마다 MCA 주민 대역을 하나씩 두고, 대신 그린다. 대역은 월드에 없고 그림에만 쓴다. */
public final class Puppets {
    /** 외형이 바뀌었는지 서버에 다시 묻는 간격(틱). */
    private static final int REFRESH = 100;

    /** 외형을 아직 받지 못했을 때 다시 묻는 간격(틱). 갓 불러온 시민은 서버에서도 자료가 한발 늦게 붙는다. */
    private static final int RETRY = 5;

    /** 외형이 오기를 기다리는 가장 긴 시간(틱). 그 뒤에는 MineColonies의 모습으로 그린다. */
    private static final int WAIT = 60;

    /** 일인칭에서 안고 있는 아기를 낮추는 높이. */
    private static final double CLOSE = 0.55;

    private static final class Puppet {
        CompoundTag look;
        int revision;
        long asked = Long.MIN_VALUE;
        long first = Long.MIN_VALUE;
        Mob body;
        boolean child;
        boolean cradled;
    }

    private static final Map<Entity, Puppet> PUPPETS = new WeakHashMap<>();
    private static boolean broken;

    private Puppets() {
    }

    static void receive(CompoundTag tag) {
        Minecraft mc = Minecraft.getInstance();
        Entity entity = mc.level == null ? null : mc.level.getEntity(tag.getInt("entity"));
        if (entity != null) {
            Puppet puppet = PUPPETS.computeIfAbsent(entity, k -> new Puppet());
            puppet.look = tag.getCompound("look");
            puppet.revision = tag.getInt("revision");
            puppet.body = null;
        }
    }

    /** 외형이 곧 올 것이라 아직 그리지 않을지. 다른 모습이 잠깐 보였다가 바뀌지 않게 한다. */
    public static boolean waiting(Entity citizen) {
        Puppet puppet = PUPPETS.get(citizen);
        return !broken && puppet != null && puppet.look == null && puppet.first != Long.MIN_VALUE
                && Math.abs(citizen.level().getGameTime() - puppet.first) < WAIT;
    }

    /** 이 시민을 MCA의 모습으로 볼 준비가 되었는지. */
    public static boolean ready(Entity citizen) {
        Puppet puppet = PUPPETS.get(citizen);
        return puppet != null && puppet.body != null;
    }

    /** 대역을 그린다. 아직 외형을 모르면 false를 돌려주고 서버에 묻는다. */
    public static boolean render(Mob citizen, float yaw, float partialTicks, PoseStack matrices, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (broken || mc.level == null || citizen.level() != mc.level) {
            return false;
        }
        Puppet puppet = PUPPETS.computeIfAbsent(citizen, k -> new Puppet());
        long now = mc.level.getGameTime();
        if (puppet.asked == Long.MIN_VALUE || Math.abs(now - puppet.asked) >= (waiting(citizen) ? RETRY : REFRESH)) {
            puppet.asked = now;
            if (puppet.first == Long.MIN_VALUE) {
                puppet.first = now;
            }
            CompoundTag tag = new CompoundTag();
            tag.putString("type", "look");
            tag.putInt("entity", citizen.getId());
            tag.putInt("revision", puppet.look == null ? 0 : puppet.revision);
            Net.toServer(tag);
        }
        if (puppet.look == null) {
            return false;
        }
        try {
            if (puppet.body == null || puppet.child != citizen.isBaby() || puppet.cradled != Cradles.cradled(citizen)) {
                puppet.child = citizen.isBaby();
                puppet.cradled = Cradles.cradled(citizen);
                puppet.body = McaLooks.create(mc.level, puppet.look, puppet.child, puppet.cradled);
                ((LivingEntityAccessor) puppet.body).colonydynasty$setWalkAnimation(citizen.walkAnimation);
            }
            copy(citizen, puppet.body);
            EntityRenderer<? super Mob> renderer = mc.getEntityRenderDispatcher().getRenderer(puppet.body);
            // 일인칭에서 안고 있는 아기는 눈앞을 가리지 않게 낮춰 그린다
            boolean close = puppet.cradled && citizen.getVehicle() == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            matrices.pushPose();
            matrices.translate(0, close ? -CLOSE : 0, 0);
            try {
                renderer.render(puppet.body, yaw, partialTicks, matrices, buffers, light);
            } finally {
                matrices.popPose();
            }
            return true;
        } catch (RuntimeException error) {
            // 그리다 실패하면 게임을 멈추지 않고 원래 모습으로 돌아간다
            broken = true;
            ColonyDynasty.LOGGER.error("Could not draw citizens with MCA looks, using the MineColonies look instead", error);
            return false;
        }
    }

    /** 자세와 움직임, 손에 든 것을 시민과 똑같이 맞춘다. */
    private static void copy(Mob from, Mob to) {
        to.setPosRaw(from.getX(), from.getY(), from.getZ());
        to.xo = from.xo;
        to.yo = from.yo;
        to.zo = from.zo;
        to.xOld = from.xOld;
        to.yOld = from.yOld;
        to.zOld = from.zOld;
        to.setYRot(from.getYRot());
        to.yRotO = from.yRotO;
        to.setXRot(from.getXRot());
        to.xRotO = from.xRotO;
        to.yBodyRot = from.yBodyRot;
        to.yBodyRotO = from.yBodyRotO;
        to.yHeadRot = from.yHeadRot;
        to.yHeadRotO = from.yHeadRotO;
        to.tickCount = from.tickCount;
        to.swinging = from.swinging;
        to.swingingArm = from.swingingArm;
        to.swingTime = from.swingTime;
        to.attackAnim = from.attackAnim;
        to.oAttackAnim = from.oAttackAnim;
        to.hurtTime = from.hurtTime;
        to.hurtDuration = from.hurtDuration;
        to.deathTime = from.deathTime;
        to.setOnGround(from.onGround());
        to.setInvisible(from.isInvisible());
        to.setLeftHanded(from.isLeftHanded());
        ((EntityAccessor) to).colonydynasty$setVehicle(from.getVehicle());
        if (to.getPose() != from.getPose()) {
            to.setPose(from.getPose());
        }
        if (!to.getSleepingPos().equals(from.getSleepingPos())) {
            from.getSleepingPos().ifPresentOrElse(to::setSleepingPos, to::clearSleepingPos);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = from.getItemBySlot(slot);
            if (slot.isArmor() && from instanceof AbstractEntityCitizen citizen && citizen.getCitizenDataView() != null) {
                ItemStack shown = citizen.getCitizenDataView().getDisplayArmor(slot);
                stack = shown.isEmpty() ? stack : shown;
            }
            if (to.getItemBySlot(slot) != stack) {
                to.setItemSlot(slot, stack);
            }
        }
    }
}

package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

/** 전쟁 중인 이웃의 병사. MineColonies 경비병이 괴물로 알아보고 싸운다. */
public class Soldier extends Townsman implements Enemy {
    /** 싸우는 상대 플레이어. */
    public UUID enemy;
    /** 이 틱이 지나면 물러난다. */
    int stay = 6000;

    public Soldier(EntityType<? extends Soldier> type, Level level) {
        super(type, level);
        job = Folk.SOLDIER;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 0.95, true));
        goalSelector.addGoal(3, new OpenDoorGoal(this, false));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.9));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // 전쟁과 상관없는 플레이어는 먼저 건드리지 않는다
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, player -> player.getUUID().equals(enemy)));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractEntityCitizen.class, 20, true, false, citizen -> !((AbstractEntityCitizen) citizen).isBaby()));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (--stay < 0 || land == null)) {
            discard();
        }
    }

}

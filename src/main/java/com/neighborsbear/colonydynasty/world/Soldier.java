package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.core.Battle;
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
    /** 치르고 있는 싸움. 없으면 일반 습격이다. */
    public Battle battle;
    /** 싸움의 우두머리이면 참. */
    public boolean boss;
    /** 곁을 지키는 우두머리. 호위가 아니면 null. */
    Soldier guarding;
    /** 우두머리가 이웃의 통치자라면 그 사람 id. */
    public UUID ruler;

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
        // 싸움 중에는 우리 편의 병사도 노린다
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Trooper.class, 20, true, false, entity -> entity instanceof Trooper trooper && enemy != null && enemy.equals(trooper.lord)));
    }

    @Override
    public void tick() {
        super.tick();
        boolean over = battle != null && (battle.phase == Battle.Phase.WON || battle.phase == Battle.Phase.LOST);
        if (!level().isClientSide && (--stay < 0 || land == null || over)) {
            discard();
        }
    }

}

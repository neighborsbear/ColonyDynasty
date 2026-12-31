package com.neighborsbear.colonydynasty.world;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** 싸움터의 궁수가 쏘는 화살. 우리 화살은 서 있는 적 병사만 맞히고, 적의 화살은 적끼리 맞지 않는다. */
public final class TrooperArrow extends Arrow {
    public TrooperArrow(Level level, LivingEntity shooter) {
        super(level, shooter, new ItemStack(Items.ARROW), null);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (getOwner() instanceof Soldier) {
            return !(target instanceof Soldier) && super.canHitEntity(target);
        }
        // 우리 병사의 화살은 서 있는 적 병사를 맞히고, 플레이어끼리의 싸움에서는 상대 병사와 상대 플레이어도 맞힌다
        boolean foe = target instanceof Soldier soldier && soldier.down == 0 && !soldier.bound
                || getOwner() instanceof Trooper shooter && Battles.hostile(shooter.battle, shooter.lord, target);
        return foe && super.canHitEntity(target);
    }
}

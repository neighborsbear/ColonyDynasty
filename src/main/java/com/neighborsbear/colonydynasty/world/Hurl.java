package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.neighborsbear.colonydynasty.platform.ModEntities;
import com.neighborsbear.colonydynasty.platform.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** 던지는 그물과 수면약. 그물은 맞은 병사를 묶고, 수면약은 떨어진 자리 둘레의 적에게 약 기운을 준다. */
public final class Hurl extends ThrowableItemProjectile {
    public Hurl(EntityType<? extends Hurl> type, Level level) {
        super(type, level);
    }

    public Hurl(Level level, LivingEntity shooter) {
        super(ModEntities.HURL.get(), shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.net();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (!level().isClientSide && !draught() && result.getEntity() instanceof Soldier soldier) {
            soldier.netted();
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide && draught()) {
            burst();
        }
        if (!level().isClientSide) {
            discard();
        }
    }

    private boolean draught() {
        return getItem().is(ModItems.draught());
    }

    /** 3칸 안의 병사에게 약 기운을 주고, 전투와 상관없는 생물은 5초 느리게 한다. 사람과 이웃은 건드리지 않는다. */
    private void burst() {
        for (LivingEntity living : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3))) {
            if (living.distanceToSqr(position()) > 9 || living instanceof Player || living instanceof AbstractEntityCitizen) {
                continue;
            }
            if (living instanceof Soldier soldier) {
                soldier.drugged(1);
            } else if (!(living instanceof Townsman)) {
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3));
            }
        }
    }
}

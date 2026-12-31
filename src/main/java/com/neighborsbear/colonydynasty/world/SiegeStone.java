package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Battle;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** 투석기가 던지는 돌. 떨어진 곳에서 피해를 주고 블록을 부순다. 우리 돌은 적 병사만, 적의 돌은 우리 병사만 맞힌다. 저장하지 않는다. */
public final class SiegeStone extends ThrowableProjectile implements ItemSupplier {
    /** 던진 싸움과 명령을 내린 플레이어, 적의 돌인지. 저장하지 않는다. */
    public Battle battle;
    public UUID lord;
    public boolean foe;

    public SiegeStone(EntityType<? extends SiegeStone> type, Level level) {
        super(type, level);
    }

    /** 큰 조약돌로 보인다. */
    @Override
    public ItemStack getItem() {
        return new ItemStack(Items.COBBLESTONE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    /** 땅이나 블록에 닿으면 떨어진다. */
    @Override
    protected void onHitBlock(BlockHitResult result) {
        land(result.getLocation());
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        land(result.getLocation());
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return Sieges.enemyOf(foe, battle, lord, target);
    }

    @Override
    public void tick() {
        // 바닐라의 공기 저항을 빼고 Lob의 식 그대로 난다. 그래야 겨눈 곳에 떨어진다
        Vec3 before = getDeltaMovement();
        super.tick();
        setDeltaMovement(before.add(0, -Sieges.GRAVITY, 0));
        if (level().isClientSide) {
            return;
        }
        if (onGround() || tickCount > 300 || battle == null) {
            land(position());
        }
    }

    /** 떨어진다. 한 번만 하고 몸을 없앤다. */
    private void land(Vec3 at) {
        if (!isRemoved() && level() instanceof ServerLevel level && battle != null) {
            Sieges.impact(this, level, at);
        }
        discard();
    }
}

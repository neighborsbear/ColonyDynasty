package com.neighborsbear.colonydynasty.world;

import com.minecolonies.core.entity.other.SittingEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** 옥좌에 앉는 자리. 보이지 않는다. 앉은 사람은 등받이에 기대어 옥좌가 바라보는 쪽을 본다. */
public class ThroneSeat extends SittingEntity {
    /** 블록 가운데에서 등받이 쪽으로 물러난 거리와, 방석에 닿는 발의 높이. tools/throne.py의 모양에 맞췄다. */
    static final double BACK = 2.6 / 16;
    static final double HEIGHT = -2.5 / 16;
    /** 고개를 돌릴 수 있는 각도. */
    private static final float TURN = 80;

    public ThroneSeat(EntityType<? extends ThroneSeat> type, Level level) {
        super(type, level);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        move.accept(passenger, getX(), getY(), getZ());
        face(passenger);
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        face(passenger);
    }

    private void face(Entity passenger) {
        passenger.setYBodyRot(getYRot());
        float turned = Mth.wrapDegrees(passenger.getYRot() - getYRot());
        float allowed = Mth.clamp(turned, -TURN, TURN);
        passenger.yRotO += allowed - turned;
        passenger.setYRot(passenger.getYRot() + allowed - turned);
        passenger.setYHeadRot(passenger.getYRot());
    }
}

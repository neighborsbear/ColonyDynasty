package com.neighborsbear.colonydynasty.world;

import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.level.Level;

/** 상단이나 원정대가 물을 건널 때 타는 배. 저장하지 않고, 정해진 곳으로만 나아간다. */
public class TradeShip extends ChestBoat {
    private double goalX;
    private double goalZ;
    private double speed;

    public TradeShip(EntityType<? extends Boat> type, Level level) {
        super(type, level);
    }

    /** x, z를 바라보고 한 틱에 speed만큼 나아간다. */
    void sail(double x, double z, double speed) {
        goalX = x;
        goalZ = z;
        this.speed = speed;
    }

    @Override
    public void tick() {
        if (!level().isClientSide) {
            double dx = goalX - getX();
            double dz = goalZ - getZ();
            double far = Math.hypot(dx, dz);
            if (speed > 0 && far > 0.5) {
                setDeltaMovement(dx / far * speed, getDeltaMovement().y, dz / far * speed);
                setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90, 4));
            }
        }
        super.tick();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return getFirstPassenger() instanceof Townsman captain ? captain.interact(player, hand) : InteractionResult.PASS;
    }
}

package com.neighborsbear.colonydynasty.compat;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec2;
import net.minecraftforge.fml.ModList;

/** Not So Friendly Ships는 없어도 된다. 해적이 다니는 바다가 어느 쪽인지만 물어본다. */
public final class PirateMod {
    private static final String ID = "notsofriendlyships";
    /** 몇 구역 밖까지 찾을지. 한 구역은 기본 1,536칸이다. */
    private static final int REGIONS = 4;
    private static boolean broken;

    private PirateMod() {
    }

    /** 가까운 해적 바다의 가운데(y가 z 좌표). 그 모드가 없거나 가까이에 없으면 null. */
    public static Vec2 sea(ServerLevel level, double x, double z) {
        if (broken || !ModList.get().isLoaded(ID)) {
            return null;
        }
        try {
            return (Vec2) Class.forName("com.neighborsbear.notsofriendlyships.sea.PirateWaters")
                    .getMethod("nearest", ServerLevel.class, double.class, double.class, int.class).invoke(null, level, x, z, REGIONS);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            broken = true;
            ColonyDynasty.LOGGER.warn("Cannot ask Not So Friendly Ships about pirate waters", e);
            return null;
        }
    }
}

package com.neighborsbear.colonydynasty.compat;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Optional;

/** Waystones는 없어도 된다. 버전마다 공개 API가 조금 달라 이름으로 부른다. */
public final class WaystoneBridge {
    private static final String API = "net.blay09.mods.waystones.api.";

    private WaystoneBridge() {
    }

    public static boolean loaded() {
        return ModList.get().isLoaded("waystones");
    }

    /** 비석을 세우고 이름을 붙여 모든 플레이어에게 알린다. */
    public static void place(ServerLevel level, BlockPos pos, String name) {
        try {
            Class<?> style = Class.forName(API + "WaystoneStyle");
            Object made = Class.forName(API + "WaystonesAPI").getMethod("placeWaystone", Level.class, BlockPos.class, style)
                    .invoke(null, level, pos, Class.forName(API + "WaystoneStyles").getField("DEFAULT").get(null));
            Object stone = ((Optional<?>) made).orElseThrow();
            for (Method method : stone.getClass().getMethods()) {
                Class<?>[] takes = method.getParameterTypes();
                if (takes.length != 1) {
                    continue;
                }
                if (method.getName().equals("setName")) {
                    method.invoke(stone, takes[0] == String.class ? name : Component.literal(name));
                } else if (method.getName().equals("setGlobal")) {
                    method.invoke(stone, true);
                } else if (method.getName().equals("setVisibility")) {
                    method.invoke(stone, takes[0].getField("GLOBAL").get(null));
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            // 비석이 없어도 왕국은 그대로다
            ColonyDynasty.LOGGER.error("Could not place the waystone of the starting kingdom", error);
        }
    }
}

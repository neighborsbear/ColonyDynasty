package com.neighborsbear.colonydynasty.compat;

import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import com.evandev.fieldguide.server.progress.PlayerFieldGuideProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

/** Field Guide(도감 모드)와 잇는다. 없어도 되는 모드이므로 이 클래스 밖에서는 그쪽 클래스를 쓰지 않는다. */
public final class FieldGuide {
    private FieldGuide() {
    }

    public static boolean loaded() {
        return ModList.get().isLoaded("fieldguide");
    }

    /** 플레이어의 도감에 이 동물이 적혀 있는지. */
    public static boolean knows(ServerPlayer player, ResourceLocation creature) {
        return loaded() && Pages.has(player, creature);
    }

    /** 모드가 없을 때 이 클래스를 불러오다 멈추지 않도록 따로 둔다. */
    private static final class Pages {
        static boolean has(ServerPlayer player, ResourceLocation creature) {
            PlayerFieldGuideProgress progress = FieldGuideProgressManager.getInstance().getProgress(player);
            return progress != null && progress.isUnlocked(creature);
        }
    }
}

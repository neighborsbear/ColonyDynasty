package com.neighborsbear.colonydynasty.gametest;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.core.colony.jobs.guard.JobKnight;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.world.Board;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.Rosters;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/** 제도 탭과 징집된 사람이 보이는 고르기 화면만 보는 짧은 투어. */
final class LawTour {
    private LawTour() {
    }

    static void script() {
        ClientTour.server(60, () -> {
            BlockPos center = new BlockPos(0, -60, -30);
            IColony colony = IColonyManager.getInstance().createColony(ClientTour.level(), center, ClientTour.player(), "에버하트 마을", "Medieval Oak");
            PlayerService.found(ClientTour.player(), "에버하트", false, false);
            String[] names = {"가론", "도리스", "헨릭", "마야", "토빈", "엘사", "로한", "이레네"};
            for (int i = 0; i < names.length; i++) {
                ICitizenData citizen = Citizens.create(colony, names[i] + " 밀러", i % 2 == 1, false, null);
                if (i % 4 == 0) {
                    citizen.setJob(new JobKnight(citizen));
                }
            }
        });
        ClientTour.server(20, () -> Board.open(ClientTour.player(), Board.Tab.LAW));
        ClientTour.shot(40, "l1_service");
        for (String row : new String[]{"tax", "inherit"}) {
            ClientTour.server(5, () -> {
                CompoundTag tag = new CompoundTag();
                tag.putString("type", "board");
                tag.putString("tab", "law");
                tag.putString("id", row);
                com.neighborsbear.colonydynasty.world.Views.receive(ClientTour.player(), tag);
            });
            ClientTour.shot(30, "l2_" + row);
        }
        ClientTour.server(5, () -> Rosters.open(ClientTour.player(), Rosters.BATTLE, 0, 0, "field", null));
        ClientTour.shot(40, "l3_battle");
    }
}

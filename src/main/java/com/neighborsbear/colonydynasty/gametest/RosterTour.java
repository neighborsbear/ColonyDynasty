package com.neighborsbear.colonydynasty.gametest;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.jobs.guard.JobKnight;
import com.minecolonies.core.colony.jobs.guard.JobRanger;
import com.neighborsbear.colonydynasty.client.RosterScreen;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.Squad;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.world.DynastyData;
import com.neighborsbear.colonydynasty.world.Lands;
import com.neighborsbear.colonydynasty.world.Negotiations;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.Rosters;
import com.neighborsbear.colonydynasty.world.WorldData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** 사람 고르기 화면만 보는 짧은 투어. */
final class RosterTour {
    private RosterTour() {
    }

    static void script() {
        ClientTour.server(60, () -> {
            BlockPos center = new BlockPos(0, -60, -30);
            IColony colony = IColonyManager.getInstance().createColony(ClientTour.level(), center, ClientTour.player(), "에버하트 마을", "Medieval Oak");
            PlayerService.found(ClientTour.player(), "에버하트", false, false);
            WorldData data = WorldData.get(ClientTour.player().server);
            DynastyData dynasty = DynastyData.get(ClientTour.player().server);
            String[] names = {"가론", "도리스", "헨릭", "마야", "토빈", "엘사", "로한", "이레네", "카이", "노라", "브람", "세라"};
            List<ICitizenData> all = new ArrayList<>();
            for (int i = 0; i < 24; i++) {
                ICitizenData citizen = Citizens.create(colony, names[i % 12] + (i < 12 ? " 밀러" : " 스톤브리지"), i % 2 == 1, false, null);
                if (i % 3 == 0) {
                    citizen.setJob(i % 2 == 0 ? new JobKnight(citizen) : new JobRanger(citizen));
                }
                all.add(citizen);
            }
            Squad bows = new Squad(data.memoryId++, "활", 3);
            Squad swords = new Squad(data.memoryId++, "성문을 지키는 첫째 분대", 6);
            for (int i = 0; i < 24; i += 3) {
                (i % 2 == 0 ? swords : bows).add(Citizens.person(dynasty, all.get(i)).id);
            }
            data.squads.put(ClientTour.player().getUUID(), new ArrayList<>(List.of(bows, swords)));
            data.wounded.put(Citizens.person(dynasty, all.get(6)).id, 99L);
            Rosters.remember(data, ClientTour.player(), all.subList(0, 7).stream().map(c -> Citizens.person(dynasty, c).id).toList(), "trek_1", 1);
            Rosters.remember(data, ClientTour.player(), all.subList(9, 12).stream().map(c -> Citizens.person(dynasty, c).id).toList(), "sail_2", 2);
            data.parties.get(ClientTour.player().getUUID()).get(0).favorite = true;
        });
        ClientTour.server(20, () -> Rosters.open(ClientTour.player(), Rosters.VOYAGE, 0, 0, null, null));
        ClientTour.shot(60, "r1_voyage");
        drag(0.45, 0.4, 0.8, 0.7, false);
        ClientTour.shot(5, "r2_dragging");
        drag(0.45, 0.4, 0.8, 0.7, true);
        ClientTour.shot(5, "r3_dragged");
        ClientTour.server(5, () -> Rosters.open(ClientTour.player(), Rosters.SQUAD, 1, 0, null, null));
        ClientTour.shot(40, "r4_squad");
        ClientTour.server(5, () -> Rosters.open(ClientTour.player(), Rosters.BATTLE, 0, 0, "field", null));
        ClientTour.shot(40, "r5_battle");
        ClientTour.server(5, () -> {
            WorldData data = WorldData.get(ClientTour.player().server);
            Land enemy = Lands.register(ClientTour.level(), 900, 0, Scale.TOWN);
            for (int i = 0; i < 3; i++) {
                Lands.register(ClientTour.level(), 1500 + 600 * i, 0, Scale.HAMLET);
            }
            int left = 2;
            for (Land other : data.lands.values()) {
                if (other != enemy && !other.start && left-- > 0) {
                    other.liege = left == 1 ? enemy.id : null;
                    other.owner = left == 1 ? null : ClientTour.player().getUUID();
                }
            }
            enemy.relation(ClientTour.player().getUUID()).war = new War(War.Cause.NONE, false);
            enemy.relation(ClientTour.player().getUUID()).war.score = -25;
            Negotiations.open(ClientTour.player(), enemy);
        });
        ClientTour.shot(40, "p1_peace");
        ClientTour.client(5, () -> Minecraft.getInstance().getWindow().setGuiScale(4));
        ClientTour.client(5, () -> Minecraft.getInstance().screen.resize(Minecraft.getInstance(), 400, 225));
        ClientTour.shot(20, "r6_small");
        ClientTour.finish();
    }

    /** 화면 비율로 두 점을 정해 끈다. release면 놓는다. */
    private static void drag(double ax, double ay, double bx, double by, boolean release) {
        ClientTour.client(5, () -> {
            if (Minecraft.getInstance().screen instanceof RosterScreen screen) {
                if (release) {
                    screen.mouseReleased(bx * screen.width, by * screen.height, 0);
                } else {
                    screen.mouseClicked(ax * screen.width, ay * screen.height, 0);
                    screen.mouseDragged(bx * screen.width, by * screen.height, 0, 1, 1);
                }
            }
        });
    }
}

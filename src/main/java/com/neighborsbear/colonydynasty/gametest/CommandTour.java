package com.neighborsbear.colonydynasty.gametest;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.world.Battles;
import com.neighborsbear.colonydynasty.world.Commands;
import com.neighborsbear.colonydynasty.client.CommandScreen;
import com.neighborsbear.colonydynasty.core.Battle;
import org.lwjgl.glfw.GLFW;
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

/** 지휘 화면만 찍는 짧은 투어. */
final class CommandTour {
    private CommandTour() {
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
            Land enemy = Lands.register(ClientTour.level(), 900, 0, Scale.TOWN);
            enemy.known = true;
            enemy.army = 40;
            enemy.relation(ClientTour.player().getUUID()).war = new War(War.Cause.NONE, false);
            ClientTour.player().teleportTo(300.5, -60, 0.5);
        });
        ClientTour.client(40, () -> Minecraft.getInstance().setScreen(null));
        ClientTour.server(20, () -> ColonyDynasty.LOGGER.info("TOUR start {}", Battles.debug(ClientTour.player(), "start", Battle.Kind.FIELD).getString()));
        ClientTour.server(60, () -> Commands.open(ClientTour.player()));
        ClientTour.shot(60, "c1_muster");
        key(GLFW.GLFW_KEY_2);
        ClientTour.client(5, () -> screen().mouseClicked(screen().width * 0.65, screen().height * 0.4, 1));
        ClientTour.shot(5, "c2_move");
        ClientTour.shot(80, "c3_moved");
        ClientTour.server(5, () -> Battles.debug(ClientTour.player(), "skip", Battle.Kind.FIELD));
        ClientTour.client(5, () -> {
            for (int i = 0; i < 6; i++) {
                screen().scrolled(-1);
            }
        });
        ClientTour.shot(100, "c4_fight");
        ClientTour.client(5, () -> screen().resize(Minecraft.getInstance(), 400, 225));
        ClientTour.shot(20, "c5_small");
        ClientTour.client(5, () -> screen().onClose());
        ClientTour.shot(30, "c6_closed");
        ClientTour.finish();
    }

    private static CommandScreen screen() {
        return (CommandScreen) Minecraft.getInstance().screen;
    }

    private static void key(int code) {
        ClientTour.client(5, () -> screen().keyPressed(code, 0, 0));
    }
}

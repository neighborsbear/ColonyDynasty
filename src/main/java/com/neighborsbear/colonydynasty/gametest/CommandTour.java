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
import net.minecraft.client.gui.components.Button;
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
        ClientTour.server(5, () -> ClientTour.player().getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_LOG, 60)));
        key(GLFW.GLFW_KEY_ESCAPE);
        ClientTour.server(10, () -> Commands.open(ClientTour.player()));
        ClientTour.client(20, () -> press("공성"));
        ClientTour.client(2, () -> ClientTour.hover(screen().width * 0.5 - 60, screen().height - 12));
        ClientTour.shot(20, "e1_row");
        place("사다리", 0.35, 0.5);
        ClientTour.shot(10, "e2_preview");
        ClientTour.client(1, () -> screen().mouseClicked(screen().width * 0.35, screen().height * 0.5, 0));
        ClientTour.client(1, () -> press("돌아가기"));
        ClientTour.client(1, () -> press("공성"));
        place("파성추", 0.6, 0.45);
        ClientTour.client(3, () -> screen().mouseClicked(screen().width * 0.6, screen().height * 0.45, 0));
        ClientTour.shot(30, "e3_reserved");
        ClientTour.client(200, () -> {
            screen().mouseClicked(screen().width * 0.35, screen().height * 0.5, 0);
            screen().mouseReleased(screen().width * 0.35, screen().height * 0.5, 0);
        });
        ClientTour.shot(10, "e4_done");
        ClientTour.client(1, () -> press("돌아가기"));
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

    /** 이 이름의 단추를 누른다. */
    private static void press(String name) {
        screen().children().stream().filter(child -> child instanceof Button button && button.visible && button.getMessage().getString().equals(name))
                .forEach(child -> ((Button) child).onPress());
    }

    /** 무기를 고르고 마우스를 그 자리로 옮긴다. */
    private static void place(String name, double x, double y) {
        ClientTour.client(5, () -> press(name));
        ClientTour.client(2, () -> ClientTour.hover(screen().width * x, screen().height * y));
    }

    private static CommandScreen screen() {
        return (CommandScreen) Minecraft.getInstance().screen;
    }

    private static void key(int code) {
        ClientTour.client(5, () -> screen().keyPressed(code, 0, 0));
    }
}

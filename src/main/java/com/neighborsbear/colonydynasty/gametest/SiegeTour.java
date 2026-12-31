package com.neighborsbear.colonydynasty.gametest;

import com.neighborsbear.colonydynasty.core.Battle;
import com.neighborsbear.colonydynasty.core.Engine;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.core.War;
import com.neighborsbear.colonydynasty.world.Battles;
import com.neighborsbear.colonydynasty.world.Lands;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.SiegeEngine;
import com.neighborsbear.colonydynasty.world.Sieges;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 공성 무기 네 가지의 모습만 찍는 짧은 투어. */
final class SiegeTour {
    private static final List<SiegeEngine> ENGINES = new ArrayList<>();

    private SiegeTour() {
    }

    static void script() {
        ClientTour.server(60, () -> {
            PlayerService.found(ClientTour.player(), "에버하트", false, false);
            Land enemy = Lands.register(ClientTour.level(), 900, 0, Scale.TOWN);
            enemy.known = true;
            enemy.army = 10;
            enemy.relation(ClientTour.player().getUUID()).war = new War(War.Cause.NONE, false);
            ClientTour.player().teleportTo(300.5, -60, 0.5);
            Battles.debug(ClientTour.player(), "start", Battle.Kind.FIELD);
            Battle battle = enemy.relation(ClientTour.player().getUUID()).war.battle;
            for (int i = 0; i < 8; i++) {
                int x = 291 + i % 4 * 6;
                int z = i < 4 ? 10 : 22;
                Battle.Siege siege = new Battle.Siege(battle.nextEngine++, Engine.values()[i % 4], new int[]{x, -60, z}, i < 4 ? 3 : 7, false);
                battle.engines.add(siege);
                SiegeEngine engine = Sieges.spawn(ClientTour.level(), battle, siege, x + 0.5, z + 0.5, ClientTour.player().getUUID(), new Vec3(x + 0.5, -60, z + 0.5));
                engine.setYRot(engine.facing * 45);
                engine.setState(SiegeEngine.READY);
                ENGINES.add(engine);
            }
        });
        ClientTour.client(40, () -> Minecraft.getInstance().setScreen(null));
        look(300.5, -58, -1, 300.5, -58.5, 10);
        ClientTour.shot(20, "s1_front");
        ClientTour.server(5, () -> ENGINES.forEach(engine -> {
            engine.setFoe(true);
            engine.setPercent(engine.kind() == Engine.CATAPULT ? 50 : 20);
            engine.markAct((int) ClientTour.level().getGameTime() + 5);
        }));
        ClientTour.shot(10, "s2_act");
        look(300.5, -55, 13, 300.5, -57.5, 22);
        ClientTour.shot(20, "s3_back");
        look(293, -57, 5, 291.5, -59, 10);
        ClientTour.shot(20, "s4_ram");
        look(299.5, -57, 5, 297.5, -59, 10);
        ClientTour.shot(20, "s5_catapult");
        ClientTour.finish();
    }

    /** 아무것도 그리지 않는 화면. */
    private static final class Blank extends net.minecraft.client.gui.screens.Screen {
        private Blank() {
            super(net.minecraft.network.chat.Component.empty());
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    private static void look(double x, double y, double z, double tx, double ty, double tz) {
        ClientTour.server(5, () -> {
            ClientTour.player().getAbilities().mayfly = true;
            ClientTour.player().getAbilities().flying = true;
            ClientTour.player().onUpdateAbilities();
            ClientTour.player().teleportTo(x, y - 1.62, z);
        });
        ClientTour.client(20, () -> {
            // 빈 화면을 띄워 MCA의 첫 화면이 다시 뜨지 않게 한다
            Minecraft.getInstance().setScreen(new Blank());
            ClientTour.face(new Vec3(tx, ty, tz));
        });
    }
}

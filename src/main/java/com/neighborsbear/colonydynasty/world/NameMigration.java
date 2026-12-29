package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICivilianData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.neighborsbear.colonydynasty.client.ClientTongue;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Names;
import com.neighborsbear.colonydynasty.core.Person;
import com.neighborsbear.colonydynasty.core.DynastyState;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** 이름 언어 설정을 맞추고, 한국어를 켰을 때 이미 있는 이름을 한글로 바꾼다. */
public final class NameMigration {
    private NameMigration() {
    }

    /** 서버가 켜질 때와 설정이 바뀔 때 부른다. AUTO는 싱글플레이의 게임 언어를 따르고, 전용 서버에서는 영어다. */
    public static void refresh(MinecraftServer server) {
        Names.Tongue choice = ModConfig.languageNames();
        boolean on = switch (choice) {
            case KOREAN -> true;
            case ENGLISH -> false;
            case AUTO -> server != null && server.isSingleplayer() && clientKorean();
        };
        Names.korean(on);
        // 월드를 아직 불러오지 않았으면 켜고 끄는 것만 정한다
        if (on && server != null && server.overworld() != null) {
            convert(server);
        }
    }

    private static boolean clientKorean() {
        return FMLEnvironment.dist == Dist.CLIENT && ClientTongue.korean();
    }

    /** 이미 있는 이름을 한글로 바꾼다. 플레이어와 플레이어가 지은 이름은 바꾸지 않는다. 이미 한글인 이름은 그대로다. */
    public static void convert(MinecraftServer server) {
        WorldData world = WorldData.get(server);
        for (Land land : world.lands.values()) {
            // 생성된 마을 이름만 바꾼다. 플레이어가 지은 이름은 생성된 영어 이름과 다르다
            if (land.name != null && land.name.equals(Names.placeEnglish(land.seed))) {
                land.name = Names.place(land.seed);
            }
        }
        world.setDirty();
        DynastyData data = DynastyData.get(server);
        DynastyState state = data.state;
        for (House house : state.houses()) {
            Person founder = state.person(house.founder);
            // 플레이어가 지은 가문 이름은 그대로 둔다
            if (house.lord != null || founder != null && founder.player) {
                continue;
            }
            house.name = KoreanNames.convert("dynasty-families", house.name);
        }
        for (Person person : state.people()) {
            if (person.player) {
                continue;
            }
            person.name = KoreanNames.person(person.name, person.female);
            List<Person.Past> past = new ArrayList<>(person.past.size());
            for (Person.Past old : person.past) {
                past.add(new Person.Past(old.id(), KoreanNames.convert(null, old.name()), old.widowed(), old.inherited()));
            }
            person.past.clear();
            person.past.addAll(past);
        }
        data.setDirty();
        renameColonists();
    }

    /** 마인콜로니 정착지의 시민과 방문자의 이름을 바꾼다. 이미 한글인 이름은 그대로다. */
    private static void renameColonists() {
        for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
            List<ICivilianData> all = new ArrayList<>(colony.getCitizenManager().getCivilianDataMap().values());
            all.addAll(colony.getVisitorManager().getCivilianDataMap().values());
            for (ICivilianData civilian : all) {
                String name = civilian.getName() == null ? null : KoreanNames.convert(null, civilian.getName());
                if (name != null && !name.equals(civilian.getName())) {
                    civilian.setName(name);
                }
            }
        }
    }
}

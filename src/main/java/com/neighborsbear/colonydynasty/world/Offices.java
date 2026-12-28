package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Faction;
import com.neighborsbear.colonydynasty.core.House;
import com.neighborsbear.colonydynasty.core.Office;
import com.neighborsbear.colonydynasty.core.Person;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** 조정: 시민에게 맡긴 자리와, 불만을 품은 시민의 파벌. */
public final class Offices {
    private Offices() {
    }

    /** 자리를 맡은 사람. 죽거나 떠났으면 null. */
    static Person holder(DynastyData data, IColony colony, Office office) {
        House throne = data.state.houseOf(Citizens.key(colony));
        Person person = throne == null ? null : data.state.person(throne.offices.get(office));
        return person != null && person.alive && Citizens.key(colony).equals(person.colony) ? person : null;
    }

    static Office officeOf(House throne, Person person) {
        return Stream.of(Office.values()).filter(office -> person.id.equals(throne.offices.get(office))).findFirst().orElse(null);
    }

    static double skill(DynastyData data, IColony colony, Office office) {
        return Office.skill(holder(data, colony, office), office);
    }

    /** 지금 가장 큰 파벌. 왕이 사람 기록이 없거나 파벌이 없으면 null. */
    public static Faction faction(DynastyData data, IColony colony) {
        Person king = data.played(Realm.king(colony));
        House throne = data.state.houseOf(Citizens.key(colony));
        if (king == null || throne == null) {
            return null;
        }
        List<Person> adults = new ArrayList<>();
        List<Integer> opinions = new ArrayList<>();
        List<Person> loyal = new ArrayList<>();
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            if (citizen.isChild()) {
                continue;
            }
            Person person = Citizens.person(data, citizen);
            adults.add(person);
            // 자리를 맡은 사람은 왕을 더 따른다
            UUID id = person.id;
            opinions.add(SocialService.opinion(data, king, person) + (throne.offices.containsValue(id) ? 40 : 0));
            if (id.equals(king.partner) || id.equals(throne.ruler) || id.equals(throne.chosenHeir)) {
                loyal.add(person);
            }
        }
        return Faction.find(adults, opinions, loyal, skill(data, colony, Office.SPYMASTER));
    }

    static void seat(DynastyData data, House throne, Office office, Person person) {
        throne.offices.values().removeIf(person.id::equals);
        throne.offices.put(office, person.id);
        data.setDirty();
    }
}

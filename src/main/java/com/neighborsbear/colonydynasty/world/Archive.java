package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Life;
import com.neighborsbear.colonydynasty.core.Person;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** 오래전에 죽은 사람의 기록을 간소하게 줄인다. 이름, 부모, 가문, 재능, 초상화는 남아서 가계도는 달라지지 않는다. */
public final class Archive {
    /** 겉모습과 관계없는 MCA 값. MCA는 없는 값을 기본값으로 읽는다. */
    private static final List<String> UNSEEN = List.of("ChatAIPrompt", "Memories", "longTermMemory", "nicknames", "Personality", "Mood",
            "LastProcreation", "IsProcreating", "HasBaby", "BabyAge", "IsBabyMale", "IsPanicking", "MoveState", "ActiveChore",
            "HomeVillage", "HomeVillageDimension", "GrowthAmount", "InfectionProgress", "GeneVoice", "GeneVoiceTone",
            "ClothingLocked", "WearArmor", "custom_skin");

    private Archive() {
    }

    /** 죽은 지 days일이 지난 사람을 줄인다. 게임 하루에 한 번 부른다. 줄인 사람 수를 돌려준다. */
    public static int run(DynastyData data, long now, int days) {
        // 되살아날 때 이어받기를 기다리는 플레이어의 사람은 건드리지 않는다
        Set<UUID> played = data.roles.values().stream().map(role -> role.person).collect(Collectors.toSet());
        int count = 0;
        for (Person person : data.state.people()) {
            if (person.alive || played.contains(person.id)) {
                if (person.died != 0) {
                    person.died = 0;
                    person.archived = false;
                    data.setDirty();
                }
            } else if (person.died == 0) {
                person.died = Math.max(1, now);
                data.setDirty();
            } else if (days > 0 && !person.archived && now - person.died >= days * Life.DAY) {
                person.archived = true;
                data.looks.computeIfPresent(person.id, (id, look) -> slim(look));
                data.bonds.remove(person.id);
                data.bonds.values().forEach(bonds -> bonds.remove(person.id));
                data.setDirty();
                count++;
            }
        }
        return count;
    }

    private static CompoundTag slim(CompoundTag look) {
        CompoundTag slim = look.copy();
        UNSEEN.forEach(slim::remove);
        // 빈 글자는 없는 것과 같다. 이름만은 비어 있어야 MCA가 이름표를 그리지 않는다
        List.copyOf(slim.getAllKeys()).stream().filter(key -> slim.contains(key, Tag.TAG_STRING) && slim.getString(key).isEmpty() && !key.equals("villagerName")).forEach(slim::remove);
        return slim;
    }
}

package com.neighborsbear.colonydynasty.client;

import forge.net.conczin.mca.entity.EntitiesMCA;
import forge.net.conczin.mca.entity.VillagerEntityMCA;
import forge.net.conczin.mca.entity.ai.relationship.AgeState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;

/** 클라이언트에서 MCA와 닿는 클래스. 월드에 넣지 않고 그리기만 하는 대역을 만든다. */
final class McaLooks {
    private McaLooks() {
    }

    static Mob create(ClientLevel level, CompoundTag look, boolean child) {
        VillagerEntityMCA villager = EntitiesMCA.MALE_VILLAGER.get().create(level);
        if (villager == null) {
            return null;
        }
        villager.readNbtForConversion(look);
        villager.setAge(child ? AgeState.CHILD.toAge() : 0);
        villager.refreshDimensions();
        return villager;
    }
}

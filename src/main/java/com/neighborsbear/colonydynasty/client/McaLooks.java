package com.neighborsbear.colonydynasty.client;

import com.neighborsbear.colonydynasty.world.Looks;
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
        villager.setAge(!child ? 0 : switch (look.getInt(Looks.STAGE)) {
            case 1 -> AgeState.TODDLER.toAge();
            case 3 -> AgeState.TEEN.toAge();
            default -> AgeState.CHILD.toAge();
        });
        villager.refreshDimensions();
        return villager;
    }
}

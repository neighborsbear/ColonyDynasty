package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Seal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** 인장 무늬와 NBT의 변환. 저장과 화면 묶음이 같이 쓴다. 읽을 때 check()로 확인한다. */
public final class Seals {
    private Seals() {
    }

    public static Seal read(CompoundTag tag) {
        List<Seal.Layer> layers = new ArrayList<>();
        for (Tag entry : tag.getList("layers", Tag.TAG_COMPOUND)) {
            CompoundTag layer = (CompoundTag) entry;
            layers.add(new Seal.Layer(layer.getString("pattern"), layer.getInt("dye")));
        }
        return new Seal(tag.getInt("base"), layers).check();
    }

    public static CompoundTag write(Seal seal, CompoundTag tag) {
        tag.putInt("base", seal.base());
        ListTag layers = new ListTag();
        for (Seal.Layer layer : seal.layers()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("pattern", layer.pattern());
            entry.putInt("dye", layer.dye());
            layers.add(entry);
        }
        tag.put("layers", layers);
        return tag;
    }
}

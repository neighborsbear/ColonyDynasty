package com.neighborsbear.colonydynasty.world;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;

/** 상단의 짐을 지는 라마. 저장하지 않고, 플레이어가 길들이거나 짐을 꺼낼 수 없다. */
public class PackLlama extends Llama {
    public PackLlama(EntityType<? extends PackLlama> type, Level level) {
        super(type, level);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    /** 끈이 끊어져도 끈 아이템을 떨어뜨리지 않는다. */
    @Override
    public ItemEntity spawnAtLocation(ItemLike item) {
        return null;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}

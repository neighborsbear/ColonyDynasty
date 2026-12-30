package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.world.Hurl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 던지는 물건. 그물과 수면약이 쓰며, 한 개를 던지면 하나가 준다. */
public final class ThrowItem extends Item {
    public ThrowItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!level.isClientSide) {
            ItemStack thrown = held.copy();
            thrown.setCount(1);
            Hurl hurl = new Hurl(level, player);
            hurl.setItem(thrown);
            hurl.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.2F, 1);
            level.addFreshEntity(hurl);
        }
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }
}

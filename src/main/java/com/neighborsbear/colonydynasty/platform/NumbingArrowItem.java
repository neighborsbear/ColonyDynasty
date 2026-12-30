package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.world.Downing;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 마비 화살. 맞을 때마다 병사에게 약 기운을 준다. 화살에 표시를 달아 구별한다. */
public final class NumbingArrowItem extends ArrowItem {
    public NumbingArrowItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity shooter, ItemStack weapon) {
        Arrow arrow = new Arrow(level, shooter, stack.copyWithCount(1), weapon);
        arrow.addTag(Downing.NUMBING);
        return arrow;
    }
}

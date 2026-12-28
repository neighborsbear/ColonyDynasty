package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** 왕관. 머리에 쓰고 옥좌에 앉으면 대관식이 열린다. MCA의 모습에도 보이도록 투구로 만든다. */
public class CrownItem extends ArmorItem {
    public CrownItem(Properties properties) {
        super(ArmorMaterials.GOLD, Type.HELMET, properties.durability(Type.HELMET.getDurability(7)));
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean inner) {
        return Ids.of(ColonyDynasty.MOD_ID, "textures/models/armor/crown.png");
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }
}

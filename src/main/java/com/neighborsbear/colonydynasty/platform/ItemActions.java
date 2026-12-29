package com.neighborsbear.colonydynasty.platform;

import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.world.Board;
import com.neighborsbear.colonydynasty.world.DynastyData;
import com.neighborsbear.colonydynasty.world.PlayerService;
import com.neighborsbear.colonydynasty.world.DynastyService;
import com.neighborsbear.colonydynasty.world.DynastyService.Result;
import com.neighborsbear.colonydynasty.world.PersonHolder;
import com.neighborsbear.colonydynasty.world.Realm;
import com.neighborsbear.colonydynasty.world.Views;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** 아이템을 사람에게 썼을 때의 동작. */
public final class ItemActions {
    private static final String CONTRACT_TAG = "firstPerson";

    private ItemActions() {
    }

    /** 이 아이템이 이 엔티티에게 반응하는지. 클라이언트와 서버가 같은 답을 내야 한다. */
    public static boolean accepts(ItemStack stack, Entity target) {
        if (!(stack.getItem() instanceof DynastyItem item) || item.kind == DynastyItem.Kind.ELIXIR && !(target instanceof AbstractEntityCitizen)) {
            return false;
        }
        return target instanceof AbstractEntityCitizen;
    }

    /** 사람이 아닌 곳에 썼을 때. 헌장은 창건 화면을, 연대기는 가계도를 연다. */
    public static void useInAir(ServerPlayer player, DynastyItem.Kind kind) {
        if (kind == DynastyItem.Kind.CHARTER) {
            Views.openFounding(player);
        } else if (kind == DynastyItem.Kind.ELIXIR) {
            ItemStack held = player.getMainHandItem().is(ModItems.ELIXIR.get()) ? player.getMainHandItem() : player.getOffhandItem();
            finish(player, held, PlayerService.rejuvenate(player));
        } else if (kind == DynastyItem.Kind.CURE) {
            ItemStack held = player.getMainHandItem().is(ModItems.CURE.get()) ? player.getMainHandItem() : player.getOffhandItem();
            finish(player, held, PlayerService.cure(player));
        } else if (player.isShiftKeyDown()) {
            Board.open(player, Board.Tab.REALM);
        } else {
            Views.openOwnTree(player);
        }
    }

    public static void use(ServerPlayer player, ItemStack stack, Entity target) {
        DynastyItem.Kind kind = ((DynastyItem) stack.getItem()).kind;
        DynastyData data = DynastyData.get(player.server);
        ICitizenData citizen = Citizens.dataOf(target);
        if (citizen == null) {
            fail(player, "not_citizen");
            return;
        }
        if (kind == DynastyItem.Kind.CHRONICLE) {
            Views.openTree(player, Citizens.person(data, citizen));
            return;
        }
        if (kind == DynastyItem.Kind.ELIXIR) {
            finish(player, stack, PlayerService.rejuvenate(Citizens.person(data, citizen), data));
            return;
        }
        if (!Citizens.canManage(player, citizen.getColony())) {
            fail(player, "no_permission");
            return;
        }
        if (kind == DynastyItem.Kind.CHARTER && !Realm.isKing(player, citizen.getColony())) {
            fail(player, "no_crown");
            return;
        }
        switch (kind) {
            case CHARTER -> finish(player, stack, DynastyService.found(citizen, stack.has(DataComponents.CUSTOM_NAME) ? stack.getHoverName().getString() : null));
            case CONTRACT -> contract(player, stack, data, citizen);
            default -> {
            }
        }
    }

    private static void contract(ServerPlayer player, ItemStack stack, DynastyData data, ICitizenData citizen) {
        UUID firstId = StackData.getId(stack, CONTRACT_TAG);
        ICitizenData first = Citizens.find(citizen.getColony(), firstId);
        if (first == null || first == citizen) {
            // 첫 번째 사람을 적는다. 같은 사람을 다시 누르거나 그 사람이 떠났으면 새로 적는다
            Citizens.person(data, citizen);
            StackData.setId(stack, CONTRACT_TAG, ((PersonHolder) citizen).colonydynasty$getPerson());
            player.sendSystemMessage(Component.translatable("message.colonydynasty.contract_first", citizen.getName()).withStyle(ChatFormatting.GOLD));
            return;
        }
        Result result = DynastyService.marry(first, citizen, player);
        StackData.setId(stack, CONTRACT_TAG, null);
        finish(player, stack, result);
    }

    private static void finish(ServerPlayer player, ItemStack stack, Result result) {
        player.sendSystemMessage(result.message());
        if (result.success() && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
    }

    private static void fail(ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable("message.colonydynasty." + key).withStyle(ChatFormatting.RED));
    }
}

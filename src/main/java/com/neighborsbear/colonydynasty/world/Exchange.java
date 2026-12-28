package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Coin;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModItems;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.platform.StackData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 환전. 환전대나 환전상 앞에서 돈을 다른 돈으로 바꾼다. 화폐로 바꾸는 것은 공짜이고, 다른 물건으로 바꿀 때만 수수료가 붙는다. */
public final class Exchange {
    private static final double REACH = 8;
    /** 한 번에 받을 수 있는 개수. */
    public static final int MOST = 64 * 27;

    private Exchange() {
    }

    /** 이 마을에 환전소가 있을 수 있는지. */
    static boolean trades(Land land) {
        return ModConfig.exchanges() && (land.start || land.scale.compareTo(Scale.TOWN) >= 0);
    }

    /** 환전상이 설 자리. 지금은 설 수 없으면 null. */
    static BlockPos desk(ServerLevel level, Land land) {
        Land.Plot plot = land.exchange;
        return trades(land) && plot != null && plot.level > 0 && Villages.loaded(level, plot.x, plot.z, plot.width, plot.depth) ? ExchangeHouse.desk(plot) : null;
    }

    public static void open(ServerPlayer player, BlockPos counter) {
        CompoundTag place = new CompoundTag();
        place.putLong("counter", counter.asLong());
        send(player, place, null);
    }

    static void open(ServerPlayer player, Townsman townsman) {
        CompoundTag place = new CompoundTag();
        place.putInt("entity", townsman.getId());
        send(player, place, null);
    }

    /** 아직 환전대나 환전상 앞에 있는지. */
    private static boolean near(ServerPlayer player, CompoundTag tag) {
        if (tag.contains("counter")) {
            BlockPos pos = BlockPos.of(tag.getLong("counter"));
            return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= REACH * REACH && player.level().getBlockState(pos).is(ModItems.EXCHANGE.get());
        }
        return player.level().getEntity(tag.getInt("entity")) instanceof Townsman townsman && townsman.isAlive() && townsman.job == Folk.BANKER && townsman.distanceToSqr(player) <= REACH * REACH;
    }

    private static void send(ServerPlayer player, CompoundTag place, Component said) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "exchange");
        tag.put("place", place);
        tag.putInt("fee", ModConfig.exchangeFee());
        tag.putLong("purse", Money.held(player));
        ListTag kinds = new ListTag();
        for (Money.Kind kind : Money.kinds()) {
            CompoundTag each = new CompoundTag();
            each.put("stack", StackData.save(player.server.registryAccess(), new ItemStack(kind.item())));
            each.putLong("value", kind.value());
            each.putBoolean("coin", kind.coin());
            each.putLong("have", Money.count(player, kind.item()));
            kinds.add(each);
        }
        tag.put("kinds", kinds);
        if (said != null) {
            tag.putString("said", Net.write(said));
        }
        Net.toPlayer(player, tag);
    }

    static void receive(ServerPlayer player, CompoundTag tag) {
        CompoundTag place = tag.getCompound("place");
        if (!near(player, place)) {
            return;
        }
        List<Money.Kind> kinds = Money.kinds();
        int from = tag.getInt("from");
        int to = tag.getInt("to");
        Component said = Component.translatable("message.colonydynasty.not_now").withStyle(ChatFormatting.DARK_RED);
        if (from >= 0 && to >= 0 && from < kinds.size() && to < kinds.size() && from != to) {
            said = swap(player, kinds.get(from), kinds.get(to), Math.max(1, Math.min(MOST, tag.getInt("count"))));
        }
        send(player, place, said);
    }

    /** 바꾸고 할 말을 돌려준다. */
    public static Component swap(ServerPlayer player, Money.Kind from, Money.Kind to, int count) {
        Coin.Swap swap = Coin.swap(from.value(), to.value(), count, to.coin() ? 0 : ModConfig.exchangeFee());
        Component paid = Component.translatable("text.colonydynasty.amount", new ItemStack(from.item()).getHoverName(), swap.pieces());
        if (Money.count(player, from.item()) < swap.pieces()) {
            return Component.translatable("why.colonydynasty.exchange", paid).withStyle(ChatFormatting.DARK_RED);
        }
        Money.remove(player, from.item(), swap.pieces());
        Money.stacks(to.item(), count).forEach(player.getInventory()::placeItemBackInInventory);
        Money.give(player, swap.change());
        player.level().playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6F, 1.6F);
        return Component.translatable("message.colonydynasty.exchanged", paid, Component.translatable("text.colonydynasty.amount", new ItemStack(to.item()).getHoverName(), count));
    }
}

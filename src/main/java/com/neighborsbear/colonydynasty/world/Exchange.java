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

import java.util.ArrayList;
import java.util.List;

/** 환전. 환전대나 환전상 앞에서 돈을 다른 돈으로 바꾼다. 그 지역의 화폐로 바꾸는 것은 공짜이고, 다른 돈으로 바꿀 때만 수수료가 붙는다. */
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

    /** 환전소가 서 있어서 그 지역의 화폐를 구할 수 있는지. */
    static boolean stands(Land land) {
        return trades(land) && land.exchange != null && land.exchange.level > 0;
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
        List<Money.Kind> local = Money.local(player).kinds();
        List<Money.Kind> shown = new ArrayList<>(local);
        // 이곳의 화폐, 금괴 같은 물건, 다른 지역의 화폐 순서로 보여 준다
        Money.goods().stream().filter(kind -> !local.contains(kind)).forEach(shown::add);
        Money.kinds().stream().filter(kind -> !shown.contains(kind)).forEach(shown::add);
        tag.putInt("local", local.size());
        tag.putString("money", Net.write(Money.local(player).label()));
        ListTag kinds = new ListTag();
        for (Money.Kind kind : shown) {
            CompoundTag each = new CompoundTag();
            each.put("stack", StackData.save(player.server.registryAccess(), new ItemStack(kind.item())));
            each.putString("id", Reforms.key(kind));
            each.putLong("value", kind.value());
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
        Money.Kind from = kind(tag.getString("from"));
        Money.Kind to = kind(tag.getString("to"));
        Component said = Component.translatable("message.colonydynasty.not_now").withStyle(ChatFormatting.DARK_RED);
        if (from != null && to != null && !from.equals(to)) {
            said = swap(player, from, to, Money.local(player), Math.max(1, Math.min(MOST, tag.getInt("count"))));
        }
        send(player, place, said);
    }

    private static Money.Kind kind(String id) {
        return Money.kinds().stream().filter(kind -> Reforms.key(kind).equals(id)).findFirst().orElse(null);
    }

    /** 바꾸고 할 말을 돌려준다. 거스름은 이 지역의 화폐(local)다. */
    public static Component swap(ServerPlayer player, Money.Kind from, Money.Kind to, Money.Currency local, int count) {
        Coin.Swap swap = Coin.swap(from.value(), to.value(), count, local.kinds().contains(to) ? 0 : ModConfig.exchangeFee());
        Component paid = Component.translatable("text.colonydynasty.amount", new ItemStack(from.item()).getHoverName(), swap.pieces());
        if (Money.count(player, from.item()) < swap.pieces()) {
            return Component.translatable("why.colonydynasty.exchange", paid).withStyle(ChatFormatting.DARK_RED);
        }
        Money.remove(player, from.item(), swap.pieces());
        Money.put(player, Money.stacks(to.item(), count));
        Money.change(player, swap.change(), local);
        player.level().playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6F, 1.6F);
        return Component.translatable("message.colonydynasty.exchanged", paid, Component.translatable("text.colonydynasty.amount", new ItemStack(to.item()).getHoverName(), count));
    }
}

package com.neighborsbear.colonydynasty.platform;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.ArrayList;
import java.util.List;

/** 거래 만들기. 거래의 재료를 적는 방식이 마인크래프트 버전마다 다르다. */
public final class Offers {
    private Offers() {
    }

    public static MerchantOffer of(ItemStack cost, ItemStack result, int uses) {
        return new MerchantOffer(new ItemCost(cost.getItemHolder(), cost.getCount(), DataComponentPredicate.allOf(PatchedDataComponentMap.fromPatch(DataComponentMap.EMPTY, cost.getComponentsPatch()))), result, uses, 1, 0);
    }

    /** 바닐라 주민의 거래표에서 단계마다 둘씩 고른다. 사서는 책을 하나씩 더 판다. */
    public static MerchantOffers vanilla(Entity trader, String profession, int level, long seed) {
        MerchantOffers offers = new MerchantOffers();
        Int2ObjectMap<VillagerTrades.ItemListing[]> trades = VillagerTrades.TRADES.get(BuiltInRegistries.VILLAGER_PROFESSION.get(Ids.of("minecraft", profession)));
        if (trades == null) {
            return offers;
        }
        RandomSource random = RandomSource.create(seed);
        RandomSource fresh = trader.level().random;
        for (int i = 1; i <= level; i++) {
            List<VillagerTrades.ItemListing> pool = new ArrayList<>(List.of(trades.getOrDefault(i, new VillagerTrades.ItemListing[0])));
            // 보물 지도는 만들 때 넓은 곳을 뒤져 게임이 멈출 수 있다
            pool.removeIf(listing -> listing.getClass().getSimpleName().contains("TreasureMap"));
            int count = profession.equals("librarian") ? 3 : 2;
            while (count-- > 0 && !pool.isEmpty()) {
                MerchantOffer offer = pool.remove(random.nextInt(pool.size())).getOffer(trader, fresh);
                if (offer != null) {
                    offers.add(offer);
                }
            }
        }
        return offers;
    }
}

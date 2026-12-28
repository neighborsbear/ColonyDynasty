package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.platform.Offers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 이웃 사람과의 거래. 바닐라 주민의 거래표를 그대로 써서, 주민에게서 얻던 것을 모두 얻을 수 있다. */
public final class Market {
    /** 물건을 새로 들여오는 간격(날). 이 사이에는 다시 만나도 남은 수가 그대로다. */
    private static final int RESTOCK = 2;

    private record Stock(long day, MerchantOffers offers) {
    }

    private static final Map<UUID, Stock> STOCKS = new HashMap<>();

    private Market() {
    }

    static void clear() {
        STOCKS.clear();
    }

    static boolean trades(Folk job) {
        return job == Folk.TRADER || job.profession != null;
    }

    /** 바닐라 거래 화면을 연다. */
    static void open(ServerPlayer player, Land land, Townsman townsman) {
        MerchantOffers offers = offers(player, land, townsman);
        Merchant merchant = new Merchant() {
            private Player customer = player;

            @Override
            public void setTradingPlayer(Player player) {
                customer = player;
            }

            @Override
            public Player getTradingPlayer() {
                return customer;
            }

            @Override
            public MerchantOffers getOffers() {
                return offers;
            }

            @Override
            public void overrideOffers(MerchantOffers offers) {
            }

            @Override
            public void notifyTrade(MerchantOffer offer) {
                offer.increaseUses();
                land.wealth += 0.5;
                // 단골이 되면 그 나라의 마음도 조금씩 열린다
                Relation relation = land.relation(player.getUUID());
                if (relation.opinion < 30 && player.getRandom().nextInt(6) == 0) {
                    relation.change(1);
                }
                WorldData.get(player.server).setDirty();
                townsman.playSound(SoundEvents.VILLAGER_YES, 0.6F, 1);
            }

            @Override
            public void notifyTradeUpdated(ItemStack stack) {
            }

            @Override
            public int getVillagerXp() {
                return 0;
            }

            @Override
            public void overrideXp(int xp) {
            }

            @Override
            public boolean showProgressBar() {
                return false;
            }

            @Override
            public SoundEvent getNotifyTradeSound() {
                return SoundEvents.VILLAGER_YES;
            }

            @Override
            public boolean isClientSide() {
                return false;
            }
        };
        merchant.openTradingScreen(player, Component.literal(Villages.nameOf(player.server, land, townsman.slot)), 5);
    }

    public static MerchantOffers offers(ServerPlayer player, Land land, Townsman townsman) {
        UUID id = land.slot(townsman.slot);
        long day = Math.floorDiv(Stories.day(player.server), RESTOCK);
        Stock stock = STOCKS.get(id);
        if (stock == null || stock.day != day) {
            // 발전한 마을일수록 높은 단계의 물건을 판다
            int level = Math.max(1, Math.min(5, 1 + (int) (land.growth / 20)));
            MerchantOffers offers = townsman.job == Folk.TRADER ? goods(player.server, land) : Offers.vanilla(townsman, townsman.job.profession, level, land.seed + townsman.slot);
            stock = new Stock(day, offers);
            STOCKS.put(id, stock);
        }
        return stock.offers;
    }

    /** 특산품은 싸게 팔고, 모자란 물건은 비싸게 산다. 사는 값은 가장 가까운 산지가 멀수록 비싸다. */
    private static MerchantOffers goods(MinecraftServer server, Land land) {
        MerchantOffers offers = new MerchantOffers();
        for (Goods.Specialty good : Goods.made(server, land)) {
            offers.add(Offers.of(Goods.gold(good.value()), good.lot().copy(), 8));
        }
        boolean lack = true;
        for (Goods.Specialty good : Goods.wanted(server, land)) {
            offers.add(Offers.of(good.lot().copy(), Goods.gold(Goods.price(server, land, good, lack)), lack ? 12 : 4));
            lack = false;
        }
        offers.add(Offers.of(new ItemStack(Items.EMERALD, 5), new ItemStack(Items.GOLD_INGOT, 1), 16));
        offers.add(Offers.of(new ItemStack(Items.GOLD_INGOT, 1), new ItemStack(Items.EMERALD, 3), 16));
        return offers;
    }
}

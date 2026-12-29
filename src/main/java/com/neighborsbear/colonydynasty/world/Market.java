package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.entity.citizen.Skill;
import com.neighborsbear.colonydynasty.core.Aptitude;
import com.neighborsbear.colonydynasty.core.Haul;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Relation;
import com.neighborsbear.colonydynasty.platform.Net;
import com.neighborsbear.colonydynasty.platform.Offers;
import com.neighborsbear.colonydynasty.platform.StackData;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 이웃 사람과의 거래. 상인은 특산품을, 직업이 있는 사람은 바닐라 주민의 거래표에 있는 물건을 사고판다.
 * 값은 모두 그 마을에서 통하는 돈으로 치르고, 바닐라 거래표의 에메랄드도 그 돈으로 바꾼다.
 */
public final class Market {
    /** 물건을 새로 들여오는 간격(날). 이 사이에는 다시 만나도 남은 수가 그대로다. */
    private static final int RESTOCK = 2;
    /** 한 번에 이만큼까지 되풀이한다. */
    private static final int MOST = 64;

    /**
     * 거래 하나.
     */
    public static final class Deal {
        /** 플레이어가 내는 물건. 없으면 빈 목록이다. */
        public final List<ItemStack> wants;
        /** 플레이어가 내는 돈의 값. */
        public final long price;
        /** 플레이어가 받는 물건. 돈만 받으면 비어 있다. */
        public final ItemStack gives;
        /** 플레이어가 받는 돈의 값. */
        public final long pays;
        /** 가장 가까운 산지까지의 거리. 알려진 산지가 없으면 -1, 특산품이 아니면 -2. */
        final int far;
        public int left;

        Deal(List<ItemStack> wants, long price, ItemStack gives, long pays, int far, int left) {
            this.wants = wants;
            this.price = price;
            this.gives = gives;
            this.pays = pays;
            this.far = far;
            this.left = left;
        }
    }

    /** @param tender 값을 매긴 돈. 마을이 커져 돈이 바뀌면 값을 다시 매긴다 */
    private record Stock(long day, Money.Tender tender, List<Deal> deals) {
    }

    private static final Map<UUID, Stock> STOCKS = new HashMap<>();

    private Market() {
    }

    static void clear() {
        STOCKS.clear();
    }

    static boolean trades(Folk job) {
        return job == Folk.TRADER || job == Folk.SHIPWRIGHT || job.profession != null;
    }

    // ---- 물건 ----

    private static long day(MinecraftServer server) {
        return Math.floorDiv(Stories.day(server), RESTOCK);
    }

    public static List<Deal> deals(ServerPlayer player, Land land, Townsman townsman) {
        UUID id = land.slot(townsman.slot);
        long day = day(player.server);
        Money.Tender tender = Money.at(player.server, land);
        Stock stock = STOCKS.get(id);
        if (stock == null || stock.day != day || !stock.tender.equals(tender)) {
            // 발전한 마을일수록 높은 단계의 물건을 판다
            int level = Math.max(1, Math.min(5, 1 + (int) (land.growth / 20)));
            stock = new Stock(day, tender, switch (townsman.job) {
                case TRADER -> goods(player, land, tender);
                case SHIPWRIGHT -> ShipMod.wares(tender, land.scale, Goods.cold(player.server, land), land.style);
                default -> craft(townsman, level, land.seed + townsman.slot, tender);
            });
            // 재고는 저장되어 있다. 월드에 다시 들어오거나 화폐를 바꿔도 새로 차지 않는다
            int[] sold = land.soldDay == day ? land.sold.get(townsman.slot) : null;
            for (int i = 0; sold != null && i < Math.min(sold.length, stock.deals.size()); i++) {
                Deal deal = stock.deals.get(i);
                deal.left = Math.max(0, deal.left - sold[i]);
            }
            STOCKS.put(id, stock);
        }
        return stock.deals;
    }

    /** 특산품은 싸게 팔고, 모자란 물건은 비싸게 산다. 사는 값은 가장 가까운 산지가 멀수록 비싸다. */
    private static List<Deal> goods(ServerPlayer player, Land land, Money.Tender tender) {
        MinecraftServer server = player.server;
        // 기지가 뛰어난 사람은 가져온 물건을 더 받고 판다
        double skill = 1 + 0.15 * Skills.merit(player, Aptitude.WIT);
        List<Deal> deals = new ArrayList<>();
        for (Goods.Specialty good : Goods.made(server, land)) {
            long price = tender.money().charge(good.value() * Money.GOLD);
            // 돈으로 쓰는 물건을 그 값보다 싸게 팔지 않는다
            if (price >= worth(good.lot())) {
                deals.add(new Deal(List.of(), price, good.lot().copy(), 0, -2, 8));
            }
        }
        boolean lack = true;
        for (Goods.Specialty good : Goods.wanted(server, land)) {
            double source = Goods.source(server, land, good);
            long pays = tender.money().pays(Goods.price(server, land, good, lack) * Money.GOLD * skill);
            // 돈으로 쓰는 물건을 그 값보다 비싸게 사들이지도 않는다
            if (pays > 0 && (worth(good.lot()) == 0 || pays <= worth(good.lot()))) {
                deals.add(new Deal(List.of(good.lot().copy()), 0, ItemStack.EMPTY, pays, source == Haul.UNKNOWN ? -1 : (int) source, lack ? 12 : 4));
            }
            lack = false;
        }
        return deals;
    }

    private static long worth(ItemStack stack) {
        return stack.getCount() * Money.worth(stack);
    }

    /** 바닐라 주민의 거래표. */
    private static List<Deal> craft(Townsman townsman, int level, long seed, Money.Tender tender) {
        List<Deal> deals = new ArrayList<>();
        for (MerchantOffer offer : Offers.vanilla(townsman, townsman.job.profession, level, seed)) {
            List<ItemStack> wants = new ArrayList<>();
            long price = 0;
            for (ItemStack cost : List.of(offer.getBaseCostA(), offer.getCostB())) {
                if (cost.is(Items.EMERALD)) {
                    price += Money.emeralds(cost.getCount());
                } else if (!cost.isEmpty()) {
                    wants.add(cost.copy());
                }
            }
            boolean paid = offer.getResult().is(Items.EMERALD);
            long pays = paid ? tender.money().pays(Money.emeralds(offer.getResult().getCount())) : 0;
            // 돈으로 쓰는 물건을 그 값보다 싸게 사들이거나 파는 거래는 뺀다
            if (paid ? pays == 0 || wants.stream().anyMatch(want -> worth(want) > 0) : worth(offer.getResult()) > 0) {
                continue;
            }
            deals.add(new Deal(wants, price == 0 ? 0 : tender.money().charge(price), paid ? ItemStack.EMPTY : offer.getResult().copy(), pays, -2, offer.getMaxUses()));
        }
        return deals;
    }

    // ---- 화면 ----

    static void open(ServerPlayer player, Land land, Townsman townsman) {
        send(player, land, townsman, null);
    }

    private static void send(ServerPlayer player, Land land, Townsman townsman, Component said) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", "shop");
        tag.putInt("entity", townsman.getId());
        tag.putLong("day", day(player.server));
        tag.putString("title", Net.write(Component.translatable("gui.colonydynasty.shop.title", Component.translatable("folk.colonydynasty." + townsman.job.key()), Villages.nameOf(player.server, land, townsman.slot))));
        tag.putString("place", land.name);
        Money.Tender tender = Money.at(player.server, land);
        tag.putLong("purse", tender.held(player));
        ListTag units = new ListTag();
        for (Money.Kind kind : tender.money().kinds()) {
            CompoundTag unit = save(player, new ItemStack(kind.item()));
            unit.putLong("value", kind.value());
            units.add(unit);
        }
        tag.put("units", units);
        tag.putString("money", Net.write(tender.kinds().size() == Money.kinds().size() ? Component.translatable("gui.colonydynasty.shop.any") : Component.translatable("gui.colonydynasty.shop.money", tender.names())));
        ListTag list = new ListTag();
        for (Deal deal : deals(player, land, townsman)) {
            CompoundTag each = new CompoundTag();
            ListTag wants = new ListTag();
            for (ItemStack want : deal.wants) {
                CompoundTag item = save(player, want);
                item.putLong("have", have(player, want));
                wants.add(item);
            }
            each.put("wants", wants);
            each.putLong("price", deal.price);
            if (!deal.gives.isEmpty()) {
                each.put("gives", save(player, deal.gives));
            }
            each.putLong("pays", deal.pays);
            each.putInt("far", deal.far);
            each.putInt("left", deal.left);
            each.putBoolean("can", why(player, deal, tender) == null);
            list.add(each);
        }
        tag.put("deals", list);
        if (said != null) {
            tag.putString("said", Net.write(said));
        }
        Net.toPlayer(player, tag);
    }

    private static CompoundTag save(ServerPlayer player, ItemStack stack) {
        CompoundTag tag = new CompoundTag();
        tag.put("stack", StackData.save(player.server.registryAccess(), stack));
        return tag;
    }

    private static long have(ServerPlayer player, ItemStack want) {
        return player.getInventory().items.stream().filter(stack -> Offers.fits(stack, want)).mapToLong(ItemStack::getCount).sum();
    }

    /** 지금 할 수 없는 이유. 할 수 있으면 null. */
    private static Component why(ServerPlayer player, Deal deal, Money.Tender tender) {
        if (deal.left < 1) {
            return Act.why("sold_out");
        }
        if (tender.purse(player) < deal.price) {
            return Act.why("gold", tender.text(deal.price));
        }
        return deal.wants.stream().allMatch(want -> have(player, want) >= want.getCount()) ? null : Act.why("no_goods");
    }

    /** 화면에서 거래 하나를 골랐다. */
    static void receive(ServerPlayer player, CompoundTag tag) {
        if (!(player.level().getEntity(tag.getInt("entity")) instanceof Townsman townsman) || !townsman.isAlive() || townsman.land == null || townsman.distanceToSqr(player) > 100 || !trades(townsman.job)) {
            return;
        }
        Land land = WorldData.get(player.server).lands.get(townsman.land);
        if (land == null) {
            return;
        }
        Relation relation = land.relation(player.getUUID());
        townsman.hold(player);
        List<Deal> deals = deals(player, land, townsman);
        Money.Tender tender = Money.at(player.server, land);
        int index = tag.getInt("deal");
        Component said;
        if (relation.war != null || relation.opinion <= Relation.HOSTILE) {
            said = Act.why("land_hates");
        } else if (tag.getLong("day") != day(player.server) || index < 0 || index >= deals.size()) {
            said = Component.translatable("message.colonydynasty.restocked");
        } else {
            Deal deal = deals.get(index);
            said = why(player, deal, tender);
            for (int i = Math.max(1, Math.min(MOST, tag.getInt("count"))); i > 0 && why(player, deal, tender) == null; i--) {
                close(player, land, deal, tender);
                sold(land, day(player.server), townsman.slot, index, deals.size());
            }
            if (said == null) {
                townsman.playSound(SoundEvents.VILLAGER_YES, 0.6F, 1);
            }
        }
        send(player, land, townsman, said == null ? null : said.copy().withStyle(ChatFormatting.DARK_RED));
    }

    /** 팔린 수를 장부에 적는다. */
    private static void sold(Land land, long day, int slot, int index, int size) {
        if (land.soldDay != day) {
            land.sold.clear();
            land.soldDay = day;
        }
        int[] counts = land.sold.get(slot);
        if (counts == null || counts.length < size) {
            counts = counts == null ? new int[size] : Arrays.copyOf(counts, size);
            land.sold.put(slot, counts);
        }
        counts[index]++;
    }

    private static void close(ServerPlayer player, Land land, Deal deal, Money.Tender tender) {
        Money.take(player, deal.price, tender);
        Skills.practice(player, Skill.Adaptability, 6);
        for (ItemStack want : deal.wants) {
            int left = want.getCount();
            for (ItemStack stack : player.getInventory().items) {
                if (left > 0 && Offers.fits(stack, want)) {
                    int taken = Math.min(left, stack.getCount());
                    stack.shrink(taken);
                    left -= taken;
                }
            }
        }
        if (!deal.gives.isEmpty()) {
            player.getInventory().placeItemBackInInventory(deal.gives.copy());
        }
        if (deal.pays > 0) {
            Money.pay(player, deal.pays, tender);
        }
        deal.left--;
        land.wealth += 0.5;
        // 단골이 되면 그 나라의 마음도 조금씩 열린다
        Relation relation = land.relation(player.getUUID());
        if (relation.opinion < 30 && player.getRandom().nextInt(6) == 0) {
            relation.change(1);
        }
        WorldData.get(player.server).setDirty();
    }
}

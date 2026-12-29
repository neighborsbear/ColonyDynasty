package com.neighborsbear.colonydynasty.world;

import com.minecolonies.api.colony.IColony;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.compat.Citizens;
import com.neighborsbear.colonydynasty.core.Land;
import com.neighborsbear.colonydynasty.core.Mint;
import com.neighborsbear.colonydynasty.core.Region;
import com.neighborsbear.colonydynasty.core.Scale;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 돈. 지역마다 쓰는 화폐가 다르고, 작은 마을은 화폐 대신 금괴나 에메랄드 같은 물건을 받는다. 무엇이 통하는지는 {@link Tender}가 정한다.
 * 값은 금괴 하나를 1000으로 센다. 수치를 정하는 곳에서는 금괴의 수로 센다.
 */
public final class Money {
    /** 돈으로 쓰는 물건. */
    public record Kind(Item item, long value, boolean coin) {
    }

    /**
     * 화폐 한 벌.
     *
     * @param name  설정에 적힌 이름. 물건으로 거래하는 곳이면 비어 있다
     * @param kinds 비싼 것부터. 비어 있지 않다
     */
    public record Currency(String name, List<Kind> kinds) {
        Kind least() {
            return kinds.get(kinds.size() - 1);
        }

        public Component label() {
            return name.isEmpty() ? Money.name(least()) : Component.translatableWithFallback("currency.colonydynasty." + name, name);
        }

        /** 이 값을 가장 적은 닢으로 나눈 수. 가장 작은 돈에 못 미치는 끝자리는 버린다. */
        long[] split(long amount) {
            long[] counts = new long[kinds.size()];
            for (int i = 0; i < counts.length; i++) {
                counts[i] = amount / kinds.get(i).value;
                amount %= kinds.get(i).value;
            }
            return counts;
        }

        /** 이 값만큼의 돈. */
        List<ItemStack> stacks(long amount) {
            List<ItemStack> stacks = new ArrayList<>();
            long[] counts = split(amount);
            for (int i = 0; i < counts.length; i++) {
                stacks.addAll(Money.stacks(kinds.get(i).item, counts[i]));
            }
            return stacks;
        }

        /** 이 화폐로 딱 맞게 낼 수 있는 값. 큰 값은 잔돈이 적게 맞춘다. */
        public long price(double amount) {
            long step = step(amount);
            return Math.max(1, Math.round(amount / step)) * step;
        }

        private long step(double amount) {
            return kinds.size() > 1 && amount >= 50 * least().value ? kinds.get(kinds.size() - 2).value : least().value;
        }

        /** 사람이 상인에게 내는 값. 끝자리를 올린다. */
        public long charge(double amount) {
            long step = step(amount);
            return Math.max(1, (long) Math.ceil(amount / step - 1e-9)) * step;
        }

        /** 상인이 사람에게 내주는 값. 끝자리를 버린다. 가장 작은 돈에도 못 미치면 0이다. */
        public long pays(double amount) {
            long step = step(amount);
            return (long) (amount / step + 1e-9) * step;
        }

        /** 이 값을 적은 글. */
        public Component text(double amount) {
            MutableComponent text = Component.empty();
            long[] counts = split(price(amount));
            for (int i = 0; i < counts.length; i++) {
                if (counts[i] > 0) {
                    text.append(text.getSiblings().isEmpty() ? "" : ", ").append(Component.translatable("money.colonydynasty.count", Money.name(kinds.get(i)), counts[i]));
                }
            }
            return text;
        }
    }

    /**
     * 어떤 곳에서 통하는 돈.
     *
     * @param kinds 받는 것. 내는 순서대로다
     * @param money 값을 적고 거스름과 삯을 내주는 돈
     */
    public record Tender(List<Kind> kinds, Currency money) {
        public long price(double amount) {
            return money.price(amount);
        }

        public long held(ServerPlayer player) {
            return kinds.stream().mapToLong(kind -> count(player, kind.item) * kind.value).sum();
        }

        /** 낼 수 있는 돈. 크리에이티브면 얼마든지 낼 수 있다. */
        public long purse(ServerPlayer player) {
            return player.getAbilities().instabuild ? Integer.MAX_VALUE * (long) GOLD : held(player);
        }

        /** 받는 돈의 이름. */
        Component names() {
            if (!money.name.isEmpty()) {
                return money.label();
            }
            MutableComponent text = Component.empty();
            for (int i = 0; i < Math.min(3, kinds.size()); i++) {
                text.append(i == 0 ? "" : ", ").append(name(kinds.get(i)));
            }
            return text;
        }

        public Component text(double amount) {
            return money.text(amount);
        }
    }

    /** 금괴 하나의 값. 설정에서는 100으로 적는다. */
    public static final int GOLD = 1000;
    private static final int SCALE = GOLD / 100;
    /** 바닐라 거래표의 에메랄드 하나의 값. */
    private static final int EMERALD = 200;

    private static List<? extends String> readCoins;
    private static List<? extends String> readGoods;
    private static List<Currency> coins;
    private static List<Kind> goods;

    private Money() {
    }

    static void clear() {
        coins = null;
        goods = null;
    }

    // ---- 종류 ----

    /** 지역마다 쓰는 화폐. 설정에서 비웠으면 빈 목록이다. */
    public static List<Currency> coins() {
        read();
        return coins;
    }

    /** 작은 마을에서 쓰는 물건. */
    public static List<Kind> goods() {
        read();
        return goods;
    }

    /** 화폐와 물건 모두. */
    public static List<Kind> kinds() {
        List<Kind> all = new ArrayList<>();
        coins().forEach(currency -> all.addAll(currency.kinds));
        all.addAll(goods());
        return all;
    }

    private static void read() {
        List<? extends String> coinLines = ModConfig.coins();
        List<? extends String> goodLines = ModConfig.currencies();
        if (coins != null && goods != null && coinLines.equals(readCoins) && goodLines.equals(readGoods)) {
            return;
        }
        List<Kind> found = new ArrayList<>();
        List<Currency> currencies = new ArrayList<>();
        coinLines.forEach(line -> currency(currencies, found, line));
        int split = found.size();
        goodLines.forEach(line -> add(found, line, line.trim().split("\\s*,\\s*"), false));
        if (found.isEmpty()) {
            // 돈이 하나도 없으면 아무것도 사고팔 수 없다
            currency(currencies, found, Mint.RUDEN.line());
            split = found.size();
        }
        readCoins = List.copyOf(coinLines);
        readGoods = List.copyOf(goodLines);
        coins = List.copyOf(currencies);
        goods = List.copyOf(found.subList(split, found.size()));
    }

    /** 화폐 한 벌을 적은 줄: 이름 = 아이템 값, 아이템 값... */
    private static void currency(List<Currency> currencies, List<Kind> found, String line) {
        String[] sides = line.split("=", 2);
        List<Kind> kinds = new ArrayList<>();
        int from = found.size();
        if (sides.length == 2) {
            for (String part : sides[1].trim().split("\\s*,\\s*")) {
                add(found, line, part.split("\\s+"), true);
            }
            kinds.addAll(found.subList(from, found.size()));
        }
        String name = sides[0].trim();
        if (sides.length < 2 || name.isEmpty()) {
            ColonyDynasty.LOGGER.error("Could not read the line \"{}\" of money.coins", line);
        } else if (!kinds.isEmpty() && currencies.stream().noneMatch(other -> other.name.equals(name))) {
            kinds.sort(Comparator.comparingLong(Kind::value).reversed());
            currencies.add(new Currency(name, List.copyOf(kinds)));
        }
    }

    // ---- 통하는 돈 ----

    /** 이 자리에서 쓰는 화폐. 화폐를 모두 끈 설정이면 가장 싼 물건이다. */
    private static Currency coin(MinecraftServer server, int x, int z) {
        List<Currency> coins = coins();
        return coins.isEmpty() ? cheapest(goods()) : coins.get(Region.of(server.overworld().getSeed(), x, z, ModConfig.moneyRegion(), coins.size()));
    }

    /** 이 마을의 화폐. 다스리는 왕이 화폐를 정했으면 그것이다. */
    static Currency coin(MinecraftServer server, Land land) {
        Currency reformed = Reforms.coin(server, land);
        return reformed == null ? coin(server, land.x, land.z) : reformed;
    }

    /** 이 정착지의 화폐. */
    static Currency coin(MinecraftServer server, IColony colony) {
        Currency reformed = Reforms.coin(server, colony);
        return reformed == null ? coin(server, colony.getCenter().getX(), colony.getCenter().getZ()) : reformed;
    }

    private static Currency cheapest(List<Kind> kinds) {
        return new Currency("", List.of(kinds.stream().min(Comparator.comparingLong(Kind::value)).orElseThrow()));
    }

    /** 화폐를 쓰지 않는 작은 마을인지. */
    static boolean barters(MinecraftServer server, Land land) {
        return !goods().isEmpty() && (coins().isEmpty() || land.scale == Scale.HAMLET && !land.start && Reforms.coin(server, land) == null);
    }

    /** 이 마을에서 통하는 돈. 화폐를 쓰는 곳은 그 지역의 화폐만 받지만, 환전소가 없으면 다른 돈도 받아 준다. */
    public static Tender at(MinecraftServer server, Land land) {
        if (barters(server, land)) {
            return new Tender(goods(), cheapest(goods()));
        }
        Currency coin = coin(server, land);
        return Exchange.stands(land) ? new Tender(coin.kinds, coin) : any(coin);
    }

    /** 어떤 돈이든 받고, 내줄 때는 이 화폐로 준다. 그 화폐부터 낸다. */
    private static Tender any(Currency coin) {
        List<Kind> all = new ArrayList<>(coin.kinds);
        kinds().stream().filter(kind -> !coin.kinds.contains(kind)).forEach(all::add);
        return new Tender(List.copyOf(all), coin);
    }

    /** 마을이 아닌 곳에 내는 돈: 조정, 전쟁, 원정처럼 무엇으로 내도 되는 것. */
    public static Tender any(ServerPlayer player) {
        return any(local(player));
    }

    /** 플레이어가 서 있는 곳의 화폐. 마을이나 정착지 안이면 그곳의 화폐다. */
    static Currency local(ServerPlayer player) {
        Land land = Lands.at(WorldData.get(player.server), player.serverLevel(), player.blockPosition(), 160);
        if (land != null) {
            return coin(player.server, land);
        }
        IColony colony = Citizens.at(player.serverLevel(), player.blockPosition());
        return colony == null ? coin(player.server, player.getBlockX(), player.getBlockZ()) : coin(player.server, colony);
    }

    /** 돈 하나: 아이템이나 #태그, 값. 없는 모드의 아이템은 건너뛴다. */
    private static void add(List<Kind> found, String line, String[] parts, boolean coin) {
        boolean tag = parts[0].startsWith("#");
        ResourceLocation id = ResourceLocation.tryParse(tag ? parts[0].substring(1) : parts[0]);
        long value = 0;
        try {
            value = parts.length == 2 ? Math.round(Double.parseDouble(parts[1]) * SCALE) : 0;
        } catch (NumberFormatException error) {
            id = null;
        }
        if (id == null || value < 1) {
            ColonyDynasty.LOGGER.error("Could not read the line \"{}\" of money.{}", line, coin ? "coins" : "currencies");
            return;
        }
        List<Item> items = new ArrayList<>();
        if (tag) {
            BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id)).forEach(item -> items.add(item.value()));
        } else if (BuiltInRegistries.ITEM.containsKey(id)) {
            items.add(BuiltInRegistries.ITEM.get(id));
        }
        for (Item item : items) {
            if (found.stream().noneMatch(kind -> kind.item == item)) {
                found.add(new Kind(item, value, coin));
            }
        }
    }

    /** 이 물건 하나의 값. 돈이 아니면 0이다. */
    public static long worth(ItemStack stack) {
        return kinds().stream().filter(kind -> stack.is(kind.item)).mapToLong(Kind::value).findFirst().orElse(0);
    }

    // ---- 내고 받기 ----

    static long count(ServerPlayer player, Item item) {
        return player.getInventory().items.stream().filter(stack -> stack.is(item)).mapToLong(ItemStack::getCount).sum();
    }

    /** 지닌 모든 돈의 값. */
    public static long held(ServerPlayer player) {
        return kinds().stream().mapToLong(kind -> count(player, kind.item) * kind.value).sum();
    }

    /** 적힌 순서대로 낸다. 딱 맞지 않으면 남은 것 가운데 가장 싼 것을 하나 더 내고 거스름을 받는다. 모자라지 않은지는 먼저 확인해야 한다. */
    public static void take(ServerPlayer player, long amount, Tender tender) {
        if (player.getAbilities().instabuild) {
            return;
        }
        // 화폐만으로 낼 수 있으면 금괴나 보석은 건드리지 않는다
        boolean coins = tender.kinds.stream().filter(Kind::coin).mapToLong(kind -> count(player, kind.item) * kind.value).sum() >= amount;
        long left = amount;
        Kind spare = null;
        for (Kind kind : tender.kinds) {
            if (coins && !kind.coin) {
                continue;
            }
            long have = count(player, kind.item);
            long paid = Math.min(have, left / kind.value);
            remove(player, kind.item, paid);
            left -= paid * kind.value;
            if (have > paid && (spare == null || kind.value < spare.value)) {
                spare = kind;
            }
        }
        if (left > 0 && spare != null) {
            // 남은 것은 모두 모자란 값보다 비싸다
            remove(player, spare.item, 1);
            change(player, spare.value - left, tender.money);
        }
    }

    /** 거스름. 가장 작은 돈에 못 미치는 끝자리는 내주지 않는다. */
    static void change(ServerPlayer player, long amount, Currency money) {
        put(player, money.stacks(amount));
    }

    static void remove(ServerPlayer player, Item item, long count) {
        for (ItemStack stack : player.getInventory().items) {
            if (count > 0 && stack.is(item)) {
                int taken = (int) Math.min(count, stack.getCount());
                stack.shrink(taken);
                count -= taken;
            }
        }
    }

    /** 이 값에 가장 가까운 만큼을 내준다. */
    public static void give(ServerPlayer player, double amount, Tender tender) {
        put(player, tender.money.stacks(tender.price(amount)));
    }

    /** 이 값을 넘지 않게 내준다. 돌려주는 돈과 물건값에 쓴다. */
    static void pay(ServerPlayer player, long amount, Tender tender) {
        put(player, tender.money.stacks(amount));
    }

    /** 서 있는 곳의 화폐로 내준다. */
    public static void give(ServerPlayer player, double amount) {
        give(player, amount, any(player));
    }

    static void put(ServerPlayer player, List<ItemStack> stacks) {
        stacks.forEach(player.getInventory()::placeItemBackInInventory);
    }

    /** 이 정착지의 화폐로 바꾼 값. */
    static List<ItemStack> stacks(IColony colony, double amount) {
        Currency coin = coin(colony.getWorld().getServer(), colony);
        return coin.stacks(coin.price(amount));
    }

    static List<ItemStack> stacks(Item item, long count) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int most = new ItemStack(item).getMaxStackSize(); count > 0; count -= most) {
            stacks.add(new ItemStack(item, (int) Math.min(most, count)));
        }
        return stacks;
    }

    // ---- 글 ----

    static Component name(Kind kind) {
        return new ItemStack(kind.item).getHoverName();
    }

    /** 금괴로 센 값을 적은 글. 어떤 돈으로 내도 되는 곳에 쓴다. */
    public static Component gold(double gold) {
        String number = String.format(Locale.ROOT, gold < 1 ? "%.3f" : "%.1f", gold);
        return Component.translatable("money.colonydynasty.gold", number.replaceAll("\\.?0+$", ""));
    }

    /** 화폐의 설명에 값을 적는다. */
    public static void describe(ItemStack stack, List<Component> lines) {
        for (Currency currency : coins()) {
            for (int i = 0; i < currency.kinds.size(); i++) {
                Kind kind = currency.kinds.get(i);
                if (stack.is(kind.item)) {
                    lines.add(Component.translatable("text.colonydynasty.coin", currency.label()).withStyle(ChatFormatting.GRAY));
                    // 화폐마다 올라가는 단위가 달라 바로 아래 동전으로 몇 개인지 적는다
                    Kind less = i + 1 < currency.kinds.size() ? currency.kinds.get(i + 1) : null;
                    if (less != null && kind.value % less.value == 0) {
                        lines.add(Component.translatable("text.colonydynasty.coin_split", name(less), kind.value / less.value).withStyle(ChatFormatting.GRAY));
                    }
                    lines.add(gold(stack.getCount() * kind.value / (double) GOLD).copy().withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

    /** 바닐라 거래의 에메랄드를 돈으로 바꾼 값. */
    static long emeralds(int count) {
        return count * (long) EMERALD;
    }
}

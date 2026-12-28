package com.neighborsbear.colonydynasty.world;

import com.neighborsbear.colonydynasty.ColonyDynasty;
import com.neighborsbear.colonydynasty.core.Coin;
import com.neighborsbear.colonydynasty.platform.ModConfig;
import com.neighborsbear.colonydynasty.platform.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 돈. 이 모드의 화폐 네 가지와 설정에 적은 물건(기본은 금괴, 에메랄드, 다이아몬드)으로 내고, 받을 때는 언제나 화폐다.
 * 값은 동화로 센다. 수치를 정하는 곳에서는 금화(금괴 하나의 값)로 센다.
 */
public final class Money {
    /** 돈으로 쓰는 물건. */
    public record Kind(Item item, long value, boolean coin) {
    }

    private static List<? extends String> read;
    private static List<Kind> kinds;

    private Money() {
    }

    static void clear() {
        kinds = null;
    }

    // ---- 종류 ----

    /** 내는 순서대로. 화폐는 비싼 것부터, 그다음에 설정에 적은 순서다. */
    public static List<Kind> kinds() {
        List<? extends String> lines = ModConfig.currencies();
        if (kinds == null || !lines.equals(read)) {
            List<Kind> found = new ArrayList<>();
            for (int i = Coin.values().length - 1; i >= 0; i--) {
                found.add(new Kind(ModItems.coin(Coin.values()[i]), Coin.values()[i].value, true));
            }
            lines.forEach(line -> add(found, line));
            read = List.copyOf(lines);
            kinds = List.copyOf(found);
        }
        return kinds;
    }

    /** 설정의 한 줄: 아이템이나 #태그, 동화로 센 값. 없는 모드의 아이템은 건너뛴다. */
    private static void add(List<Kind> found, String line) {
        String[] parts = line.trim().split("\\s*,\\s*");
        boolean tag = parts[0].startsWith("#");
        ResourceLocation id = ResourceLocation.tryParse(tag ? parts[0].substring(1) : parts[0]);
        long value = 0;
        try {
            value = parts.length == 2 ? Integer.parseInt(parts[1]) : 0;
        } catch (NumberFormatException error) {
            id = null;
        }
        if (id == null || value < 1) {
            ColonyDynasty.LOGGER.error("Could not read the line \"{}\" of money.currencies", line);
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
                found.add(new Kind(item, value, false));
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

    /** 지닌 돈. 크리에이티브면 얼마든지 낼 수 있다. */
    public static long purse(ServerPlayer player) {
        return player.getAbilities().instabuild ? Integer.MAX_VALUE * (long) Coin.GOLD.value : held(player);
    }

    /** 크리에이티브라도 진짜로 지닌 돈. */
    public static long held(ServerPlayer player) {
        return player.getInventory().items.stream().mapToLong(stack -> stack.getCount() * worth(stack)).sum();
    }

    /** 화폐를 먼저, 비싼 것부터 낸다. 딱 맞지 않으면 큰 것을 하나 내고 거스름을 받는다. 모자라지 않은지는 먼저 확인해야 한다. */
    public static void take(ServerPlayer player, long amount) {
        if (player.getAbilities().instabuild) {
            return;
        }
        // 화폐만으로 낼 수 있으면 금괴나 보석은 건드리지 않는다
        boolean coins = kinds().stream().filter(Kind::coin).mapToLong(kind -> count(player, kind.item) * kind.value).sum() >= amount;
        long left = amount;
        Kind spare = null;
        for (Kind kind : kinds()) {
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
            give(player, spare.value - left);
        }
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

    public static void give(ServerPlayer player, long amount) {
        stacks(amount).forEach(player.getInventory()::placeItemBackInInventory);
    }

    /** 이 값만큼의 화폐. */
    static List<ItemStack> stacks(long amount) {
        List<ItemStack> stacks = new ArrayList<>();
        long[] counts = Coin.split(amount);
        for (int i = counts.length - 1; i >= 0; i--) {
            stacks.addAll(stacks(ModItems.coin(Coin.values()[i]), counts[i]));
        }
        return stacks;
    }

    static List<ItemStack> stacks(Item item, long count) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int most = new ItemStack(item).getMaxStackSize(); count > 0; count -= most) {
            stacks.add(new ItemStack(item, (int) Math.min(most, count)));
        }
        return stacks;
    }

    // ---- 글 ----

    /** 금화로 센 값을 적은 글. */
    public static Component gold(double gold) {
        return text(Math.round(gold * Coin.GOLD.value));
    }

    /** 화폐의 설명에 값을 적는다. */
    public static void describe(ItemStack stack, List<Component> lines) {
        for (Coin coin : Coin.values()) {
            if (coin != Coin.COPPER && stack.is(ModItems.coin(coin))) {
                lines.add(Component.translatable("text.colonydynasty.coin", coin.value).withStyle(ChatFormatting.GRAY));
            }
        }
    }

    /** 바닐라 거래의 에메랄드를 돈으로 바꾼 값. */
    static long emeralds(int count) {
        return count * (long) EMERALD;
    }

    private static final int EMERALD = 20;

    /** 동화로 센 값을 적은 글. 백금화는 금화로 적어 읽기 쉽게 한다. */
    public static Component text(long amount) {
        long[] parts = {amount / Coin.GOLD.value, amount % Coin.GOLD.value / Coin.SILVER.value, amount % Coin.SILVER.value};
        Coin[] coins = {Coin.GOLD, Coin.SILVER, Coin.COPPER};
        MutableComponent text = Component.empty();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] > 0 || amount == 0 && i == 2) {
                text.append(text.getSiblings().isEmpty() ? "" : " ").append(Component.translatable("money.colonydynasty." + coins[i].key(), parts[i]));
            }
        }
        return text;
    }
}
